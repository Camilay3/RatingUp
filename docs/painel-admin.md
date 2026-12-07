# Arquitetura e Funcionamento do Painel Administrativo — RatingUp

Este documento explica como o **Painel Administrativo** do **RatingUp** funciona de ponta a ponta: as tecnologias utilizadas (o que são e qual papel desempenham), a proteção em camadas (RBAC + guards + lazy loading), a gestão de usuários, a estruturação de capítulos/subtópicos, o editor de conteúdo das lições com validação via motor de xadrez, a pré-visualização da visão do aluno, os endpoints `/admin/**` e os testes.

---

## 1. Visão Geral

O Painel Administrativo (`/admin`) é uma área restrita a contas com perfil `ADMIN`, projetada para operar todo o conteúdo pedagógico e a moderação de contas sem exigir alterações manuais no banco:

- **Dashboard Administrativo:** visão geral e atalhos para usuários, capítulos, subtópicos e lições.
- **Gestão de Usuários:** listagem de contas, edição de dados cadastrais, criação de novos administradores, *soft delete* (desativação preservando histórico), reativação, bloqueio/desbloqueio e alteração de permissão (`USER` ↔ `ADMIN`).
- **Estrutura do Livro:** CRUD completo de **capítulos** (incluindo descrição e reordenação em lote) e de **subtópicos** (com tipo `BOARD` ou `MULTIPLE_CHOICE`, movimentação entre capítulos, reordenação e exclusão segura com ajuste de progresso).
- **Editor de Conteúdo das Lições:** edição do texto teórico, configuração de posições de tabuleiro (`FEN` + sequência de solução + respostas do oponente validadas pelo motor `chesslib`) e montagem de quizzes de múltipla escolha, além de **pré-visualização** idêntica à experiência do aluno.

---

## 2. Tecnologias Utilizadas e o Papel de Cada Uma

| Tecnologia | Camada | O que é e o que faz no RatingUp |
| :--- | :--- | :--- |
| **Spring Security + RBAC (`hasRole("ADMIN")`)** | Segurança (Backend) | **RBAC** (*Role-Based Access Control*) é o controle de acesso baseado em papéis (`Roles.USER` vs. `Roles.ADMIN`). Em [SecurityConfig.java](../backend/src/main/java/com/quadcore/Ratingup/config/security/SecurityConfig.java), toda rota `/admin/**` exige `ROLE_ADMIN` já no filtro HTTP. Além disso, cada serviço administrativo executa `validateAdminPermission(adminLogado)` para garantir que a conta administradora continua ativa e desbloqueada. |
| **Angular Lazy Loading + `CanActivateFn` (`adminGuard`)** | Roteamento / Segurança (Frontend) | **Lazy Loading** (`loadChildren` e `loadComponent`) significa carregar os arquivos JavaScript/CSS da área administrativa apenas quando alguém acessa `/admin`, mantendo o bundle inicial dos alunos mais leve ([app.routes.ts](../frontend/src/app/app.routes.ts)). Antes mesmo de baixar as rotas filhas, o guarda [adminGuard](../frontend/src/app/core/guards/admin-guard.ts) consulta `GET /api/conta/me` e redireciona quem não tem `role === 'ADMIN'`. |
| **Chesslib (`com.github.bhlangonijr:chesslib`)** | Validação Editorial (Backend) | Biblioteca Java de regras oficiais de xadrez usada em [AdminLessonContentService.java](../backend/src/main/java/com/quadcore/Ratingup/service/AdminLessonContentService.java). Ao salvar um exercício de tabuleiro no editor, o servidor carrega o `initialFen` e simula **cada lance** de `solutionMoves` alternado com `opponentMoves`, rejeitando exercícios com FEN inválido ou lances ilegais antes de gravar no banco. |
| **Soft Delete e Bloqueio (`active`, `deleted_at`, `blocked`)** | Integridade de Dados | Em vez de apagar um registro com `DELETE FROM users` (que quebraria chaves estrangeiras de partidas, histórico, conquistas e progresso), o admin marca `active = false` e preenche `deleted_at` (exclusão lógica reversível) ou `blocked = true` (bloqueio de login). O `User` implementa `UserDetails` usando esses campos em `isEnabled()` e `isAccountNonLocked()`. |
| **PostgreSQL + Flyway (`V22`, `V23`, `R__Insert_Admin.sql`)** | Persistência e Seed | Migrations versionadas adicionam colunas administrativas (`V22`, `V23`) e uma migration **repetível** (`R__Insert_Admin.sql`) — que o Flyway reexecuta automaticamente sempre que seu conteúdo muda — garante a existência da conta administradora inicial e seu progresso completo. |
| **Angular Material (`MatDialog`, `MatSnackBar`)** | Interface (Frontend) | Padroniza modais de cadastro/edição, caixas de confirmação reutilizáveis ([AdminConfirmDialogComponent](../frontend/src/app/components/admin/shared/admin-confirm-dialog/admin-confirm-dialog.component.ts)) e alertas de feedback nas telas de gestão. |

