# ADR-002: Arquitetura do Sistema de Conquistas (Gamificação)

| Campo | Valor |
| :--- | :--- |
| **Status** | Aceito |
| **Data** | 2026-12-02 |
| **Contexto** | Sistema de Conquistas e Gamificação — RatingUp |
| **Stack** | Spring Boot 4, Spring Application Events, PostgreSQL + Flyway, Angular 21, RxJS |

---

## 1. Contexto

O sistema de gamificação do **RatingUp** tem como objetivo registrar, avaliar e apresentar conquistas (*achievements*) alcançadas pelos usuários à medida que evoluem nas duas frentes principais da plataforma:
1. **Livro digital interativo:** conclusão de lições teóricas, exercícios práticos no tabuleiro (`BOARD`), quizzes de múltipla escolha (`MULTIPLE_CHOICE`) e capítulos completos.
2. **Modo multiplayer em tempo real:** participação e vitórias em partidas, execução de lances/táticas válidas, xeque-mates e evolução de rating Elo.

A plataforma já possui uma fundação estrutural parcialmente implementada no repositório, a qual deve ser aproveitada e consolidada sem quebrar compatibilidade nem alterar migrations já aplicadas:
- **Persistência (Flyway):** `V20__Create_achievements_table.sql` (tabelas `achievements` e `user_achievements`, além de 4 seeds iniciais) e `V21__Add_experience_user.sql` (coluna `users.experience`).
- **Backend:** `AchievementCategory`, `Achievement`, `UserAchievement`, `AchievementRepository`, `UserAchievementRepository`, `AchievementService`, `AchievementUnlockedEvent` e `AchievementController` (`GET /achievement`, `GET /achievement/me`, `GET /achievement/users/{userId}`).
- **Frontend:** `AchievementsService`, `AchievementNotifierService`, componente de vitrine `Achievements` (exibido no perfil) e modal de notificação `AchievementsUnlocked` (já integrado ao fluxo pós-fase e pós-partida).

Este documento formaliza as diretrizes teóricas e práticas que regem categorias, tipos, critérios de desbloqueio, estratégia de avaliação no backend, persistência/idempotência e recompensas do módulo de conquistas.

---

## 2. Categorias e Tipos de Conquistas

### 2.1 Categorias de Domínio (`AchievementCategory`)

Mantêm-se as três categorias já definidas no enum `AchievementCategory` e persistidas na migration `V20`:

| Categoria | Descrição e Escopo na Plataforma | Atividades Vinculadas |
| :--- | :--- | :--- |
| **`THEORETICAL`** | Reconhece a assimilação do conteúdo didático e o avanço estruturado no livro digital interativo. | Conclusão de lições teóricas, subtópicos, capítulos e acertos em quizzes de múltipla escolha. |
| **`TACTICAL`** | Reconhece o domínio prático de conceitos táticos e de precisão no tabuleiro. | Resolução de exercícios práticos (`BOARD`), execução de padrões táticos (como garfo/ataque duplo) e finalizações por xeque-mate. |
| **`CONSISTENCY`** | Reconhece constância, volume de prática competitiva e marcos de evolução no multiplayer e na conta. | Primeiras partidas, vitórias acumuladas, volume total de partidas finalizadas e patamares de rating Elo. |

> **Extensibilidade:** Caso surjam futuras dinâmicas sociais ou eventos especiais fora desses três eixos (ex.: `SOCIAL`), novas categorias deverão ser adicionadas via novo valor no enum `AchievementCategory` e nova migration Flyway, preservando integralmente os registros existentes da `V20`.

### 2.2 Tipos Quanto à Mecânica de Progresso

Independentemente da categoria de domínio, toda conquista se enquadra em um dos **três tipos operacionais** abaixo, todos representáveis pelas colunas `target_value` (`achievements`) e `current_progress` (`user_achievements`):

1. **Marco Único (*One-shot* / Binária):**
   - `target_value = 1`.
   - Desbloqueada imediatamente na primeira ocorrência válida do critério (ex.: `FIRST_MATCH`, `FIRST_MULTIPLAYER_VICTORY`, `TACTICAL_FORK`, `FIRST_LESSON`, `FIRST_CHECKMATE`).
2. **Acumulativa / Incremental (*Counter*):**
   - `target_value > 1`.
   - Cada ocorrência válida de evento soma um delta (`+1` por padrão) em `current_progress` até atingir `target_value` (ex.: `COMPLETE_10_LESSONS`, `PLAY_10_MATCHES`, `WIN_5_MATCHES`, `SOLVE_5_BOARD_PRACTICES`, `ANSWER_5_QUIZZES`).
