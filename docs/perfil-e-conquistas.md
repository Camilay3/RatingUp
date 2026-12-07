# Arquitetura e Funcionamento de Perfil e Conquistas — RatingUp

Este documento explica de ponta a ponta como funcionam a **Tela de Perfil**, a gestão/personalização da conta (dados pessoais, senha, avatar e títulos) e o **Sistema de Conquistas (Gamificação)** do **RatingUp**, detalhando as tecnologias usadas, o motor de eventos em tempo real, as regras de idempotência, as tabelas no banco, os endpoints REST e os componentes Angular.

> Para decisões arquiteturais e histórico de design do módulo de gamificação, consulte também o [ADR-002: Sistema de Conquistas](adr/0002-sistema-conquistas.md).

---

## 1. Visão Geral

O módulo de **Perfil e Conquistas** concentra a identidade e a evolução do jogador dentro da plataforma:

- **Autenticação e Conta:** cadastro, login por cookie `HttpOnly` com JWT, atualização parcial de dados (`name`, `nickname`, `email`, `telefone`), alteração de senha com reautenticação, fluxo de recuperação de senha por e-mail com *rate limit* e exclusão de conta.
- **Personalização do Jogador:** seleção de **avatar** armazenado no MinIO (bucket `avatars`) e escolha de **título honorífico ativo** (`Iniciante` por padrão + títulos desbloqueados por conquistas, exibidos tanto no perfil quanto nos cards de jogadores do [Multiplayer](multiplayer.md)).
- **Progresso e XP:** exibição do capítulo atual desbloqueado no livro digital e da experiência acumulada (`users.experience`).
- **Motor de Conquistas em Tempo Real:** avaliação síncrona orientada a eventos de domínio do Spring ao realizar login, concluir lições/capítulos, resolver tabuleiros, acertar quizzes, executar garfos táticos e jogar/vencer partidas multiplayer.
- **Notificações Reativas no Frontend:** vitrine filtrável no perfil, modal contextual pós-lição/pós-partida e fila global de *toasts* animados disparados automaticamente após ações HTTP relevantes.

---

## 2. Tecnologias Utilizadas e o Papel de Cada Uma