---

## 3. Segurança em Camadas e Fluxo de Acesso

```mermaid
flowchart TD
    U["Usuario acessa /admin"] --> G["adminGuard (CanActivate / CanActivateChild)"]
    G --> ME["GET /api/conta/me"]
    ME -->|"Nao autenticado (401/erro)"| L["Redireciona para /lading"]
    ME -->|"role != ADMIN"| H["Redireciona para /"]
    ME -->|"role == ADMIN"| LAZY["Carrega bundle lazy de ADMIN_ROUTES"]
    LAZY --> LAYOUT["AdminLayoutComponent + paginas admin"]
    LAYOUT -->|"Requisicoes HTTP /api/admin/**"| SEC["SecurityFilter + hasRole ADMIN"]
    SEC -->|"Sem cookie ou role USER"| E403["HTTP 401 / 403"]
    SEC -->|"ADMIN valido"| SVC["Services Admin (validateAdminPermission)"]
    SVC --> DB["PostgreSQL"]
```

### Rotas Lazy do Frontend ([admin.routes.ts](../frontend/src/app/components/admin/admin.routes.ts))

Todas as sub-rotas rodam dentro do shell [AdminLayoutComponent](../frontend/src/app/components/admin/admin-layout/admin-layout.component.ts):

| Caminho Angular | Componente | Função |
| :--- | :--- | :--- |
| `/admin/dashboard` | [AdminDashboardComponent](../frontend/src/app/components/admin/pages/admin-dashboard/admin-dashboard.component.ts) | Visão geral e atalhos do painel. |
| `/admin/usuarios` | [AdminUsersComponent](../frontend/src/app/components/admin/pages/admin-users/admin-users.component.ts) | Gestão de contas, permissões e bloqueios. |
| `/admin/capitulos` | [AdminChaptersComponent](../frontend/src/app/components/admin/pages/admin-chapters/admin-chapters.component.ts) | Estruturação e ordenação dos capítulos. |
| `/admin/capitulos/:chapterId/subtopicos` | [AdminSubtopicsComponent](../frontend/src/app/components/admin/pages/admin-subtopics/admin-subtopics.component.ts) | Subtópicos filtrados por capítulo específico. |
| `/admin/subtopicos` | [AdminSubtopicsComponent](../frontend/src/app/components/admin/pages/admin-subtopics/admin-subtopics.component.ts) | Listagem geral de subtópicos e vínculo com capítulos. |
| `/admin/licoes` | [AdminLessonsComponent](../frontend/src/app/components/admin/pages/admin-lessons/admin-lessons.component.ts) | Editor de conteúdo teórico, tabuleiros e questões. |

---

## 4. Módulos Funcionais do Painel

### 4.1 Gestão de Usuários (`AdminUserController` / `AdminUserService`)
Implementada em [AdminUserController.java](../backend/src/main/java/com/quadcore/Ratingup/controller/AdminUserController.java) e [AdminUserService.java](../backend/src/main/java/com/quadcore/Ratingup/service/AdminUserService.java), com interface em `AdminUsersComponent` e [AdminUserModalComponent](../frontend/src/app/components/admin/pages/admin-users/user-modal/admin-user-modal.component.ts):

- **Listagem e consulta:** `GET /admin/contas/listar` e `GET /admin/contas/buscar/{id}` retornam os usuários com status `active`, `blocked` e `role`.
- **Cadastro de novo admin (`POST /admin/cadastro`):** exige senha forte (8 a 12 caracteres com maiúscula, minúscula, número e símbolo), cria o usuário com `Roles.ADMIN` e inicializa seu registro em `progress`.
- **Edição (`PUT /admin/contas/{id}`):** atualiza `name`, `nickname`, `email` e `telefone`, validando unicidade no banco (`409 Conflict` se já existir em outro ID).
- **Soft Delete (`DELETE /admin/contas/{id}`) e Reativação (`PATCH /admin/contas/{id}/reativar`):** alterna `active` e preenche/limpa `deletedAt`.
- **Bloqueio (`PATCH /admin/contas/{id}/bloqueio`) e Alteração de Role (`PATCH /admin/contas/{id}/role`):** só permitem alteração em usuários ativos (`isActive() == true`).
- **Autoproteção administrativa:** o backend impede explicitamente que o administrador logado desative, bloqueie ou altere a própria permissão (`422` / `BusinessRuleViolationException`).