3. **Limiar / Estado Absoluto (*Milestone*):**
   - `target_value` representa um patamar absoluto de uma métrica observada do jogador (ex.: rating Elo mínimo `>= 600` em qualquer categoria de tempo).
   - O progresso é atualizado de forma monotônica para o maior valor já observado (`max(current_progress, valorObservado)`), limitado a `target_value`, garantindo que oscilações futuras (ex.: queda posterior de rating) não regridam nem revoguem a conquista.

---

## 3. Critérios de Desbloqueio por Categoria e Tipo

A tabela abaixo consolida os critérios formais de avaliação no backend, cobrindo os 4 seeds já existentes na `V20` e o catálogo de expansão planejado via nova migration (`V25+`, respeitando a regra de imutabilidade das migrations aplicadas):

| Categoria | Tipo | Código (`code`) | Origem | Serviço / Evento Disparador | Critério Exato de Desbloqueio |
| :--- | :--- | :--- | :---: | :--- | :--- |
| `CONSISTENCY` | Marco Único (`target=1`) | `FIRST_MATCH` | `V20` | `GameFinalizationService.finish(...)` | Qualquer partida multiplayer transitar para `FINISHED` (`WHITE_WINS`, `BLACK_WINS` ou `DRAW`); creditada a ambos os participantes (`whitePlayer` e `blackPlayer`). |
| `CONSISTENCY` | Marco Único (`target=1`) | `FIRST_MULTIPLAYER_VICTORY` | `V20` | `GameFinalizationService.finish(...)` | Partida multiplayer transitar para `FINISHED` com `result == WHITE_WINS` (vencedor `whitePlayer`) ou `result == BLACK_WINS` (vencedor `blackPlayer`). Empates não pontuam. |
| `THEORETICAL` | Acumulativa (`target=10`) | `COMPLETE_10_LESSONS` | `V20` | `ProgressService.updateCurrentPhase(...)` | Incrementa `+1` sempre que o usuário conclui uma nova fase/lição válida no livro (requisições repetidas ou já concluídas são bloqueadas pelo `ProgressService`). |
| `TACTICAL` | Marco Único (`target=1`) | `TACTICAL_FORK` | `V20` | Avaliador tático via `chesslib` (prática `BOARD` / lance em partida) | Lance legal executado no tabuleiro coloca a peça movida atacando simultaneamente `>= 2` peças adversárias de valor relevante/desprotegidas (excluindo simples troca desfavorável imediata sem ganho tático); mantida como evolução dedicada do detector tático. |
| `CONSISTENCY` | Marco Único (`target=1`) | `FIRST_LOGIN` | `V25` | `UserService.loginUser(...)` | Primeiro acesso autenticado bem-sucedido do usuário à plataforma. |
| `THEORETICAL` | Marco Único (`target=1`) | `FIRST_LESSON` | `V25+` | `ProgressService.updateCurrentPhase(...)` | Primeira conclusão de fase/subtópico registrada para o usuário. |
| `THEORETICAL` | Marco Único (`target=1`) | `FIRST_CHAPTER_COMPLETED` | `V25+` | `ProgressService.updateCurrentPhase(...)` | Transição de conclusão do último subtópico de um capítulo para o capítulo seguinte. |
| `THEORETICAL` | Acumulativa (`target=5`) | `ANSWER_5_QUIZZES` | `V25+` | `MultipleChoiceService.answerQuiz(...)` | Incrementa `+1` ao responder corretamente um quiz de múltipla escolha válido (contabilizando apenas a primeira resposta correta por questão/subtópico para evitar farm). |
| `TACTICAL` | Acumulativa (`target=5`) | `SOLVE_5_BOARD_PRACTICES` | `V25+` | `SubtopicPracticeSessionService.performMovement(...)` | Incrementa `+1` quando a sessão prática de tabuleiro atinge estado concluído com sucesso. |
| `TACTICAL` | Marco Único (`target=1`) | `FIRST_CHECKMATE` | `V25+` | `GameFinalizationService.finish(...)` | Partida multiplayer finalizada com `endReason == CHECKMATE`; creditada exclusivamente ao vencedor. |
| `CONSISTENCY` | Acumulativa (`target=10`) | `PLAY_10_MATCHES` | `V25+` | `GameFinalizationService.finish(...)` | Incrementa `+1` para ambos os jogadores a cada partida finalizada (`FINISHED`). |
| `CONSISTENCY` | Acumulativa (`target=5`) | `WIN_5_MATCHES` | `V25+` | `GameFinalizationService.finish(...)` | Incrementa `+1` apenas para o vencedor quando `result != DRAW`. |
| `CONSISTENCY` | Limiar (`target=600`) | `REACH_RATING_600` | `V25+` | `GameFinalizationService.finish(...)` (após `EloRatingService.applyResult(...)`) | Observa o novo rating Elo do jogador na categoria da partida; atualiza `current_progress` de forma monotônica até `600` e desbloqueia quando `rating >= 600`. |

