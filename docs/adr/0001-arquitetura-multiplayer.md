# ADR-001: Arquitetura do Modo Multiplayer

| Campo | Valor |
| :--- | :--- |
| **Status** | Aceito |
| **Data** | 2026-12-01 |
| **Contexto** | Modo Multiplayer — RatingUp |
| **Stack** | Spring Boot 4, WebSocket/STOMP, `chesslib`, PostgreSQL + Flyway, Nginx, Angular 21, Chessground |

---

## 1. Contexto

O módulo multiplayer do **RatingUp** permite que jogadores encontrem adversários e disputem partidas de xadrez em tempo real, com validação autoritativa das regras do jogo, controle de relógio por categoria de tempo, cálculo de rating Elo, cálculo de nível estimado e heurísticas básicas de anti-cheat.

A arquitetura precisa respeitar as restrições atuais da plataforma:
- **Proxy reverso Nginx** roteando requisições HTTP (`/api/`) e conexões WebSocket (`/api/ws`) para o backend Spring Boot.
- **Autenticação via cookie HTTP-only JWT** (`token`), validada no handshake HTTP/WebSocket pelo `SecurityFilter`.
- **Persistência relacional em PostgreSQL** versionada por **Flyway** (`V17`, `V18`, `V19`).
- **Execução containerizada via Docker Compose**, sem dependência obrigatória de broker externo (como Redis ou RabbitMQ) nesta etapa inicial.

---

## 2. Protocolo de Comunicação em Tempo Real

### Decisão
Adotar um **modelo híbrido: REST (HTTP) para comandos e leitura de estado + WebSocket com STOMP para push de eventos em tempo real**.

### Detalhes da Arquitetura
1. **Canal WebSocket/STOMP:**
   - Endpoint configurado em `WebSocketConfig` (`/ws`, exposto pelo Nginx em `/api/ws` com `proxy_http_version 1.1`, headers `Upgrade`/`Connection` e `proxy_read_timeout 3600s`).
   - Simple Broker habilitado para o prefixo `/topic`, publicando eventos da partida no tópico `/topic/game/{gameId}` via `GameEventPublisher`.
2. **Comandos via REST:**
   - Todas as mutações de jogo (`POST /games`, `POST /games/{id}/join`, `POST /games/{id}/moves`, `POST /games/{id}/resign`, `POST /games/{id}/timeout`, `DELETE /games/{id}`) e leituras (`GET /games/{id}`, `/open`, `/mine`, `/ratings/me`) utilizam endpoints REST autenticados.
   - O `GameChannelInterceptor` **bloqueia** mensagens `STOMP SEND` (*"Envie um lance pela API REST"*) e **autoriza** `STOMP SUBSCRIBE` em `/topic/game/{id}` somente quando `gameService.isParticipant(gameId, user.getId())` é verdadeiro.
3. **Publicação Pós-Commit:**
   - Em `GameService`, `publishAfterCommit(...)` registra uma `TransactionSynchronization` para publicar no tópico STOMP apenas em `afterCommit()`. Isso evita o envio de eventos fantasmas caso a transação no PostgreSQL sofra rollback (ex.: conflito de concorrência ou falha de validação).

```mermaid
sequenceDiagram
    participant A as Jogador A (Angular)
    participant API as GameController / GameService
    participant DB as PostgreSQL
    participant WS as STOMP Broker (/topic/game/{id})
    participant B as Jogador B (Angular)

    A->>API: POST /api/games/{id}/moves (from, to, promotion)
    API->>DB: Valida lance (chesslib) + atualiza FEN/relógio + commit (@Version)
    DB-->>API: Commit OK
    API-->>WS: afterCommit -> publica GameEventDTO
    API-->>A: HTTP 200 (GameEventDTO)
    WS-->>A: Frame STOMP (idempotente via moveNumber)
    WS-->>B: Frame STOMP (atualiza tabuleiro e relógio)
```

### Alternativas Consideradas

| Alternativa | Prós | Contras / Motivo da não adoção |
| :--- | :--- | :--- |
| **Híbrido REST + WebSocket/STOMP (Escolhido)** | Comandos com HTTP status explícito (400/403/409), validação Swagger/DTO padrão, `afterCommit` limpo e push instantâneo para ambos os jogadores | Exige dois canais no cliente (HttpClient + `@stomp/stompjs`) |
| **WebSocket/STOMP bidirecional puro** | Canal único para envio de lances e recebimento de eventos | Tratamento de erros de validação/concorrência por lance e autenticação por mensagem mais complexos que REST |
| **SSE (Server-Sent Events)** | Unidirecional simples sobre HTTP | Sem canal nativo bidirecional caso o lobby/presença precise de sessões ativas ricas e menor flexibilidade de tópicos STOMP |
| **Polling HTTP contínuo** | Sem estado de conexão persistente | Latência perceptível no relógio/lances e carga desnecessária no banco |

