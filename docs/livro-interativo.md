# Arquitetura e Funcionamento do Livro Digital Interativo — RatingUp

Este documento explica como o **Livro Digital Interativo** do **RatingUp** funciona de ponta a ponta: as tecnologias usadas na experiência 3D de leitura, nos tabuleiros de treino, nos quizzes e na entrega de imagens em cache; como ocorre a paginação automática do sumário e das folhas; como funciona o desbloqueio sequencial de fases; e todos os endpoints, tabelas e testes envolvidos.

---

## 1. Visão Geral

O livro digital interativo é a trilha principal de ensino de xadrez em português da plataforma (rota `/`, protegida por [authGuard](../frontend/src/app/core/guards/auth-guard.ts)):

- **Interface em formato de livro físico 3D:** capa (`capa.webp`), contracapas, sumário paginado dinamicamente conforme a altura da janela, folhas viráveis frente/verso com animações CSS 3D, atalhos de teclado (`←` / `→`), botão de salto rápido (`multiplasPaginas`) e sons realistas de abertura, fechamento e folheio.
- **Progressão sequencial garantida:** cada aluno mantém um ponteiro `(chapter, subtopic)` na tabela `progress`. Subtópicos já concluídos exibem estrela, a fase atual exibe cadeado aberto e fases futuras ficam bloqueadas até a conclusão da etapa corrente.
- **Lições híbridas (Teoria + Prática):** ao abrir um subtópico desbloqueado (`/subtopico`), o aluno lê a explicação teórica e resolve uma prática obrigatória no próprio navegador:
  - **`BOARD`:** desafio interativo no tabuleiro (Chessground + validação autoritativa no backend via `chesslib` com lances de resposta automática do oponente).
  - **`MULTIPLE_CHOICE`:** quiz teórico de múltipla escolha com feedback imediato.
- **Integração com Gamificação e Mídia:** concluir lições, capítulos, tabuleiros ou quizzes dispara eventos do motor de conquistas (veja [Perfil e Conquistas](perfil-e-conquistas.md)), e as ilustrações dos subtópicos são servidas do MinIO com cache de 30 dias no Nginx.

---

## 2. Tecnologias Utilizadas e o Papel de Cada Uma

| Tecnologia | Camada | O que é e o que faz no RatingUp |
| :--- | :--- | :--- |
| **CSS 3D Transforms (`perspective`, `rotateY`)** | Interface 3D (Frontend) | Recursos nativos de CSS usados em [SheetComponent](../frontend/src/app/components/sheet/sheet.component.ts) e [BookComponent](../frontend/src/app/components/book/book.component.ts) para rotacionar cada folha frente/verso em torno da lombada, recalculando `z-index` dinamicamente para manter a pilha de páginas realista durante o folheio. |
| **`ResizeObserver` + HTML5 `Audio`** | UX / Mídia (Frontend) | O `ResizeObserver` recalcula automaticamente quantos itens cabem no sumário (`splitSummaryIntoHomePages`) quando a tela muda de tamanho. O [AudioService](../frontend/src/app/services/book/audio.service.ts) pré-carrega e toca os áudios em `frontend/public/livro/sounds/` (`openCover.mp3`, `closeCover.mp3`, `flipPage.wav`, `flipPages.wav`). |
| **Chessground + FEN / UCI** | Tabuleiro Didático (Frontend) | Biblioteca visual leve usada por [ChessBoard](../frontend/src/app/components/chess-board/chess-board.ts) para renderizar peças e capturar movimentos do aluno, comunicando-se via coordenadas (`orig`/`dest`) e **FEN** (*Forsyth–Edwards Notation*, string que descreve toda a posição do tabuleiro). |
| **Chesslib (`com.github.bhlangonijr:chesslib`)** | Motor de Validação (Backend) | Biblioteca Java que valida se o lance enviado pelo aluno é legal (`board.legalMoves()`), executa a jogada, compara com `solution_moves`, dispara o lance automático do oponente (`opponent_moves`), detecta xeque/xeque-mate/empate e aciona o detector de garfo tático em [SubtopicPracticeSessionService](../backend/src/main/java/com/quadcore/Ratingup/service/SubtopicPracticeSessionService.java). |
| **MinIO + Validação por Magic Bytes** | Armazenamento de Imagens | Object storage S3-compatível onde ficam as ilustrações do livro (bucket `book`). O [ImagesService](../backend/src/main/java/com/quadcore/Ratingup/service/ImagesService.java) valida o tamanho máximo (`app.upload.max-size`), o MIME type (`JPEG`, `PNG`, `WEBP`) e os **magic bytes** (assinatura binária real do arquivo) antes de gravar no bucket e na tabela `images`. |
| **Nginx Proxy Cache (`img_cache`)** | Performance / Infraestrutura | Configurado em [01 - ratingup.conf](../infra/nginx/http.d/01%20-%20ratingup.conf) e [nginx.conf](../infra/nginx/nginx.conf): armazena em disco as respostas `200` de `/api/images/**` por **30 dias** (`Cache-Control: public, immutable`), evitando que o backend e o MinIO precisem reler a mesma ilustração a cada virada de página. |
| **PostgreSQL + Flyway (`V1`–`V16`)** | Persistência | Armazena capítulos, subtópicos, conteúdo teórico, posições/respostas de tabuleiro, sessões de prática, questões/opções de quiz, imagens e progresso por usuário. |
| **SweetAlert2 + `MatSnackBar`** | Feedback (Frontend) | Exibe pop-ups de acerto em quizzes ([Quiz](../frontend/src/app/components/quiz/quiz.ts)) e avisos discretos de erro ou bloqueio de fase. |