| Tecnologia | Camada | O que é e o que faz no RatingUp |
| :--- | :--- | :--- |
| **JWT em Cookie `HttpOnly`** | Segurança / Sessão | **JWT** (*JSON Web Token*) é um token assinado que identifica o usuário autenticado sem exigir sessão em memória no servidor (*stateless*). Armazenado no cookie `token` com `HttpOnly=true` e `SameSite=Lax` ([AuthenticationController.java](../backend/src/main/java/com/quadcore/Ratingup/controller/AuthenticationController.java)), impede leitura via `document.cookie` no JavaScript (proteção contra XSS). O [SecurityFilter](../backend/src/main/java/com/quadcore/Ratingup/config/security/SecurityFilter.java) extrai esse cookie via [TokenCookieService](../backend/src/main/java/com/quadcore/Ratingup/service/TokenCookieService.java) e popula o `@AuthenticationPrincipal User`. |
| **BCrypt (`BCryptPasswordEncoder`)** | Segurança (Backend) | Algoritmo de *hashing* adaptativo com *salt* automático usado pelo Spring Security ([SecurityConfig.java](../backend/src/main/java/com/quadcore/Ratingup/config/security/SecurityConfig.java)). Garante que senhas nunca sejam salvas em texto puro no banco e permite validação segura no login, na troca de senha e na redefinição. |
| **MinIO (Object Storage S3-compatível)** | Armazenamento de Mídia | Servidor de armazenamento de objetos compatível com Amazon S3. No módulo de perfil, guarda as imagens de avatar disponíveis no bucket `avatars`, listadas pelo [AvatarService](../backend/src/main/java/com/quadcore/Ratingup/service/AvatarService.java) e servidas via [ImagesController](../backend/src/main/java/com/quadcore/Ratingup/controller/ImagesController.java) em `/api/images/avatars/{objectId}`. |
| **Spring Application Events (`@EventListener`)** | Domínio / Gamificação (Backend) | Mecanismo interno de publicação/assinatura de eventos do Spring Framework (`ApplicationEventPublisher`). Os serviços do livro, práticas e multiplayer emitem eventos semânticos (`LessonCompletedEvent`, `GameFinishedEvent`, etc.) e o [AchievementEventListener](../backend/src/main/java/com/quadcore/Ratingup/service/AchievementEventListener.java) os consome sincronamente dentro da mesma transação no PostgreSQL. |
| **PostgreSQL + Flyway** | Persistência e Evolução | Armazena contas (`users`), catálogo (`achievements`), progresso (`user_achievements`) e chaves de deduplicação (`user_achievement_sources`), versionados de forma imutável pelas migrations `V1`, `V5`, `V6`, `V20`, `V21`, `V25`, `V26` e `V27`. |
| **Angular Signals + RxJS (`forkJoin`, `firstValueFrom`)** | Estado Reativo (Frontend) | Signals gerenciam catálogo filtrado, fila FIFO de *toasts* e estado pendente de modais no [AchievementNotifierService](../frontend/src/app/services/achievements/achievements-notifier.service.ts) e na vitrine [Achievements](../frontend/src/app/components/achievements/achievements.ts); RxJS orquestra requisições HTTP em paralelo e cache de sessão em [AuthService](../frontend/src/app/services/user/auth.service.ts). |
| **HTTP Interceptor (`HttpInterceptorFn`)** | Rede / Automação (Frontend) | Interceptador funcional do Angular ([achievement-traffic.interceptor.ts](../frontend/src/app/core/interceptors/achievement-traffic.interceptor.ts)) que inspeciona respostas `2xx` do backend para inicializar o snapshot de conquistas em `GET /conta/me`, limpar o estado em `DELETE /auth/logout` e checar novos desbloqueios após ações de progresso, quiz, prática ou partidas. |
| **Angular Material (`MatDialog`, `MatSnackBar`)** | Interface (Frontend) | Fornece os modais isolados para edição de dados, troca de senha, seleção de avatar e seleção de título, além de feedback rápido em *snackbars* para erros e confirmações. |

---

## 3. Arquitetura e Fluxo de Avaliação em Tempo Real

```mermaid
sequenceDiagram
    actor U as Jogador (Angular)
    participant API as Service de Dominio
    participant PUB as ApplicationEventPublisher
    participant LIST as AchievementEventListener
    participant ACH as AchievementService
    participant DB as PostgreSQL
    participant INT as achievementTrafficInterceptor
    participant NOTIF as AchievementNotifierService

    U->>API: Acao HTTP POST (avanca fase / quiz / lance / partida)
    API->>PUB: Publica evento de dominio na transacao atual
    PUB->>LIST: "@EventListener sincrono"
    LIST->>ACH: evaluateIncremental(...) ou evaluateAbsolute(...)
    ACH->>DB: "INSERT ... ON CONFLICT DO NOTHING" em user_achievement_sources
    alt Origem inedita e conquista nao concluida
        ACH->>DB: Atualiza user_achievements e soma reward_experience em users.experience
        ACH-->>PUB: Publica AchievementUnlockedEvent
    end
    DB-->>API: Commit da transacao
    API-->>U: HTTP 200 OK
    INT->>NOTIF: Intercepta resposta 2xx e dispara checkNewUnlocks()
    NOTIF->>DB: GET /api/achievement/me
    NOTIF-->>U: Diff com IDs conhecidos -> exibe toast global e modal contextual
```

Como o `@EventListener` executa **dentro da mesma transação** do serviço que disparou o evento, quando a resposta HTTP `200 OK` chega ao navegador a conquista e o XP já estão persistidos no PostgreSQL — eliminando condições de corrida quando o interceptor consulta `/api/achievement/me` em seguida.

---

## 4. Tela de Perfil, Conta e Personalização