---

## 3. Estratégia de Matchmaking

Adota-se uma estratégia em **duas camadas complementares**:

### Camada 1 — Mesas Abertas / Lobby Manual (Implementado)
- O jogador seleciona o controle de tempo (`initialTimeSeconds` e `incrementSeconds`) e cria uma mesa (`POST /games`, status `WAITING`).
- **Regra de mesa única aguardando:** se o usuário já possui uma partida em `WAITING`, uma nova chamada com o mesmo controle de tempo reaproveita a mesa existente; se o controle de tempo mudar, a mesa antiga é removida e substituída.
- O lobby consulta periodicamente (5s) as últimas 20 mesas abertas de outros jogadores (`GET /games/open`) e as partidas ativas do usuário (`GET /games/mine`).
- Ao entrar em uma mesa (`POST /games/{id}/join`), o servidor impede entrada na própria mesa (`CANNOT_JOIN_OWN_GAME`), **sorteia as cores aleatoriamente** (`ThreadLocalRandom`), muda o status para `IN_PROGRESS`, inicia `lastMoveAt` e publica o evento `STARTED`.

### Camada 2 — Fila Automática de Matchmaking (Evolução Padronizada)
Para pareamento automático sem escolha manual de mesa:
- **Segmentação por controle de tempo:** filas independentes agrupadas por `(initialTimeSeconds, incrementSeconds)` para garantir exatamente o mesmo ritmo solicitado.
- **Pareamento por faixa de Elo com janela expansiva:**
  - Busca inicial por oponente na mesma fila dentro da categoria correspondente (`TimeControlCategory`) com diferença máxima inicial de rating (ex.: `±150` pontos).
  - A janela de tolerância expande progressivamente conforme o tempo de espera na fila até pareamento aberto, evitando espera indefinida quando há poucos jogadores online.
  - Proibição de autopareamento e de participação simultânea em múltiplas filas/entradas duplicadas do mesmo usuário.
- **Início da sessão:** ao encontrar par compatível, o servidor cria a `Game` diretamente em `IN_PROGRESS` (com sorteio de cores) e notifica ambos os jogadores em canal STOMP dedicado (`/topic/matchmaking/{userId}` ou equivalente autenticado) para redirecionamento imediato a `/partida/{id}`.

---

## 4. Modelo e Formato da Sessão de Jogo

### Ciclo de Vida
`WAITING` (mesa aguardando adversário) → `IN_PROGRESS` (partida em andamento) → `FINISHED` (encerrada com resultado e motivo persistidos).

### Persistência Relacional (PostgreSQL / Flyway)
- **`games`** (`V17`, `V18`):
  - Participantes: `white_player_id`, `black_player_id`.
  - Estado do tabuleiro e lances: `current_fen` (`VARCHAR(100)`), `moves_played` (`TEXT`, lances UCI separados por vírgula), `move_times_ms` (`TEXT`, tempo gasto por lance em ms), `move_number`.
  - Controle de tempo e estado: `status`, `initial_time_seconds`, `increment_seconds`, `time_control_category`, `last_move_at`, `finished_at`, `version` (`@Version`).
  - Desfecho e rating: `result` (`WHITE_WINS`, `BLACK_WINS`, `DRAW`), `end_reason` (`CHECKMATE`, `DRAW_BY_RULE`, `RESIGNATION`, `TIMEOUT` — expansível para abandono/acordo), `white_rating_before`, `black_rating_before`, `white_rating_change`, `black_rating_change`, `flagged_for_review`.
- **`player_ratings`** (`V18`, `V19`):
  - Chave única `(user_id, category)` com rating inicial **`400`**, `games_played`, `wins`, `losses`, `draws`, `performance_rating` e `skill_level`.
- **`game_review_flags`** (`V18`):
  - Chave única `(game_id, user_id)` registrando `score`, `reasons` e `status` (`PENDING`) para revisão humana.

### Categorias de Controle de Tempo (`TimeControlDTO` / `TimeControlCategory`)
Classificação calculada pela duração estimada $D = \text{initialSeconds} + 40 \times \text{incrementSeconds}$ (padrão `600+0`, 10 minutos Rapid):
- `BULLET`: $D < 180\text{s}$
- `BLITZ`: $180\text{s} \le D < 600\text{s}$
- `RAPID`: $600\text{s} \le D < 3600\text{s}$
- `CLASSICAL`: $D \ge 3600\text{s}$