---

## 3. Arquitetura e Jornada Completa do Aluno

```mermaid
flowchart LR
    B["BookComponent (/)"] -->|"GET /api/progresso/disponiveis + /api/livro/paginas"| P["Monta capas, sumario dinamico e folhas bloqueadas/abertas"]
    P -->|"Clica em subtopico desbloqueado"| TR["TransitionOverlayComponent -> navega para /subtopico"]
    TR --> SUB["SubtopicoComponent"]
    SUB -->|"GET /api/subtopics/{id}/content e /type"| SPLIT{"Tipo da licao?"}
    SPLIT -->|"BOARD"| CB["ChessBoard -> POST /practice-sessions/session/start e /move"]
    SPLIT -->|"MULTIPLE_CHOICE"| QZ["Quiz -> GET /multiple-choice/session/quiz/{id} e POST .../answer"]
    CB -->|"Status COMPLETED"| DONE["Habilita concluirSubtopico()"]
    QZ -->|"Resposta correta"| DONE
    DONE -->|"POST /api/progresso/atualiza-fase"| PG["ProgressService avanca (chapter, subtopic) + LessonCompletedEvent"]
    PG --> ACH["Verifica conquistas e retorna ao Livro com animacao"]
```

---

## 4. Estrutura do Livro 3D e Paginação

### 4.1 Montagem das Páginas no Backend (`BookService`)
Ao chamar `GET /livro/paginas`, [BookService.buildBook()](../backend/src/main/java/com/quadcore/Ratingup/service/BookService.java):

1. Busca todos os capítulos ordenados por `displayOrder` crescente (`chaptersRepository.findAllByOrderbyOrderAsc()`).
2. Constrói uma lista linear alternando cada capítulo (`type: "capitulo"`) seguido de seus subtópicos (`type: "subtópico"`).
3. Para cada subtópico, gera automaticamente a URL da imagem em `buildImageUrl`:
   - normaliza o título removendo acentos, parênteses, vírgulas e trocando espaços por `-` + `.png` (ex.: `"O Tabuleiro"` -> `O-Tabuleiro.png`);
   - busca na tabela `images`; se não existir imagem específica, aplica *fallback* para `default.png`;
   - devolve `/images/book/{objectId}`.
4. Agrupa os itens de 2 em 2 formando objetos `PageDTO(front, verse)` (cada `PageDTO` corresponde à frente e ao verso de uma folha física).