A tela de perfil é implementada por [ProfileComponent](../frontend/src/app/components/profile/profile.component.ts) (rota `/perfil`, protegida por [authGuard](../frontend/src/app/core/guards/auth-guard.ts)), que combina dados do usuário autenticado, capítulo atual (`GET /progresso/disponiveis`), atalhos de edição e a vitrine de conquistas (`#conquistas`).

### 4.1 Edição de Dados, Senha e Recuperação
- **Edição parcial (`PATCH /conta/me/atualizar`):** abre o modal [EditProfileComponent](../frontend/src/app/components/modais/edit-profile/edit-profile.component.ts) passando `fieldKey` (`nickname`, `name`, `email` ou `telefone`) e o valor atual. Após salvar, recarrega `authService.me(true)`.
- **Troca de senha (`PUT /auth/change-password`):** abre o modal [ChangePasswordComponent](../frontend/src/app/components/modais/change-password/change-password.component.ts). Ao confirmar com sucesso, encerra a sessão (`DELETE /auth/logout`) e redireciona para `/acesso`.
- **Recuperação de senha sem login (`AuthenticationController`):**
  1. `POST /auth/recover-password` (com *rate limit* por IP): envia e-mail com token temporário.
  2. `POST /auth/validate-token?token=...` (com *rate limit* por IP): valida o token e grava um cookie JWT de curta duração (`10` minutos).
  3. `POST /auth/reset-password`: redefine a senha usando o contexto autenticado pelo token temporário.
- **Exclusão da própria conta (`DELETE /conta/me/deletar`):** realiza *hard delete* da conta do usuário autenticado e retorna HTTP `204 No Content`.

### 4.2 Seleção de Avatar (MinIO)
1. Ao clicar no avatar, [ProfileComponent](../frontend/src/app/components/profile/profile.component.ts) abre [AvatarSelectorComponent](../frontend/src/app/components/modais/avatar-selector/avatar-selector.component.ts).
2. O modal chama `GET /avatar/avatar-list` ([AvatarController](../backend/src/main/java/com/quadcore/Ratingup/controller/AvatarController.java)), que consulta todos os registros da tabela `images` cujo `bucket_name` é `"avatars"`.
3. Ao escolher uma imagem, envia `PATCH /avatar/update` com `{ imageName }`. O [AvatarService](../backend/src/main/java/com/quadcore/Ratingup/service/AvatarService.java) grava `users.avatarurl = "/images/avatars/" + image.getObjectId()`.
4. Caso o usuário ainda não possua `avatarUrl`, o frontend exibe `/userDefault.webp`.

### 4.3 Títulos Honoríficos Selecionáveis
Introduzidos na migration [V27__Add_active_title_to_users_and_first_login_title.sql](../backend/src/main/resources/db/migration/V27__Add_active_title_to_users_and_first_login_title.sql):
- Todo usuário nasce com `users.active_title = 'Iniciante'` (constante `User.DEFAULT_TITLE`).
- A conquista `FIRST_LOGIN` também concede `'Iniciante'`; conquistas mais avançadas concedem títulos adicionais (`Estudioso`, `Praticante`, `Finalizador`, `Teórico`, `Tático`, `Iniciante Promissor`, `Veterano`, `Competidor`, `Estrategista`).
- No perfil, o botão de título abre [TitleSelectorComponent](../frontend/src/app/components/modais/title-selector/title-selector.component.ts), que busca `GET /achievement/me/titles` (sempre incluindo `'Iniciante'` + `reward_title` das conquistas concluídas) e salva via `PATCH /achievement/me/title`.
- O backend valida se o título realmente pertence aos títulos desbloqueados pelo jogador; caso contrário, retorna HTTP `422` (`TITLE_NOT_UNLOCKED`).
- O `activeTitle` escolhido aparece no perfil e também nos cards dos jogadores durante partidas multiplayer ([PlayerInfoComponent](../frontend/src/app/components/player-info/player-info.component.ts)).

---

## 5. Motor de Conquistas (Gamificação)