### Contratos de Dados (DTOs)
- **`GameStateDTO` (Snapshot completo):** retornado na criação, entrada e ressincronização (`GET /games/{id}`). Contém `gameId`, `fen`, `moveNumber`, `turn`, `myColor`, `gameStatus`, `boardStatus`, `opponentNickname`, controle de tempo, `result`, `endReason`, ratings e tempos restantes (`whiteTimeMs`, `blackTimeMs`). *Evolução prevista: incluir `movesPlayed` para restaurar a lista visual de lances após recarregamento da página.*
- **`GameEventDTO` (Evento incremental):** enviado na resposta REST e via `/topic/game/{gameId}` para `STARTED`, `MOVE`, `RESIGNED` e `TIMEOUT` (e futuros eventos de presença/empate).

---

## 5. Gerenciamento de Estado, Turnos, Tempo e Pontuação

### Autoridade no Servidor e Validação de Jogadas
- O servidor é a única fonte de verdade. Em `GameService.makeMove(...)`, a posição atual (`currentFen`) é carregada no `Board` do `chesslib`, verifica-se `board.getSideToMove() == playerSide` e valida-se o lance UCI (`from + to + promotion`) contra `board.legalMoves()`.
- Após aplicar o lance, o servidor calcula `BoardStatus` (`NORMAL`, `CHECK`, `CHECKMATE`, `DRAW`).
- O cliente usa `Chessground` apenas para exibição e captura da intenção de lance (com modal para escolha de peça de promoção em peões na 1ª/8ª fileira).

### Concorrência e Idempotência
- **Optimistic Locking (`@Version` em `Game`):** `GameFinalizationService.finish(...)` executa `saveAndFlush(game)` imediatamente após marcar `FINISHED`, garantindo que requisições concorrentes (ex.: lance e timeout simultâneos) falhem antes de alterar ratings.
- **Pessimistic Locking em Ratings:** `EloRatingService.applyResult(...)` trava as linhas de `player_ratings` com `SELECT ... FOR UPDATE` (`findForUpdate`) **sempre em ordem crescente de `userId`**, eliminando risco de deadlock entre partidas simultâneas.
- **Idempotência no Cliente:** o `GameBoard` descarta eventos cujo `moveNumber <= lastMove` (exceto `RESIGNED` e `TIMEOUT`, que repetem o `moveNumber` do último lance e são processados antes do guard).

### Controle de Tempo e Turnos
- **Relógio determinístico:** `Game.remainingMs(side, now)` calcula o saldo restante a partir de `initialTimeSeconds`, somando `+incrementSeconds` e subtraindo cada tempo gasto registrado em `moveTimesMs` (índices pares = brancas; ímpares = pretas), além do tempo decorrido desde `lastMoveAt` para quem está com a vez.
- **Sincronização na UI:** o frontend ancora `(white, black, Date.now())` a cada snapshot/evento, interpola o relógio ativo a cada `100ms` e chama `POST /games/{id}/timeout` ao zerar. O servidor sempre reconfere o relógio antes de finalizar por tempo ou aceitar novo lance.
- **Evolução prevista:** tarefa agendada (scheduler) no servidor para encerrar por `TIMEOUT` partidas em que o relógio de quem tem a vez expirou mesmo sem nenhum cliente conectado chamando `/timeout`.

### Pontuação, Elo, Nível e Anti-Cheat
- **Elo (`EloCalculator`):** fórmula padrão $\Delta = \text{round}(K \cdot (S - E))$ com $E = \frac{1}{1 + 10^{(\text{opp} - \text{rating})/400}}$ e fator $K$ estilo FIDE: `40` para `< 30` partidas na categoria, `10` para `rating >= 2400`, `20` nos demais casos (com piso `PlayerRating.MIN_RATING`).
- **Nível de Habilidade (`SkillLevelService`):** após cada partida, recalcula `performanceRating` sobre uma janela das últimas `10` partidas na categoria (`MIN_GAMES_RATED = 5`).
- **Anti-Cheat (`AntiCheatService`):** heurísticas pós-jogo (média muito rápida por categoria, ritmo excessivamente uniforme `cv < 0.20` com `>= 15` lances após abertura e pico de performance) que apenas registram `GameReviewFlag` para revisão humana, nunca punindo automaticamente.

### Histórico e Ranking (Evolução Padronizada)
- **Histórico de partidas:** manter `GET /games/mine` para partidas ativas e adicionar endpoint paginado dedicado a partidas `FINISHED` com filtro por categoria/resultado e revisão dos lances.
- **Ranking (Leaderboard):** endpoint por `TimeControlCategory` ordenado por `rating` (considerando mínimo de partidas ou separando `UNRATED`).