### 4.2 Montagem do Livro Físico no Frontend (`BookComponent`, `SheetComponent`, `PageComponent`)
No frontend, [BookComponent](../frontend/src/app/components/book/book.component.ts) busca primeiro o progresso atual do aluno (`GET /progresso/disponiveis`) e depois as folhas (`GET /livro/paginas`), marcando cada subtópico com dois flags visuais:

- **`isBlocked`:** verdadeiro se `chapterId > capituloAtual` ou se `(chapterId === capituloAtual && displayOrder > subtopicoAtual)`.
- **`lockOpen`:** verdadeiro apenas para a fase atual exata (`chapterId === capituloAtual && displayOrder === subtopicoAtual`).

Em seguida, `buildBookFromPages()` monta a sequência física completa:
1. `{ capa: 'capa.webp', frenteCapa: true }` (capa frontal + contracapa interna).
2. Páginas de **Sumário (`type: 'home'`)**, divididas dinamicamente por `splitSummaryIntoHomePages()` conforme a altura disponível calculada pelo `ResizeObserver`.
3. Todas as folhas de conteúdo (`...this.pages`).
4. `{ capa: 'quartaCapa.webp' }` (contracapa traseira).

Cada folha é renderizada por [SheetComponent](../frontend/src/app/components/sheet/sheet.component.ts) e cada face por [PageComponent](../frontend/src/app/components/page/page.component.ts). Ao clicar em um subtópico desbloqueado, `PageComponent.acessarSubtopico()` dispara um efeito visual de transição com [TransitionService](../frontend/src/app/services/transition/transition.service.ts) / `TransitionOverlayComponent` e navega para `/subtopico` levando `subtopicId` no `history.state`.

---

## 5. Sistema de Progresso e Desbloqueio Sequencial

O avanço de fases é controlado por [ProgressController](../backend/src/main/java/com/quadcore/Ratingup/controller/ProgressController.java) e [ProgressService](../backend/src/main/java/com/quadcore/Ratingup/service/ProgressService.java):

- **`GET /progresso/disponiveis`:** retorna `{ id, chapter, subtopic }` indicando a última fase desbloqueada para o usuário autenticado.
- **`POST /progresso/atualiza-fase`:** recebe `{ chapter, subtopic }` da lição que acabou de ser concluída e aplica validações rígidas:
  1. Se for o último subtópico do último capítulo -> lança `MAX_PROGRESS_REACHED`.
  2. Se `chapter < progress.chapters` ou `subtopic < progress.subtopics` -> lança `PHASE_ALREADY_COMPLETED` (evita repetir fase antiga para ganhar XP/conquistas).
  3. Se o par enviado for diferente da fase atual exata -> lança `INVALID_PROGRESS` (impede pular fases via requisição manual).
- **Regra de transição:** se houver próximo subtópico no capítulo (`dto.subtopic() < maxSubtopic`), incrementa `subtopics + 1`; se for o último subtópico do capítulo, avança para `chapters + 1` e reinicia `subtopics = 1`.
- Ao salvar, publica `LessonCompletedEvent(userId, chapter, subtopic, chapterCompleted)`, consumido pelo motor de conquistas para avaliar `FIRST_LESSON`, `COMPLETE_10_LESSONS` e `FIRST_CHAPTER_COMPLETED`.

---

## 6. Anatomia de uma Lição (`/subtopico`)

O componente [SubtopicoComponent](../frontend/src/app/components/subtopico/subtopico.component.ts) recebe `subtopicId`, tira um *snapshot* inicial do estado de conquistas (`notifier.init()`), e carrega em paralelo:
- `GET /subtopics/{id}/content` -> título, texto teórico HTML/markdown (`content`), `chapterId`, `displayOrder`.
- `GET /subtopics/{id}/type` -> tipo da prática (`BOARD` ou `MULTIPLE_CHOICE`).

### 6.1 Prática no Tabuleiro (`BOARD`)
Orquestrada por [SubtopicPracticeSessionController](../backend/src/main/java/com/quadcore/Ratingup/controller/SubtopicPracticeSessionController.java), [SubtopicPracticeSessionService](../backend/src/main/java/com/quadcore/Ratingup/service/SubtopicPracticeSessionService.java) e [ChessBoard](../frontend/src/app/components/chess-board/chess-board.ts):