### 5.1 Categorias e Tipos de Mecânica
- **Categorias (`AchievementCategory`):**
  - `THEORETICAL`: avanço no livro digital, capítulos concluídos e acertos em quizzes.
  - `TACTICAL`: exercícios práticos no tabuleiro (`BOARD`), xeque-mates e padrões táticos (garfo).
  - `CONSISTENCY`: primeiro login, volume de partidas, vitórias e patamares de rating Elo.
- **Tipos (`AchievementType`):**
  - `ONE_SHOT`: marco binário (`target_value = 1`), desbloqueado na primeira ocorrência válida.
  - `INCREMENTAL`: contador cumulativo (`target_value > 1`) com soma de `+1` a cada origem inédita, limitado a `target_value`.
  - `MILESTONE`: limiar absoluto de estado (ex.: rating Elo); atualiza de forma monotônica (`max(current_progress, observedValue)`), nunca regredindo se o rating cair depois.

### 5.2 Catálogo Atual (13 Conquistas)

| Código | Categoria | Tipo | Meta | XP | Título Recompensa | Evento Disparador |
| :--- | :--- | :--- | :---: | :---: | :--- | :--- |
| `FIRST_LOGIN` | `CONSISTENCY` | `ONE_SHOT` | `1` | `25` | `Iniciante` | `UserLoggedInEvent` |
| `FIRST_LESSON` | `THEORETICAL` | `ONE_SHOT` | `1` | `50` | — | `LessonCompletedEvent` |
| `COMPLETE_10_LESSONS` | `THEORETICAL` | `INCREMENTAL` | `10` | `200` | `Teórico` | `LessonCompletedEvent` |
| `FIRST_CHAPTER_COMPLETED` | `THEORETICAL` | `ONE_SHOT` | `1` | `150` | `Estudioso` | `LessonCompletedEvent` (`chapterCompleted=true`) |
| `ANSWER_5_QUIZZES` | `THEORETICAL` | `INCREMENTAL` | `5` | `150` | — | `QuizAnsweredEvent` (`correct=true`) |
| `SOLVE_5_BOARD_PRACTICES` | `TACTICAL` | `INCREMENTAL` | `5` | `150` | `Praticante` | `BoardPracticeCompletedEvent` |
| `TACTICAL_FORK` | `TACTICAL` | `ONE_SHOT` | `1` | `150` | `Tático` | `TacticalMoveEvent` (`forkExecuted=true`) |
| `FIRST_CHECKMATE` | `TACTICAL` | `ONE_SHOT` | `1` | `150` | `Finalizador` | `GameFinishedEvent` (`endReason=CHECKMATE`, vencedor) |
| `FIRST_MATCH` | `CONSISTENCY` | `ONE_SHOT` | `1` | `50` | — | `GameFinishedEvent` (ambos jogadores) |
| `PLAY_10_MATCHES` | `CONSISTENCY` | `INCREMENTAL` | `10` | `200` | `Veterano` | `GameFinishedEvent` (ambos jogadores) |
| `FIRST_MULTIPLAYER_VICTORY` | `CONSISTENCY` | `ONE_SHOT` | `1` | `100` | `Iniciante Promissor` | `GameFinishedEvent` (vencedor) |
| `WIN_5_MATCHES` | `CONSISTENCY` | `INCREMENTAL` | `5` | `250` | `Competidor` | `GameFinishedEvent` (vencedor) |
| `REACH_RATING_600` | `CONSISTENCY` | `MILESTONE` | `600` | `300` | `Estrategista` | `GameFinishedEvent` (`ratingAfter >= 600`) |

### 5.3 Idempotência, Deduplicação (`V26`) e Detector Tático
Para impedir ganhos duplicados (*farm*) e condições de corrida, o [AchievementService](../backend/src/main/java/com/quadcore/Ratingup/service/AchievementService.java) aplica três barreiras:

