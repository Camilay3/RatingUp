# Arquitetura e Funcionamento do Multiplayer — RatingUp

Este documento explica como o modo **multiplayer em tempo real** do **RatingUp** funciona de ponta a ponta: as tecnologias utilizadas (o que são e por que estão aqui), o fluxo de partidas, o matchmaking automático, a segurança das conexões, os relógios autoritativos, o cálculo de rating Elo, as heurísticas de anti-cheat e os endpoints/tópicos envolvidos.

---

## 1. Visão Geral

O modo multiplayer permite que jogadores enfrentem outros usuários em tempo real com:

- **Pareamento flexível:** criação/entrada em mesas abertas (**lobby**) ou busca automática na **fila de matchmaking** por controle de tempo e rating aproximado.
- **Tabuleiro interativo em tempo real:** validação estrita das regras no servidor, envio de lances legais para destaque visual das casas válidas e efeitos sonoros determinísticos (lance, captura, xeque e xeque-mate).
- **Relógio autoritativo no servidor:** suporte às categorias `BULLET`, `BLITZ`, `RAPID` e `CLASSICAL`, com incremento por lance.
- **Tolerância à desconexão:** janela de 60 segundos para reconexão antes de encerrar a partida por abandono.
- **Progressão competitiva:** cálculo de rating Elo separado por categoria, nível de habilidade (`SkillLevel`), histórico, ranking e integração com conquistas e títulos exibidos ao lado do apelido.

---

## 2. Tecnologias Utilizadas e o Papel de Cada Uma

| Tecnologia | Camada | O que é e o que faz no RatingUp |
| :--- | :--- | :--- |
| **WebSocket (RFC 6455)** | Transporte em tempo real | Protocolo de comunicação bidirecional e persistente sobre uma única conexão TCP. Ao contrário do HTTP tradicional (em que o navegador precisa fazer uma nova requisição a cada atualização, como *polling*), o WebSocket mantém o canal aberto após o *handshake* inicial (`Upgrade: websocket`), permitindo que o backend **empurre (`push`)** eventos instantaneamente para os jogadores assim que um lance, empate, desistência ou desconexão acontece. |
| **STOMP (`@stomp/stompjs` + Spring Message Broker)** | Mensageria sobre WebSocket | WebSocket puro entrega apenas bytes/texto sem convenção de rotas. O **STOMP** (*Simple Text Oriented Messaging Protocol*) funciona como uma camada de protocolo *pub/sub* em cima do WebSocket (análoga ao HTTP sobre TCP): o cliente conecta em `/ws` (via Nginx em `/api/ws`), envia um frame `SUBSCRIBE` para tópicos específicos (`/topic/game/{id}` ou `/topic/matchmaking/{userId}`) e recebe JSONs estruturados publicados pelo `SimpMessagingTemplate` do Spring. |
| **REST over HTTP + JWT em Cookie** | Comandos e estado inicial | Toda **ação mutável** do jogador (criar mesa, entrar, fazer lance, desistir, reivindicar timeout, entrar/sair da fila) e o **carregamento inicial/reconciliação** (`GET /games/{id}`) usam HTTP REST tradicional autenticados por cookie JWT (`SecurityFilter`). |
| **Nginx (Proxy Reverso)** | Infraestrutura | Recebe `/api/` e `/api/ws` na porta `80` e encaminha para o backend na porta `8080`. Para `/api/ws` ([01 - ratingup.conf](../infra/nginx/http.d/01%20-%20ratingup.conf)), configura `proxy_http_version 1.1`, headers `Upgrade` / `Connection` e `proxy_read_timeout 3600s` para não derrubar conexões WebSocket ociosas antes do tempo. |
| **Chesslib (`com.github.bhlangonijr:chesslib`)** | Motor de regras (Backend) | Biblioteca Java responsável por validar toda a lógica oficial do xadrez no servidor: leitura/geração de **FEN** (*Forsyth–Edwards Notation*), geração de lances legais (`board.legalMoves()`), execução de jogadas (incluindo roque, promoção e *en passant*), detecção de xeque (`CHECK`), xeque-mate (`CHECKMATE`) e empates (`DRAW`). Também é usada por [TacticalPatternDetector.java](../backend/src/main/java/com/quadcore/Ratingup/service/TacticalPatternDetector.java) para detectar garfos táticos em partidas. |
| **Chessground** | Tabuleiro (Frontend) | Biblioteca visual leve para renderizar o tabuleiro no navegador (`game-board`). Recebe do backend o `fen`, a cor do jogador (`orientation`), quem joga (`turnColor`), o mapa de destinos legais (`dests`) e destaca casas selecionadas, bolinhas/anéis de captura (`showDests: true`) e rei em xeque. |
| **RxJS (`Subject` / `BehaviorSubject`)** | Reatividade (Frontend) | Expõe streams observáveis em [GameSocketService](../frontend/src/app/services/game/game-socket.service.ts) e [MatchmakingService](../frontend/src/app/services/game/matchmaking.service.ts): `events$`, `notifications$` e `connectionState$` (`IDLE`, `CONNECTING`, `CONNECTED`, `RECONNECTING`, `ERROR`). |
| **PostgreSQL + Flyway + Locks JPA** | Persistência e concorrência | Armazena partidas, lances, fila de matchmaking, ratings e flags de revisão humana. Usa **optimistic locking** (`@Version` em `Game`) e **pessimistic locking** (`SELECT ... FOR UPDATE` em `PlayerRating` e `MatchmakingQueueEntry`) para impedir condições de corrida. |
| **Spring Application Events** | Desacoplamento | Publica eventos internos (`MatchFoundEvent`, `MatchmakingExpiredEvent`, `GameFinishedEvent`, `TacticalMoveEvent`) tratados com `@TransactionalEventListener(phase = AFTER_COMMIT)` para notificar clientes STOMP e avaliar conquistas somente depois que a transação no banco foi confirmada. |