1. **Início (`POST /practice-sessions/session/start`):** remove qualquer sessão anterior daquele `(userId, subtopicId)` e cria uma nova com `initial_fen` do subtópico.
2. **Movimento (`POST /practice-sessions/session/move`):** envia `sessionId`, `posInitial`, `posFinal` e `piece`. No servidor:
   - Carrega `session.currentFen` em `Board` (`chesslib`) e valida se o lance está em `board.legalMoves()`.
   - Compara a notação (`e2e4`) com o passo correspondente de `subtopic.solutionMoves`.
   - **Se errou:** restaura `currentFen = subtopic.initialFen`, zera `movesPlayed` e devolve `BoardStatus.WRONG_MOVE` (o frontend reseta o Chessground imediatamente para `initialFen`).
   - **Se acertou um lance com padrão de garfo:** `TacticalPatternDetector.isFork(board, move)` publica `TacticalMoveEvent`.
   - **Se completou toda a sequência:** marca `BoardStatus.COMPLETED` e publica `BoardPracticeCompletedEvent(userId, subtopicId)` (evitando disparo duplicado se a sessão já estava `COMPLETED`).
   - **Se acertou e a sequência continua:** `executeOpponentMoveIfExists()` aplica automaticamente o lance correspondente de `subtopic.opponentMoves` e retorna o novo `fen` (no frontend, `getComputerMove()` compara o FEN antigo e o novo para registrar o lance automático no histórico visual).

### 6.2 Prática de Quiz (`MULTIPLE_CHOICE`)
Orquestrada por [MultipleChoiceController](../backend/src/main/java/com/quadcore/Ratingup/controller/MultipleChoiceController.java), [MultipleChoiceService](../backend/src/main/java/com/quadcore/Ratingup/service/MultipleChoiceService.java) e [Quiz](../frontend/src/app/components/quiz/quiz.ts):

1. **`GET /multiple-choice/session/quiz/{subtopicId}`:** devolve o enunciado (`questionText`) e as alternativas (`id`, `optionText`), omitindo `isCorrect` do payload para evitar cola no DevTools.
2. **`POST /multiple-choice/session/quiz/answer`:** recebe `{ subtopicId, selectedOptionId }`, valida que a opção pertence ao subtópico, verifica `isCorrect` e, quando verdadeiro, publica `QuizAnsweredEvent(userId, subtopicId, true)`.
3. No frontend, o erro marca a opção em vermelho (`incorreta`) permitindo nova tentativa; o acerto exibe um pop-up SweetAlert2 e libera o botão de concluir o subtópico.

---

## 7. Pipeline de Imagens (MinIO + Cache Nginx)

1. **Carga inicial / Upload:** o script [upload.sh](../infra/scripts/upload.sh) (e a API `POST /images/upload/{bucketName}`) envia as ilustrações para os buckets `book` e `avatars` no MinIO e registra `(object_id, image_name, bucket_name)` na tabela `images` ([ImagesController](../backend/src/main/java/com/quadcore/Ratingup/controller/ImagesController.java)).
2. **Entrega:** o navegador requisita `/api/images/{bucketName}/{objectId}`.
3. **Cache no Nginx ([01 - ratingup.conf](../infra/nginx/http.d/01%20-%20ratingup.conf)):** respostas `200` são cacheadas na zona `img_cache` (`/var/cache/nginx/images`, até `1g`, validade `30d`), devolvendo headers `X-Cache-Status` (`MISS` / `HIT`) e `Cache-Control: public, immutable`.
4. **Fallback:** caso uma imagem falhe ao carregar na página do livro, `PageComponent.onImageError` troca para `/subtopicos/default.png`.

---

## 8. Tabelas e Migrations