---

## 4. Estratégia de Avaliação: Tempo Real via Eventos vs. Batch/CRON

### Decisão

Adotar **avaliação em tempo real orientada a eventos internos de domínio do Spring (`ApplicationEventPublisher` + `@EventListener` / `@TransactionalEventListener`)**, mantendo os serviços de negócio (`ProgressService`, `SubtopicPracticeSessionService`, `MultipleChoiceService`, `GameFinalizationService`) desacoplados da lógica de avaliação de conquistas.

### Alternativas Consideradas

| Estratégia | Prós | Contras / Motivo da Decisão |
| :--- | :--- | :--- |
| **Tempo real via Eventos de Domínio Spring (Escolhida)** | Feedback imediato ao concluir lição ou partida; desacopla domínio e gamificação; zero infraestrutura externa adicional no Docker Compose; participa da mesma fronteira transacional. | Exige cuidado com exceções e idempotência na entrega de eventos (tratados na Seção 5). |
| **Batch / CRON (`@Scheduled`)** | Útil para varreduras agregadas pesadas ou recálculos retroativos em lote. | Latência incompatível com feedback imediato de gamificação: o usuário conclui uma lição ou vence uma partida e não vê a conquista desbloqueada no modal `AchievementsUnlocked`. Gera consultas periódicas desnecessárias ao banco. Fica reservada apenas para eventual backfill administrativo ou rankings temporais futuros. |
| **Chamada Direta Acoplada (`service -> AchievementService`)** | Fluxo linear explícito sem camada de eventos. | Aumenta acoplamento entre módulos, polui regras centrais de partida/livro com múltiplos códigos de conquistas e dificulta testes unitários isolados. |
| **Mensageria Externa (RabbitMQ / Kafka)** | Escala distribuída e retry persistente entre múltiplos microserviços. | Complexidade operacional injustificada para o estágio atual em instância única com PostgreSQL e Spring Boot. |

### Semântica Transacional e Consistência com o Frontend

1. **Avaliação na mesma transação (`@EventListener` / `TransactionPhase.BEFORE_COMMIT`):**
   - Os eventos produtores (ex.: conclusão de fase no livro, acerto em prática/quiz, finalização de partida multiplayer) são publicados pelos respectivos serviços dentro da transação em curso.
   - O listener de avaliação executa sincronamente **antes do commit** da transação de origem. Dessa forma, assim que a requisição REST (`POST /progresso/atualiza-fase`, `POST /games/{id}/moves`, etc.) responde ao cliente e o frontend executa `AchievementNotifierService.checkNewUnlocks()` (`GET /achievement/me`), a conquista e o XP já estão persistidos no PostgreSQL, eliminando *race conditions*.
2. **Efeitos colaterais pós-commit (`TransactionPhase.AFTER_COMMIT`):**
   - O `AchievementService` continua publicando `AchievementUnlockedEvent(user, achievement)` ao concluir uma conquista.
   - Consumidores de efeito colateral não transacional (como futura notificação push em tempo real via WebSocket STOMP ou telemetria/logs) devem usar `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` para evitar notificar o usuário caso a transação principal sofra rollback.
3. **Resiliência do fluxo principal:**
   - Falhas inesperadas no catálogo (ex.: conquista esperada ainda ausente no banco) ou em regras secundárias não devem derrubar o fluxo crítico de negócio sem rastreabilidade: os avaliadores devem validar parâmetros de entrada e tratar falhas não críticas com log estruturado em sub-bloco controlado ou `REQUIRES_NEW` quando aplicável, preservando o encerramento de partidas e o progresso do livro.

---

## 5. Persistência do Progresso e Garantia de Idempotência

### Modelo de Progresso

A tabela `user_achievements` armazena o estado individual por usuário e conquista:
- `current_progress` (`INT NOT NULL DEFAULT 0`)
- `is_completed` (`BOOLEAN NOT NULL DEFAULT FALSE`)
- `completed_at` (`TIMESTAMP NULL`)