> **Por que usar modelo híbrido (REST para comandos + WebSocket/STOMP só para push)?**
>
> O envio de comandos via **REST** (`POST /games/{id}/moves`) simplifica validação HTTP (`@Valid`), retorno síncrono de erros (`403`, `409`, `422`), controle transacional e segurança. O **WebSocket/STOMP** fica dedicado exclusivamente ao *broadcast* em tempo real do servidor para os clientes (e o envio direto via `STOMP SEND` do cliente é bloqueado por segurança).

---

## 3. Arquitetura e Fluxo de uma Partida

### 3.1 Fluxo de um Lance (REST + Persistência + STOMP Push)

```mermaid
sequenceDiagram
    actor A as Jogador A (Angular / Chessground)
    participant N as Nginx (/api)
    participant API as GameController / GameService
    participant DB as PostgreSQL
    participant PUB as GameEventPublisher (STOMP)
    actor B as Jogador B (Angular / GameSocketService)

    A->>N: POST /api/games/{id}/moves (from, to, promotion)
    N->>API: Encaminha requisição com cookie JWT
    API->>DB: Carrega Game e valida turno e relógio
    API->>API: Chesslib valida lance, captura, status e próximos lances legais
    API->>DB: Atualiza Game, grava GameMove e registra afterCommit
    DB-->>API: Commit da transação
    API-->>A: HTTP 200 (GameEventDTO)
    API->>PUB: afterCommit -> envia evento para /topic/game/{id}
    PUB-->>A: STOMP MESSAGE (/topic/game/{id})
    PUB-->>B: STOMP MESSAGE (/topic/game/{id})
    Note over A,B: GameBoard ignora evento duplicado via moveNumber <= lastMove
```

Como o Jogador A recebe o `GameEventDTO` tanto na resposta síncrona do `POST` quanto pelo tópico STOMP `/topic/game/{id}`, o [GameBoard](../frontend/src/app/components/game-board/game-board.ts) garante idempotência comparando `e.moveNumber <= this.lastMove`. Assim, tabuleiro, histórico de lances e efeito sonoro são aplicados **uma única vez**.

Para eventos finais sem avanço de lance (`RESIGNED`, `TIMEOUT`, `ABANDONED`), o `moveNumber` é repetido propositalmente; por isso eles são tratados **antes** dessa verificação no cliente.

---

## 4. Entrada na Partida e Matchmaking Automático