| Tabela | Migrations Principais | Papel |
| :--- | :--- | :--- |
| `chapters` | `V1`, `V2`, `V23` | Capítulos do livro (`title`, `display_order`, `description`). |
| `subtopics` | `V1`, `V3`, `V8`, `V10`, `V11`, `V12`, `V13`, `V14`, `V15` | Subtópicos, texto teórico (`content`), tipo (`BOARD`/`MULTIPLE_CHOICE`) e dados de prática (`initial_fen`, `solution_moves`, `opponent_moves`, `practice_explanation`). |
| `progress` | `V1` | Ponteiro `(chapters, subtopics)` exclusivo por `user_id`. |
| `images` | `V4`, `V7` | Metadados das imagens armazenadas no MinIO (`object_id`, `image_name`, `bucket_name`). |
| `subtopic_practice_session` | `V9` | Estado da tentativa em andamento no tabuleiro (`current_fen`, `moves_played`, `status`). |
| `multiple_choice_question` / `multiple_choice_option` | `V14`, `V16` | Enunciados e alternativas dos quizzes teóricos. |

---

## 9. Endpoints REST

| Método | Rota Backend | Controller | Finalidade |
| :--- | :--- | :--- | :--- |
| `GET` | `/livro/paginas` | [BookController](../backend/src/main/java/com/quadcore/Ratingup/controller/BookController.java) | Retorna todas as folhas (pares frente/verso) com capítulos, subtópicos e URLs de imagens. |
| `POST` | `/livro/adicionar` | `BookController` | Adiciona subtópico ajustando `displayOrder` no capítulo. |
| `GET` | `/progresso/disponiveis` | [ProgressController](../backend/src/main/java/com/quadcore/Ratingup/controller/ProgressController.java) | Retorna capítulo e subtópico atual desbloqueado pelo aluno. |
| `POST` | `/progresso/atualiza-fase` | `ProgressController` | Conclui a fase atual, avança o progresso e emite `LessonCompletedEvent`. |
| `GET` | `/subtopics/{id}/type` | [SubtopicController](../backend/src/main/java/com/quadcore/Ratingup/controller/SubtopicController.java) | Retorna se o subtópico é `BOARD` ou `MULTIPLE_CHOICE`. |
| `GET` | `/subtopics/{id}/content` | `SubtopicController` | Retorna título, conteúdo teórico e dados do subtópico. |
| `POST` | `/practice-sessions/session/start` | [SubtopicPracticeSessionController](../backend/src/main/java/com/quadcore/Ratingup/controller/SubtopicPracticeSessionController.java) | Inicia (ou reinicia) uma sessão de prática no tabuleiro. |
| `POST` | `/practice-sessions/session/move` | `SubtopicPracticeSessionController` | Valida o lance do aluno, executa resposta automática e checa conclusão. |
| `GET` | `/multiple-choice/session/quiz/{subtopicId}` | [MultipleChoiceController](../backend/src/main/java/com/quadcore/Ratingup/controller/MultipleChoiceController.java) | Carrega pergunta e opções do quiz (sem expor a resposta certa). |
| `POST` | `/multiple-choice/session/quiz/answer` | `MultipleChoiceController` | Avalia a alternativa escolhida e emite `QuizAnsweredEvent` se correta. |
| `GET` | `/images/{bucketName}/{objectId}` | [ImagesController](../backend/src/main/java/com/quadcore/Ratingup/controller/ImagesController.java) | Serve a imagem do MinIO (cacheada 30 dias pelo Nginx em `/api/images/`). |
| `POST` | `/images/upload/{bucketName}` | `ImagesController` | Faz upload autenticado com validação de tipo/magic bytes para o MinIO. |
| `GET` | `/images/exists/{bucketName}/{imageName}` | `ImagesController` | Verifica se uma imagem já foi enviada ao bucket. |

---

## 10. Testes Cobertos

- **Backend (JUnit / Mockito):** testes unitários cobrindo `BookService`, `ProgressService`, `SubtopicPracticeSessionService`, `MultipleChoiceService`, `ImagesService` e seus controllers em `backend/src/test/java/`.
- **Frontend (Jest):** specs de `BookComponent`, `SheetComponent`, `PageComponent`, `SubtopicoComponent`, `ChessBoard`, `Quiz` e serviços em `frontend/src/app/`.
- **E2E API (Robot Framework):** suíte [book_and_progress_tests.robot](../tests/api/book_and_progress_tests.robot) validando listagem do livro, conteúdo de subtópicos, prática no tabuleiro, quiz e progressão sequencial no ambiente completo.