### 4.2 Gestão de Capítulos (`ChapterController` / `ChapterService`)
Implementada em [ChapterController.java](../backend/src/main/java/com/quadcore/Ratingup/controller/ChapterController.java) e [ChapterService.java](../backend/src/main/java/com/quadcore/Ratingup/service/ChapterService.java):

- **Listagem ordenada (`GET /admin/capitulos`):** ordena por `displayOrder` crescente e já retorna a contagem de subtópicos vinculados.
- **Unicidade de título e ordem dinâmica:** impede títulos duplicados (case-insensitive) e, ao criar ou atualizar `displayOrder`, desloca automaticamente a numeração dos demais capítulos (`incrementDisplayOrderFrom`).
- **Exclusão protegida (`DELETE /admin/capitulos/{id}`):** bloqueia exclusão (`422`) caso o capítulo ainda possua subtópicos vinculados e reorganiza a ordem dos capítulos restantes quando removido.
- **Reordenação em lote (`PATCH /admin/capitulos/reordenar`):** recebe a lista ordenada de todos os IDs e recalcula `displayOrder` em uma única transação.

### 4.3 Gestão de Subtópicos (`AdminSubtopicController` / `AdminSubtopicService`)
Implementada em [AdminSubtopicController.java](../backend/src/main/java/com/quadcore/Ratingup/controller/AdminSubtopicController.java) e [AdminSubtopicService.java](../backend/src/main/java/com/quadcore/Ratingup/service/AdminSubtopicService.java):

- **Filtro e ordenação:** `GET /admin/subtopicos` aceita `?chapterId=...` para exibir apenas os subtópicos de um capítulo ou todos agrupados por capítulo e `displayOrder`.
- **Tipo didático obrigatório:** cada subtópico define `SubtopicType` (`BOARD` para prática no tabuleiro ou `MULTIPLE_CHOICE` para quiz).
- **Movimentação e reordenação:** permite mover um subtópico de capítulo no `PUT /admin/subtopicos/{id}` ou reordenar em lote via `PATCH /admin/subtopicos/reordenar`.
- **Exclusão em cascata segura (`DELETE /admin/subtopicos/{id}`):** remove sessões de prática (`subtopic_practice_session`), opções e questões de múltipla escolha vinculadas ao subtópico, reorganiza o `displayOrder` restante e ajusta o progresso dos usuários para evitar que alguém fique preso em uma fase inexistente.

### 4.4 Editor de Conteúdo das Lições e Preview (`AdminLessonContentController`)
Gerenciado no backend por [AdminLessonContentController.java](../backend/src/main/java/com/quadcore/Ratingup/controller/AdminLessonContentController.java) e [AdminLessonContentService.java](../backend/src/main/java/com/quadcore/Ratingup/service/AdminLessonContentService.java), e no frontend por:
- [AdminLessonsComponent](../frontend/src/app/components/admin/pages/admin-lessons/admin-lessons.component.ts) (seletor e visão geral da lição)
- [AdminBoardEditorComponent](../frontend/src/app/components/admin/pages/admin-lessons/board-editor/admin-board-editor.component.ts) (editor de tabuleiro)
- [AdminQuizEditorComponent](../frontend/src/app/components/admin/pages/admin-lessons/quiz-editor/admin-quiz-editor.component.ts) (editor de questão e alternativas)
- [AdminLessonPreviewComponent](../frontend/src/app/components/admin/pages/admin-lessons/lesson-preview/admin-lesson-preview.component.ts) (pré-visualização da tela como o aluno verá)

**Regras de validação do conteúdo:**

1. **Texto teórico (`PUT /admin/licoes/{subtopicId}/conteudo`):** `content` obrigatório após `trim()`.
2. **Exercício de Tabuleiro (`BOARD` — `/admin/licoes/{subtopicId}/tabuleiros`):**
   - Exige `subtopic.getType() == SubtopicType.BOARD`.
   - Valida `initialFen` carregando em `new Board().loadFromFen(...)` via `chesslib`.
   - Valida formato UCI (`^[a-h][1-8][a-h][1-8][qrbn]?$`) em `solutionMoves` (obrigatório) e `opponentMoves` (opcional).
   - Garante `opponentMoves.size() <= Math.max(0, solutionMoves.size() - 1)` e simula **toda a sequência alternada** (`solution[i]` -> `opponent[i]`) checando `board.legalMoves()`.
   - Ao atualizar ou remover um tabuleiro, **apaga automaticamente sessões antigas** (`subtopicPracticeSessionRepository.deleteBySubtopicId(subtopicId)`) para nenhum aluno continuar jogando com um FEN desatualizado.
3. **Quiz de Múltipla Escolha (`MULTIPLE_CHOICE` — `/admin/licoes/{subtopicId}/questoes`):**
   - Exige `subtopic.getType() == SubtopicType.MULTIPLE_CHOICE`.
   - Cada subtópico possui no máximo uma questão; se informadas na criação, as opções iniciais devem ter **ao menos 2 alternativas**, sem texto repetido e **exatamente 1 marcada como correta**.
   - Endpoints granulares em `/questoes/{questionId}/opcoes` impedem excluir a opção correta atual ou deixar a questão com menos de `2` opções.