O sistema oferece duas formas de iniciar uma partida multiplayer no [Lobby](../frontend/src/app/components/lobby/lobby.ts):

### 4.1 Mesas Abertas (`GameService`)

1. **Criar mesa (`POST /games`):** cria uma partida com status `WAITING`. Se o usuário já tiver outra partida `WAITING` aberta:
   - com o **mesmo controle de tempo**, ela é reaproveitada;
   - com controle diferente, a anterior é descartada e substituída.
2. **Listar mesas abertas (`GET /games/open`):** retorna até 20 partidas `WAITING` criadas por outros jogadores.
3. **Entrar em mesa (`POST /games/{id}/join`):** [GameSessionService.activateSession](../backend/src/main/java/com/quadcore/Ratingup/service/GameSessionService.java#L75) valida a transição `WAITING -> IN_PROGRESS`, impede que o criador entre na própria partida, sorteia aleatoriamente quem joga de Brancas e Pretas, marca `startedAt` / `lastMoveAt` e publica o evento `STARTED` em `/topic/game/{id}` após o commit.

### 4.2 Fila de Matchmaking (`MatchmakingService`)

Implementado em [MatchmakingService.java](../backend/src/main/java/com/quadcore/Ratingup/service/MatchmakingService.java) e [MatchmakingEventListener.java](../backend/src/main/java/com/quadcore/Ratingup/service/MatchmakingEventListener.java):

1. **Entrada (`POST /games/matchmaking/join`):** garante apenas uma entrada `WAITING` ativa por usuário (índice parcial `uk_matchmaking_queue_active_user`) e busca o rating atual do jogador na categoria do controle de tempo escolhido.
2. **Pareamento imediato e por *polling*:**
   - Na entrada na fila, candidatos compatíveis são travados com `SELECT ... FOR UPDATE` (`findWaitingCandidatesForUpdate`), escolhendo o oponente de **menor diferença de rating**.
   - Um job agendado (`@Scheduled`, padrão a cada **5 segundos** via `app.matchmaking.poll-ms`) reavalia pares em espera e expira entradas antigas.
3. **Expansão progressiva da faixa de rating:**
   - **0s a 14s:** diferença máxima de **±150 pontos**.
   - **A cada 15s de espera:** amplia **+100 pontos** (250, 350, 450...).
   - **Após 60s de espera:** libera pareamento com **qualquer rating** (`Integer.MAX_VALUE`).
   - **Após 180s (3 minutos):** a entrada expira com status `EXPIRED` e envia `QUEUE_EXPIRED` via `/topic/matchmaking/{userId}`.
4. **Partida encontrada:** cria diretamente uma sessão `IN_PROGRESS` (`createMatchedSession`), sorteia as cores e, após o commit da transação, o `MatchmakingEventListener` envia `MATCH_FOUND` para `/topic/matchmaking/{whiteId}` e `/topic/matchmaking/{blackId}` com `gameId`, `myColor` e dados do adversário.

---

## 5. Segurança e Controle de Acesso no WebSocket

Configurada em [WebSocketConfig.java](../backend/src/main/java/com/quadcore/Ratingup/config/websocket/WebSocketConfig.java) e [GameChannelInterceptor.java](../backend/src/main/java/com/quadcore/Ratingup/config/websocket/GameChannelInterceptor.java):

- **Endpoint STOMP:** `/ws` (exposto via Nginx em `/api/ws`), usando `allowedOrigins` de `app.cors.allowed-origins` e heartbeats bidirecionais a cada `10000 ms`.
- **Autenticação:** o navegador envia automaticamente o cookie JWT da sessão HTTP no *handshake* WebSocket, preenchido pelo `SecurityFilter` no `SecurityContext` / `Principal` da sessão STOMP.
- **Bloqueio de escrita pelo socket:** qualquer comando `STOMP SEND` é explicitamente rejeitado (`MessagingException("Envie um lance pela API REST")`).
- **Autorização de assinatura (`STOMP SUBSCRIBE`):**
  - `/topic/game/{gameId}`: permitido **somente** se `gameService.isParticipant(gameId, user.getId())` for verdadeiro (somente Brancas ou Pretas daquela partida).
  - `/topic/matchmaking/{userId}`: permitido **somente** se `userId` corresponder ao próprio usuário autenticado.
  - Qualquer outro destino é negado (`Subscrição negada`).

---

## 6. Controles de Tempo e Relógio Autoritativo

### 6.1 Categorias (`TimeControlCategory` & `TimeControlDTO`)

A categoria é calculada pela duração estimada da partida (`initialSeconds + 40 * incrementSeconds`):

| Categoria | Regra de duração estimada | Padrão na plataforma |
| :--- | :--- | :--- |
| `BULLET` | `< 180s` (menos de 3 min) | 1+0 (60s + 0s) |
| `BLITZ` | `180s` a `599s` | 5+0 (300s + 0s) |
| `RAPID` | `600s` a `3599s` | **10+0 (600s + 0s)** — padrão quando nenhum payload é enviado |
| `CLASSICAL` | `>= 3600s` (60 min ou mais) | 60+0 (3600s + 0s) |

### 6.2 Cálculo do Tempo Restante

- **Fonte de verdade no servidor:** [Game.remainingMs](../backend/src/main/java/com/quadcore/Ratingup/model/game/Game.java#L115) não armazena um contador regressivo que depende de timers no navegador; ele calcula o saldo real a partir de `initialTimeSeconds`, do histórico `moveTimesMs` (somando o incremento a cada lance já feito do lado e subtraindo o tempo gasto) e do intervalo `now - lastMoveAt` para o jogador da vez.
- **Interpolação no cliente:** o `GameBoard` ancora `{ white, black, at: Date.now() }` ao receber `getState` ou `GameEventDTO` e atualiza o display a cada `100 ms` apenas no relógio de quem tem a vez.
- **Timeout automático e por reivindicação:**
  - Quando o relógio local chega a zero, o frontend chama `POST /games/{id}/timeout` (com *retry* de 1s se houver latência em relação ao relógio do servidor).
  - Se um jogador tentar mover após seu próprio tempo zerar, o `makeMove` detecta e encerra a partida por `TIMEOUT`.
  - Mesmo que ambos os clientes fechem a aba, um job agendado em [GameSessionService.checkExpiredClocks](../backend/src/main/java/com/quadcore/Ratingup/service/GameSessionService.java#L137) (padrão a cada 5s via `app.game.timeout-check-ms`) verifica partidas `IN_PROGRESS` com relógio vencido e as finaliza.

---

## 7. Presença, Desconexão e Abandono

Gerenciado por [WebSocketPresenceListener.java](../backend/src/main/java/com/quadcore/Ratingup/config/websocket/WebSocketPresenceListener.java) e [GamePresenceService.java](../backend/src/main/java/com/quadcore/Ratingup/service/GamePresenceService.java):

- **Múltiplas abas/sessões:** o servidor rastreia assinaturas por `(sessionId, subscriptionId)` agrupadas por `(gameId, userId)`. Um jogador só é considerado desconectado quando **todas** as suas conexões ativas naquela partida caem.
- **Desconexão (`PLAYER_DISCONNECTED`):** quando o último canal STOMP de um participante cai em uma partida `IN_PROGRESS`, o servidor grava `whiteDisconnectedAt` (ou `blackDisconnectedAt`) e notifica o oponente no tópico `/topic/game/{id}` com a janela de tolerância (`60 segundos`).
- **Reconexão (`PLAYER_RECONNECTED`):** se o jogador assinar o tópico novamente antes dos 60s, o timestamp de desconexão é limpo, o oponente é avisado e o cliente do jogador reconectado chama `sync()` (`GET /games/{id}`) ao reconectar no STOMP (`onConnected`) para ressincronizar FEN, lances e relógios.
- **Abandono (`ABANDONED`):** a cada 5 segundos (`app.game.disconnect-check-ms`), `checkAbandonedGames()` verifica partidas cujo tempo de tolerância (`>= 60s`) venceu:
  - Se apenas um jogador estourou a janela, o adversário vence (`GameEndReason.ABANDONMENT`).
  - Se ambos estouraram, perde quem desconectou primeiro (ou empate se no mesmo instante).

---

## 8. Finalização, Rating Elo, Nível de Habilidade e Anti-Cheat

Toda partida encerrada (`CHECKMATE`, `RESIGNATION`, `TIMEOUT`, `ABANDONMENT` ou `DRAW_BY_RULE`) passa pelo pipeline transacional em [GameFinalizationService.java](../backend/src/main/java/com/quadcore/Ratingup/service/GameFinalizationService.java):

1. **Bloqueio de concorrência (`saveAndFlush` com `@Version`):** altera `status` para `FINISHED` e faz flush imediato antes de alterar qualquer rating, impedindo finalização dupla (ex.: lance e timeout simultâneos).
2. **Rating Elo separado por categoria ([EloRatingService](../backend/src/main/java/com/quadcore/Ratingup/service/EloRatingService.java) e [EloCalculator](../backend/src/main/java/com/quadcore/Ratingup/service/EloCalculator.java)):**
   - Cada categoria (`BULLET`, `BLITZ`, `RAPID`, `CLASSICAL`) possui um registro independente em `player_ratings`.
   - **Rating inicial:** `400` (`PlayerRating.DEFAULT_RATING`, definido na migration `V19`); **piso mínimo:** `100`.
   - As linhas dos dois jogadores são travadas com `SELECT ... FOR UPDATE` **sempre em ordem crescente de `user_id`**, evitando *deadlocks* entre partidas simultâneas.
   - **Fator K (estilo FIDE):** `40` para jogadores com menos de `30` partidas na categoria, `10` para rating `>= 2400` e `20` nos demais casos.
3. **Nível de habilidade estimado ([SkillLevelService](../backend/src/main/java/com/quadcore/Ratingup/service/SkillLevelService.java)):**
   - Calcula o *performance rating* com base nas últimas `10` partidas finalizadas da categoria: `média dos oponentes + 400 * (vitórias - derrotas) / N`.
   - Jogadores com menos de `5` partidas permanecem `UNRATED`; a partir de 5, `SkillLevel` é classificado pela média entre o rating atual e o *performance rating*:
     - `< 900`: `BEGINNER`
     - `900–1199`: `NOVICE`
     - `1200–1499`: `INTERMEDIATE`
     - `1500–1799`: `ADVANCED`
     - `1800–2099`: `EXPERT`
     - `>= 2100`: `MASTER`
4. **Heurísticas de Anti-Cheat ([AntiCheatService](../backend/src/main/java/com/quadcore/Ratingup/service/AntiCheatService.java)):**
   - **Apenas sinaliza para revisão humana** na tabela `game_review_flags` e marca `games.flagged_for_review = true`; **nunca pune ou bloqueia automaticamente**.
   - Ignora os primeiros `4` lances de abertura e analisa quando há pelo menos `15` lances restantes (`>= 19` lances do jogador):
     - `FAST_AVERAGE` (+1 ponto): tempo médio abaixo do limiar da categoria (`200ms` Bullet, `700ms` Blitz, `1500ms` Rapid, `3000ms` Classical).
     - `UNIFORM_PACE` (+2 pontos): média `>= 250ms` com coeficiente de variação (`CV`) `< 0.20` (ritmo artificialmente constante).
     - `PERFORMANCE_SPIKE` (+1 ponto): após `10`+ partidas, *performance rating* excede o rating atual em `>= 350` pontos.
   - Com pontuação `>= 2`, cria um registro `PENDING` em `game_review_flags`.
5. **Gamificação:** publica `GameFinishedEvent` (e `TacticalMoveEvent` durante `makeMove` em caso de garfo), permitindo ao módulo de conquistas avaliar vitórias, xeque-mates, partidas jogadas, rating 600+ e padrões táticos após o commit.

---

## 9. Frontend: Interface, Casas Legais, Títulos e Sons

Os principais componentes e serviços do frontend para multiplayer são:

- **[Lobby](../frontend/src/app/components/lobby/lobby.ts):** exibe controles de tempo, acréscimo ([IncrementSelectorComponent](../frontend/src/app/components/increment-selector/increment-selector.component.ts)), partidas ativas, mesas abertas, fila de matchmaking ([MatchmakingPanelComponent](../frontend/src/app/components/matchmaking-panel/matchmaking-panel.component.ts)), ratings ([RatingsPanelComponent](../frontend/src/app/components/ratings-panel/ratings-panel.component.ts)), histórico ([HistoryPanelComponent](../frontend/src/app/components/history-panel/history-panel.component.ts)) e ranking ([LeaderboardPanelComponent](../frontend/src/app/components/leaderboard-panel/leaderboard-panel.component.ts)).
- **[GameBoard](../frontend/src/app/components/game-board/game-board.ts):** controla o ciclo da partida (`/jogar/partida/:id`), conecta ao tópico STOMP, gerencia promoção de peão via [PromotionSelectorComponent](../frontend/src/app/components/modais/promotion-selector/promotion-selector.component.ts), mostra saldo material e exibe o resumo pós-jogo via [GameResultModalComponent](../frontend/src/app/components/game-result-modal/game-result-modal.component.ts).
- **Destaque de casas legais ao clicar na peça:** `GameStateDTO` e `GameEventDTO` trazem `legalMoves` (`Map<origem, List<destinos>>`) calculados pelo `chesslib`. No `GameBoard`, quando `isMyTurn` é verdadeiro, esse mapa é convertido para `dests` do `Chessground` (`free: false`, `showDests: true`), desenhando bolinhas nas casas livres e anéis nas capturas possíveis com a paleta do RatingUp.
- **Títulos de conquistas nos jogadores ([PlayerInfoComponent](../frontend/src/app/components/player-info/player-info.component.ts)):** exibe o apelido, o título equipado (`myTitle` e `opponentTitle` vindos de `GameStateDTO`, com padrão `Iniciante`), saldo material, rating e relógio.
- **Efeitos sonoros ([ChessAudioService](../frontend/src/app/services/chess/chess-audio.service.ts)):** pré-carrega os arquivos `.wav` em `frontend/public/chess/sounds/` (`move.wav`, `capture.wav`, `check.wav`, `checkmate.wav`) e toca uma vez por lance para os dois jogadores seguindo a prioridade **`CHECKMATE` > `CHECK` > `CAPTURE` > `MOVE`**.

---

## 10. Banco de Dados e Migrations

As tabelas do domínio multiplayer foram criadas/alteradas pelas migrations Flyway:

- **`V17__Create_Games_Table.sql`:** tabela `games` (`white_player_id`, `black_player_id`, `current_fen`, `moves_played`, `move_number`, `status`, `version`).
- **`V18__Game_rating_timecontrol_anticheat.sql`:** controle de tempo, resultado, `move_times_ms`, ratings antes/depois, `flagged_for_review` em `games`, além das tabelas `player_ratings` e `game_review_flags`.
- **`V19__Set-initial_rating_400.sql`:** define rating inicial `400` em `player_ratings`.
- **`V24__Add_multiplayer_moves_and_matchmaking_queue.sql`:** timestamps de início e desconexão em `games`, tabela `game_moves` (histórico detalhado lance a lance com restrição única `(game_id, move_number)`) e tabela `matchmaking_queue`.

---

## 11. Referência de Endpoints e Tópicos STOMP

### 11.1 Endpoints REST — Partidas (`/games`, [GameController](../backend/src/main/java/com/quadcore/Ratingup/controller/GameController.java))

| Método e Caminho | Descrição | Retorno principal |
| :--- | :--- | :--- |
| `POST /games` | Cria nova mesa aberta (`CreateGameRequestDTO` opcional; padrão 10+0) | `201 Created` (`GameStateDTO`) |
| `GET /games/open` | Lista até 20 mesas `WAITING` de outros jogadores | `200 OK` (`List<GameSummaryDTO>`) |
| `GET /games/mine` | Lista partidas `WAITING` e `IN_PROGRESS` do usuário | `200 OK` (`List<GameSummaryDTO>`) |
| `GET /games/{id}` | Retorna estado completo da partida para o participante (FEN, `legalMoves`, títulos, relógios) | `200 OK` (`GameStateDTO`) |
| `GET /games/{id}/moves` | Lista histórico lance a lance da partida | `200 OK` (`List<GameMoveResponseDTO>`) |
| `POST /games/{id}/join` | Entra em mesa aberta e inicia a partida | `200 OK` (`GameStateDTO`) |
| `POST /games/{id}/moves` | Executa lance (`from`, `to`, `promotion`) e dispara push STOMP | `200 OK` (`GameEventDTO`) |
| `DELETE /games/{id}` | Cancela mesa `WAITING` criada pelo próprio usuário | `204 No Content` |
| `POST /games/{id}/resign` | Registra desistência e atualiza ratings | `200 OK` (`GameEventDTO`) |
| `POST /games/{id}/timeout` | Reivindica fim por tempo esgotado após conferência no servidor | `200 OK` (`GameEventDTO`) |
| `GET /games/ratings/me` | Retorna ratings do usuário nas 4 categorias | `200 OK` (`List<PlayerRatingDTO>`) |
| `GET /games/history` | Histórico paginado de partidas finalizadas (`category`, `page`, `size`) | `200 OK` (`Page<GameHistoryItemDTO>`) |
| `GET /games/ranking` | Ranking paginado por categoria (`category`, `page`, `size`) | `200 OK` (`Page<LeaderboardEntryDTO>`) |

### 11.2 Endpoints REST — Matchmaking (`/games/matchmaking`, [MatchmakingController](../backend/src/main/java/com/quadcore/Ratingup/controller/MatchmakingController.java))

| Método e Caminho | Descrição | Retorno principal |
| :--- | :--- | :--- |
| `POST /games/matchmaking/join` | Entra na fila ou realiza pareamento imediato | `200 OK` (`MatchmakingQueueResponseDTO`) |
| `DELETE /games/matchmaking/leave` | Sai da fila `WAITING` | `204 No Content` |
| `GET /games/matchmaking/status` | Consulta entrada `WAITING` atual (ou `204` se fora da fila) | `200 OK` / `204 No Content` |

### 11.3 Tópicos e Eventos STOMP

- **`/topic/game/{gameId}` (`GameEventDTO`):**
  - `STARTED`: segundo jogador entrou na mesa aberta (`GameBoard` chama `sync()`).
  - `MOVE`: lance válido executado; inclui `from`, `to`, `fen`, `turn`, `boardStatus`, `capture`, `legalMoves`, relógios e variações de rating se a partida terminou.
  - `RESIGNED`, `TIMEOUT`, `ABANDONED`: encerramentos sem novo lance no tabuleiro.
  - `PLAYER_DISCONNECTED` e `PLAYER_RECONNECTED`: avisos de queda/retorno com `affectedSide` e `reconnectGraceSeconds`.
- **`/topic/matchmaking/{userId}` (`MatchmakingNotificationDTO`):**
  - `MATCH_FOUND`: pareamento concluído com `gameId`, `assignedColor`, apelido/avatar do oponente e controle de tempo.
  - `QUEUE_EXPIRED`: tempo máximo de 180s na fila excedido.

---

## 12. Testes Automatizados

- **Backend (JUnit 5 + Mockito):** testes em `backend/src/test/java/com/quadcore/Ratingup/` cobrindo regras de partida (`GameServiceTest`, `GameSessionServiceTest`, `GameFinalizationServiceTest`, `GamePresenceServiceTest`, `GameHistoryServiceTest`), cálculo Elo e nível (`EloCalculatorTest`, `EloRatingServiceTest`, `SkillLevelServiceTest`), anti-cheat (`AntiCheatServiceTest`), matchmaking (`MatchmakingServiceTest`, `MatchmakingEventListenerTest`), interceptadores WebSocket (`GameChannelInterceptorTest`, `WebSocketPresenceListenerTest`) e controllers (`GameControllerTest`, `MatchmakingControllerTest`).
- **Frontend (Jest):** testes para `GameBoard`, `Lobby`, `PlayerInfoComponent`, `GameResultModalComponent`, `MatchmakingPanelComponent`, `RatingsPanelComponent`, `HistoryPanelComponent`, `LeaderboardPanelComponent`, `GameSocketService`, `MatchmakingService` e `ChessAudioService`.
- **E2E / API (Robot Framework):** suíte completa em [multiplayer_and_matchmaking_tests.robot](../tests/api/multiplayer_and_matchmaking_tests.robot) validando criação/entrada em mesas, matchmaking, execução de lances, desistência, histórico e ranking.