O `AchievementService` deve prover dois caminhos claros de atualização:
- **Atualização incremental (`updateUserAchievement(userId, achievementCode, incrementProgress)`):**
  - Ignorar chamadas inválidas (`incrementProgress <= 0`) sem alterar estado.
  - Aplicar *clamp* explícito ao teto da conquista: `Math.min(achievement.getTargetValue(), currentProgress + incrementProgress)`.
- **Atualização por limiar/valor observado (`updateUserAchievementAbsolute(userId, achievementCode, observedValue)`):**
  - Atualizar apenas quando `observedValue > currentProgress`, aplicando *clamp* em `achievement.getTargetValue()`.

### Garantia de Idempotência em 3 Camadas

1. **Guarda de domínio no `AchievementService`:**
   - Se `userAchievement.isCompleted()` já for `true`, o método retorna imediatamente sem somar progresso, sem creditar `reward_experience` novamente e sem republicar `AchievementUnlockedEvent`.
2. **Integridade relacional e concorrência no PostgreSQL:**
   - A constraint `unique_key_user_achievement UNIQUE (user_id, achievement_id)` impede duplicidade de vínculo no banco.
   - Para evitar condição de corrida quando duas requisições simultâneas criam ou incrementam o mesmo registro `user_achievements` (ex.: múltiplos lances/eventos concorrentes), deve-se combinar leitura com lock ou captura segura de `DataIntegrityViolationException` com releitura antes da atualização.
3. **Idempotência nos eventos produtores:**
   - `ProgressService`: rejeita reenvio de fase já concluída (`PHASE_ALREADY_COMPLETED`), impedindo múltiplas contagens para a mesma lição.
   - `GameFinalizationService`: protege o encerramento único de cada `Game` com `@Version` (optimistic locking) + verificação `GAME_ALREADY_FINISHED`.
   - Práticas de tabuleiro e quizzes: a avaliação de conquistas acumulativas (`SOLVE_5_BOARD_PRACTICES`, `ANSWER_5_QUIZZES`) deve contabilizar apenas conclusões/acertos inéditos do usuário por subtópico/questão, evitando incremento repetido ao refazer o mesmo exercício.

---

## 6. Sistema de Recompensas

O sistema adota **três categorias primárias de recompensa**, alinhadas diretamente às tabelas `achievements`, `user_achievements` e `users`:

| Categoria de Recompensa | Persistência | Regra de Concessão | Papel na Experiência |
| :--- | :--- | :--- | :--- |
| **1. Pontos de Experiência (XP)** | `achievements.reward_experience` → `users.experience` | Creditada atomicamente uma única vez no momento da transição `is_completed: false -> true`. | Mede a progressão global do usuário na plataforma; faixas recomendadas: `50–100 XP` (marcos iniciais), `150–250 XP` (metas intermediárias), `300–500 XP` (marcos avançados). Base para exibição no perfil e futura derivação de níveis de conta. |
| **2. Títulos Honoríficos** | `achievements.reward_title` (`VARCHAR(50) NULL`) | Concedida opcionalmente em conquistas de marco ou domínio (ex.: `'Iniciante Promissor'`, `'Teórico'`, `'Tático'`). | Diferencia marcos relevantes com títulos exibidos nos cards de conquista e passíveis de evolução para seleção de título ativo no perfil do jogador. |
| **3. Reconhecimento Visual (Badges, Progresso e Pop-up)** | `user_achievements` + componentes Angular | Desbloqueio visual em tempo real via `AchievementNotifierService` e vitrine permanente no perfil. | Reforço positivo imediato ao usuário ao concluir uma etapa (`AchievementsUnlocked`) e histórico transparente do progresso (`currentProgress / targetValue`) para objetivos bloqueados ou em andamento (`Achievements`). |

---

## 7. Fluxo de Integração (Backend ↔ Frontend) e Contratos

```mermaid
sequenceDiagram
    participant U as Usuario (Angular)
    participant DOM as Service de Dominio
    participant PUB as ApplicationEventPublisher
    participant ACH as Listener + AchievementService
    participant DB as PostgreSQL
    participant NOTIF as AchievementNotifierService

    U->>DOM: Acao (avanca fase / vence partida)
    DOM->>PUB: Publica evento de dominio
    PUB->>ACH: @EventListener sincrono (mesma transacao)
    ACH->>DB: Atualiza user_achievements e users.experience
    ACH-->>PUB: Publica AchievementUnlockedEvent (se completou)
    DOM-->>U: HTTP 200 OK (commit concluido)
    U->>NOTIF: checkNewUnlocks() -> GET /api/achievement/me
    NOTIF-->>U: Diff com known IDs -> exibe AchievementsUnlocked
```