---

## 5. Migrations e Seed Administrativo

| Arquivo | O que faz |
| :--- | :--- |
| [V22__Add_status_columns_user.sql](../backend/src/main/resources/db/migration/V22__Add_status_columns_user.sql) | Adiciona `active`, `blocked` e `deleted_at` na tabela `users`. |
| [V23__Add_description_to_chapters.sql](../backend/src/main/resources/db/migration/V23__Add_description_to_chapters.sql) | Adiciona `description` (`TEXT`) na tabela `chapters` para exibição/gestão no painel. |
| [R__Insert_Admin.sql](../backend/src/main/resources/db/migration/R__Insert_Admin.sql) | Migration repetível que garante o admin padrão (`MasterAdmin`) com senha BCrypt e progresso inicial no último capítulo/subtópico seedado. |

---

## 6. Endpoints REST (`/admin/**`)

| Grupo | Método e Rota Backend | Finalidade |
| :--- | :--- | :--- |
| **Sessão Admin** | `GET /admin/me` | Retorna os dados do administrador autenticado. |
| **Usuários** | `GET /admin/contas/listar` | Lista todas as contas cadastradas. |
| **Usuários** | `GET /admin/contas/buscar/{id}` | Busca usuário por ID. |
| **Usuários** | `POST /admin/cadastro` | Cadastra nova conta `ADMIN`. |
| **Usuários** | `PUT /admin/contas/{id}` | Atualiza nome, nickname, e-mail e telefone. |
| **Usuários** | `DELETE /admin/contas/{id}` | Desativa conta (*soft delete*). |
| **Usuários** | `PATCH /admin/contas/{id}/reativar` | Reativa conta previamente desativada. |
| **Usuários** | `PATCH /admin/contas/{id}/role` | Altera permissão (`USER` ou `ADMIN`). |
| **Usuários** | `PATCH /admin/contas/{id}/bloqueio` | Bloqueia ou desbloqueia acesso do usuário. |
| **Capítulos** | `GET /admin/capitulos`, `GET /admin/capitulos/{id}` | Lista ordenados ou busca capítulo específico. |
| **Capítulos** | `POST /admin/capitulos`, `PUT /admin/capitulos/{id}`, `DELETE /admin/capitulos/{id}` | Cria, atualiza e exclui capítulo (sem subtópicos). |
| **Capítulos** | `PATCH /admin/capitulos/reordenar` | Reordena todos os capítulos em lote. |
| **Subtópicos** | `GET /admin/subtopicos` (`?chapterId=`), `GET /admin/subtopicos/{id}` | Lista (opcionalmente por capítulo) ou busca subtópico. |
| **Subtópicos** | `POST /admin/subtopicos`, `PUT /admin/subtopicos/{id}`, `DELETE /admin/subtopicos/{id}` | Cria, edita/move de capítulo e exclui com cascata. |
| **Subtópicos** | `PATCH /admin/subtopicos/reordenar` | Reordena os subtópicos de um capítulo em lote. |
| **Lições** | `GET /admin/licoes/{subtopicId}`, `PUT /admin/licoes/{subtopicId}/conteudo` | Consulta visão completa da lição e atualiza texto teórico. |
| **Lições (BOARD)** | `GET/POST/PUT/DELETE /admin/licoes/{subtopicId}/tabuleiros` | CRUD da posição FEN, lances de solução/oponente e explicação. |
| **Lições (Quiz)** | `GET/POST /admin/licoes/{subtopicId}/questoes`, `PUT/DELETE .../questoes/{questionId}` | CRUD do enunciado da questão de múltipla escolha. |
| **Lições (Opções)** | `GET/POST /admin/licoes/{subtopicId}/questoes/{questionId}/opcoes`, `PUT/DELETE .../opcoes/{optionId}` | CRUD das alternativas da questão. |

---

## 7. Testes Cobertos

- **Backend (JUnit / Mockito):** testes unitários dos serviços e controllers administrativos (`AdminUserService`, `ChapterService`, `AdminSubtopicService`, `AdminLessonContentService`) em `backend/src/test/java/`.
- **Frontend (Jest):** specs de `admin-guard.spec.ts`, layout, páginas administrativas, modais e serviços em `frontend/src/app/components/admin/` e `frontend/src/app/services/admin/`.
- **E2E API (Robot Framework):** suíte [admin_management_tests.robot](../tests/api/admin_management_tests.robot), cobrindo controle de acesso por role, CRUD de usuários/capítulos/subtópicos/lições e validações de negócio.