1. **Deduplicação por origem (`user_achievement_sources`):** antes de somar progresso incremental, `registerSourceIfAbsent` insere `(user_id, achievement_code, source_key)` com chave única. Exemplos reais de `sourceKey` usados no [AchievementEventListener](../backend/src/main/java/com/quadcore/Ratingup/service/AchievementEventListener.java):
   - `LOGIN`, `FORK`
   - `LESSON:{chapter}:{subtopic}`, `CHAPTER:{chapter}`
   - `BOARD:{subtopicId}`, `QUIZ:{subtopicId}`
   - `GAME:{gameId}`
   Se o mesmo quiz, prática ou partida disparar evento repetido, o `INSERT ... ON CONFLICT DO NOTHING` retorna `0` e o incremento é ignorado.
2. **Lock de linha por usuário/conquista:** `lockOrCreateProgress` garante a existência da linha em `user_achievements` e aplica `SELECT ... FOR UPDATE` (`findForUpdate`), evitando duas requisições simultâneas somarem XP duas vezes.
3. **Guarda de conclusão:** se `userAchievement.isCompleted()` já for `true`, o método retorna imediatamente sem alterar `current_progress` nem somar `users.experience`.

**Detector Tático (`TacticalPatternDetector`):** em lances de prática `BOARD` e partidas multiplayer, [TacticalPatternDetector.java](../backend/src/main/java/com/quadcore/Ratingup/service/TacticalPatternDetector.java) usa `chesslib` para calcular todas as casas atacadas pela peça recém-movida (`PAWN`, `KNIGHT`, `BISHOP`, `ROOK`, `QUEEN`, `KING`) e verifica se ela ataca simultaneamente **2 ou mais peças adversárias não-peões** — disparando `TacticalMoveEvent`.

### 5.4 Experiência Visual no Frontend
- **Interceptor automático ([achievement-traffic.interceptor.ts](../frontend/src/app/core/interceptors/achievement-traffic.interceptor.ts)):**
  - Em `GET /conta/me`, inicializa o conjunto `known` de conquistas concluídas (sem mostrar popup retroativo no login).
  - Em `DELETE /auth/logout`, limpa fila e estado (`notifier.reset()`).
  - Em `POST` para `/progresso/atualiza-fase`, `/multiple-choice/session/quiz/answer`, `/subtopic-practice` e `/games/.../(moves|resign|timeout)`, chama `notifier.checkNewUnlocks()`.
- **Fila FIFO de toasts ([AchievementToastComponent](../frontend/src/app/components/achievements/achievement-toast/achievement-toast.component.ts)):** exibe uma conquista por vez por `5000ms` (pausa ao passar o mouse) e mostra quantas ainda restam na fila (`remainingToastCount`).
- **Modal contextual ([AchievementsUnlocked](../frontend/src/app/components/achievements/achievements-unlocked/achievements-unlocked/achievements-unlocked.ts)):** usado na conclusão de subtópicos e partidas para destacar os desbloqueios recentes antes de continuar.
- **Vitrine completa ([Achievements](../frontend/src/app/components/achievements/achievements.ts)):** carrega `/achievement` + `/achievement/me` (ou `/achievement/users/{userId}`), mescla progresso percentual, ordena concluídas/em andamento primeiro e permite filtrar por `Todas`, `Teórica`, `Tática` e `Consistência`.

---

## 6. Tabelas e Migrations

| Tabela | Migrations Principais | Papel |
| :--- | :--- | :--- |
| `users` | `V1`, `V5`, `V6`, `V21`, `V22`, `V27` | Dados cadastrais, `role`, `avatarurl`, `creation_date`, `experience`, `active`, `blocked`, `deleted_at` e `active_title` (default `'Iniciante'`). |
| `achievements` | `V20`, `V25`, `V27` | Catálogo das conquistas (`code`, `title`, `description`, `category`, `type`, `target_value`, `reward_experience`, `reward_title`). |
| `user_achievements` | `V20`, `V25` | Progresso individual (`current_progress`, `is_completed`, `completed_at`, `updated_at`) com `UNIQUE (user_id, achievement_id)`. |
| `user_achievement_sources` | `V26` | Registro idempotente de origens já contabilizadas (`UNIQUE (user_id, achievement_code, source_key)`). |