### Contratos de API e Ajustes Previstos

Endpoints REST expostos por `AchievementController`:
- `GET /achievement`: catálogo completo de conquistas (`AchievementResponseDTO`).
- `GET /achievement/me`: progresso e status de conclusão do usuário autenticado (`UserAchievementResponseDTO`).
- `GET /achievement/users/{userId}?onlyCompleted=true|false`: conquistas de outro usuário para exibição pública/social.

Ajustes identificados na auditoria da implementação atual para serem corrigidos nas próximas issues:
1. **Padronização do JSON de `UserAchievementResponseDTO`:** o campo `String Title` (com `T` maiúsculo) serializa como `"Title"` no Jackson, divergindo de `UserAchievement.title` em `Iachievement.ts` e deixando o título vazio no modal `AchievementsUnlocked`; deve ser corrigido para `String title`.
2. **Resiliência no frontend (`Achievements`):** adicionar callback `error:` na subscrição de `forkJoin` em `achievements.ts` para não manter `loading` preso em `true` em caso de falha HTTP, e restringir `AchievementCategory` em `Iachievement.ts` ao union literal `'THEORETICAL' | 'TACTICAL' | 'CONSISTENCY'`.
3. **Canal push opcional (evolução):** `AchievementNotifierService` já expõe o método `push(items)`, permitindo futura integração direta via WebSocket STOMP (`/topic/achievements/{userId}`) alimentado por um `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` sem alterar o contrato de UI.

---

## 8. Consequências, Trade-offs e Mapa de Status

### Benefícios
- **Desacoplamento limpo:** serviços de livro e multiplayer apenas emitem eventos semânticos de domínio, sem conhecer códigos ou regras de gamificação.
- **Consistência imediata:** avaliação síncrona na transação garante que `GET /achievement/me` pós-ação reflita imediatamente os desbloqueios, evitando notificações perdidas ou atrasadas.
- **Simplicidade operacional:** reaproveita PostgreSQL, Flyway e Spring Events já presentes na stack Docker sem introduzir filas externas ou jobs CRON pesados.

### Trade-offs e Pontos de Atenção
- **Avaliação síncrona na transação:** aumenta discretamente o tempo da requisição produtora em poucas queries leves por usuário; caso o catálogo cresça muito no futuro, recomenda-se filtrar regras pelo tipo de evento recebido (mapa/estratégia por evento) em vez de avaliar todas as conquistas a cada ação.
- **Sem *backfill* automático retroativo:** contas antigas não ganham conquistas passadas automaticamente apenas por eventos futuros; caso necessário no lançamento de novas conquistas, pode-se aplicar script SQL/serviço administrativo pontual.

### Mapa de Status (Implementado vs. Planejado)

| Capacidade | Status | Referências / Próximos Passos |
| :--- | :---: | :--- |
| Schema e seeds iniciais (`V20`, `V21`) | Implementado | `achievements`, `user_achievements`, `users.experience` |
| Entidades (`AchievementType`), repositórios e endpoints REST | Implementado | `Achievement`, `UserAchievement`, `AchievementController` |
| Expansão do modelo (`V25`), catálogo inicial de seeds e correção do DTO `title` | Implementado | `V25__Expand_achievements_model_and_seeds.sql`, `AchievementResponseDTO`, `UserAchievementResponseDTO` |
| Motor de avaliação, deduplicação (`V26`), idempotência e detector tático | Implementado | `AchievementService`, `AchievementEventListener`, `UserAchievementSource` (`V26`), `TacticalPatternDetector` |
| Emissão de eventos no login, livro, quizzes, práticas e multiplayer | Implementado | `UserService`, `ProgressService`, `SubtopicPracticeSessionService`, `MultipleChoiceService`, `GameFinalizationService`, `GameService` |
| Vitrine responsiva no perfil, toast animado com fila e interceptor de tráfego | Implementado | `Achievements`, `AchievementToastComponent`, `AchievementNotifierService`, `achievementTrafficInterceptor` |
| ADR e definição formal da arquitetura | Implementado | Este documento (`docs/adr/0002-sistema-conquistas.md`) |
| Cobertura Jest e testes de integração E2E | Implementado | Specs Angular/Jest e `tests/api/achievements_tests.robot` |