---

## 6. Política de Desconexões e Reconexões

### Comportamento Atual (Resiliência por Ressincronização)
- O `GameSocketService` utiliza `@stomp/stompjs` com `reconnectDelay: 3000ms`.
- Ao estabelecer ou restabelecer a conexão STOMP (`onConnect`), o serviço assina `/topic/game/{gameId}` e dispara o callback `sync()`, que consulta `GET /games/{id}` e reconcilia FEN, turno, relógios, status e eventual fim de partida ocorrido durante a queda.

### Política Padronizada a Completar
1. **Monitoramento de Presença no Servidor:**
   - Rastrear eventos de ciclo de vida STOMP (`SessionSubscribeEvent`, `SessionUnsubscribeEvent`, `SessionDisconnectEvent`) associando `sessionId` ↔ `(gameId, userId)`.
   - Publicar eventos de presença no tópico da partida (`OPPONENT_DISCONNECTED` com timestamp/prazo restante e `OPPONENT_RECONNECTED`).
2. **Feedback Visual no Frontend:**
   - Expor o estado da conexão WebSocket do usuário atual (`CONNECTED`, `RECONNECTING`, `DISCONNECTED`) e o status de presença do adversário com indicador/alerta visível na tela da partida.
3. **Janela de Tolerância (Grace Period) e Abandono:**
   - Enquanto um jogador estiver desconectado, o relógio da partida **não é pausado** (mantendo a integridade do controle de tempo).
   - Aplica-se uma janela de tolerância de **60 segundos** de desconexão contínua para o jogador retornar:
     - Se reconectar dentro da janela (e antes de seu relógio zerar), a partida prossegue normalmente via `sync()`.
     - Se permanecer desconectado além de 60 segundos sem retorno, o servidor encerra a partida por **abandono (`ABANDONMENT`)**, declarando vitória ao adversário conectado e aplicando a atualização normal de rating Elo.
4. **Restauração Pós-Reload (F5):**
   - Incluir o histórico de lances (`movesPlayed`) no `GameStateDTO` para reconstruir a notação exibida na lateral ao reconectar ou recarregar o navegador.

---

## 7. Consequências e Trade-offs

### Benefícios
- **Integridade competitiva:** regras, relógio e Elo são 100% controlados no backend; clientes manipulados não alteram lances nem tempos.
- **Consistência transacional:** `afterCommit` + `@Version` + locks ordenados evitam divergência entre estado persistido e eventos recebidos pelos jogadores.
- **Simplicidade operacional inicial:** não exige infraestrutura extra de mensageria enquanto o backend roda em instância única.

### Limitações e Pontos de Atenção
- **Escala horizontal do WebSocket:** o `enableSimpleBroker` mantém subscrições em memória local da instância. Caso o backend escale para múltiplas réplicas, será necessário substituir por um broker externo (STOMP relay via RabbitMQ ou pub/sub em Redis) e centralizar o estado de presença/fila de matchmaking.
- **Latência no tempo por lance:** como `moveTimesMs` é medido no servidor entre `lastMoveAt` e a chegada da requisição HTTP, inclui latência de rede — mitigado no `AntiCheatService` usando limiares conservadores e sinalização apenas humana.
- **Polling no Lobby:** a atualização a cada 5 segundos no lobby atende ao volume inicial, podendo evoluir para push STOMP quando o matchmaking em fila for introduzido.

---

## 8. Mapa de Status (Implementado vs. Planejado)

| Capacidade | Status | Referências / Próximos passos |
| :--- | :---: | :--- |
| Protocolo híbrido REST + STOMP (`/ws`) | Implementado | `WebSocketConfig`, `GameChannelInterceptor`, `GameSocketService` |
| Sessão, validação `chesslib`, turnos, relógio e Elo | Implementado | `GameService`, `GameFinalizationService`, `EloRatingService` |
| Mesas abertas no lobby | Implementado | `GameController` (`/open`, `/join`), `Lobby` |
| ADR e documentação arquitetural | Implementado | Este documento (`docs/adr/0001-arquitetura-multiplayer.md`) |
| Matchmaking automático em fila | Planejado | Fila por controle de tempo + janela de rating + canal STOMP |
| Presença, feedback de queda e abandono (60s) | Planejado | Listeners STOMP de desconexão + banner na UI + motivo `ABANDONMENT` |
| Histórico de partidas finalizadas e Ranking | Planejado | Endpoints paginados + visualização no frontend |
| Restauração de lances no reload + tela de resultado dedicada | Planejado | `movesPlayed` no `GameStateDTO` + resumo completo pós-jogo |