---

## 7. Endpoints REST

### Conta, Autenticação e Avatares

| Método | Rota Backend | Controller | Finalidade |
| :--- | :--- | :--- | :--- |
| `POST` | `/conta/cadastro` | [UserController](../backend/src/main/java/com/quadcore/Ratingup/controller/UserController.java) | Cadastro de novo usuário (`ROLE_USER`). |
| `GET` | `/conta/me` | `UserController` | Retorna o perfil do usuário autenticado (`ProfileResponseDTO`). |
| `PATCH` | `/conta/me/atualizar` | `UserController` | Atualiza parcialmente `name`, `nickname`, `email` ou `telefone`. |
| `DELETE` | `/conta/me/deletar` | `UserController` | Exclui a conta autenticada (`204 No Content`). |
| `POST` | `/auth/login` | [AuthenticationController](../backend/src/main/java/com/quadcore/Ratingup/controller/AuthenticationController.java) | Autentica e grava cookie JWT `HttpOnly` (7 dias). |
| `DELETE` | `/auth/logout` | `AuthenticationController` | Limpa o cookie `token` (`maxAge=0`). |
| `PUT` | `/auth/change-password` | `AuthenticationController` | Altera a senha do usuário autenticado. |
| `POST` | `/auth/recover-password` | `AuthenticationController` | Solicita e-mail de redefinição (com *rate limit*). |
| `POST` | `/auth/validate-token` | `AuthenticationController` | Valida token de recuperação e gera cookie temporário (10 min). |
| `POST` | `/auth/reset-password` | `AuthenticationController` | Define nova senha após validar o token. |
| `GET` | `/avatar/avatar-list` | [AvatarController](../backend/src/main/java/com/quadcore/Ratingup/controller/AvatarController.java) | Lista imagens disponíveis no bucket `avatars`. |
| `PATCH` | `/avatar/update` | `AvatarController` | Seleciona o avatar do usuário logado. |

### Conquistas e Títulos ([AchievementController](../backend/src/main/java/com/quadcore/Ratingup/controller/AchievementController.java))

| Método | Rota Backend | Parâmetros / Body | Finalidade |
| :--- | :--- | :--- | :--- |
| `GET` | `/achievement` | `?category=...&type=...` | Lista o catálogo completo com filtros opcionais. |
| `GET` | `/achievement/{code}` | `code` | Consulta detalhes de uma conquista pelo código. |
| `GET` | `/achievement/me` | `?onlyCompleted=false&category=...` | Lista progresso e conquistas do usuário autenticado. |
| `GET` | `/achievement/me/titles` | — | Lista os títulos já desbloqueados pelo usuário (inclui `'Iniciante'`). |
| `PATCH` | `/achievement/me/title` | `{ "title": "..." }` | Define o `activeTitle` do usuário autenticado. |
| `GET` | `/achievement/users/{userId}` | `?onlyCompleted=true&category=...` | Expositor de conquistas de outro jogador. |

> **Nota de roteamento:** no ambiente completo com proxy reverso Nginx, o frontend chama essas rotas com o prefixo `/api` (ex.: `/api/conta/me`, `/api/achievement/me`).

---

## 8. Testes Cobertos

- **Backend (JUnit / Mockito):** testes unitários cobrindo `AchievementService`, `AchievementEventListener`, `TacticalPatternDetector`, `UserService` e controllers em `backend/src/test/java/`.
- **Frontend (Jest):** specs de [ProfileComponent](../frontend/src/app/components/profile/profile.component.spec.ts), `TitleSelectorComponent`, `Achievements`, `AchievementNotifierService`, `AchievementToastComponent` e `achievement-traffic.interceptor.spec.ts`.
- **E2E API (Robot Framework):** suítes [user_profile_tests.robot](../tests/api/user_profile_tests.robot), [achievements_tests.robot](../tests/api/achievements_tests.robot), [login_tests.robot](../tests/api/login_tests.robot) e [health_and_auth_tests.robot](../tests/api/health_and_auth_tests.robot).
