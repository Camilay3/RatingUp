# AGENTS.md

Instruções para agentes de IA trabalhando no repositório **RatingUp**.

## Sobre o Projeto

O **RatingUp** é uma plataforma web gratuita e gamificada para o ensino de xadrez em português, estruturada como um livro digital interativo com conteúdos teóricos, exercícios práticos, progressão por fases e conquistas.

### Estrutura e Stack
- **`backend/`**: Java 21 + Spring Boot 4 (Maven, PostgreSQL, Flyway, MinIO, JWT, WebSocket/STOMP, Swagger).
- **`frontend/`**: Angular 21 + TypeScript (Angular Material, Chessground, RxJS, Jest).
- **`config/nginx/`**: Proxy reverso Nginx.
- **`scripts/`**: Scripts auxiliares (ex.: upload inicial de imagens para o MinIO e backups).
- **`backups/`**: Backups de PostgreSQL e MinIO usados na inicialização via Docker.
- **`tests/`**: Testes de integração de API com Robot Framework.
- **`docker-compose.yml`**: Orquestração do ambiente completo (`docker compose up --build`).

---

## Regras de Commits (Obrigatório)

- **Agrupar por contexto lógico**: separar as alterações em commits que façam sentido entre si (ex.: migração/entidade, regra de negócio, frontend, testes), evitando juntar mudanças sem relação no mesmo commit.
- **Idioma**: sempre em **português (PT-BR)**.
- **Formato**: **uma única linha**, sem corpo nem rodapé, seguindo o padrão `acao: descrição`.
  - Ações comuns: `feat`, `fix`, `refactor`, `test`, `docs`, `style`, `chore`, `perf`, `ci`.
  - Exemplos:
    - `feat: adiciona endpoint de listagem de conquistas`
    - `fix: corrige validação de movimento inválido no tabuleiro`
    - `refactor: simplifica tratamento de erro no serviço de usuário`
    - `test: adiciona testes unitários para o controller de autenticação`
- **Não executar `git push` nem commitar direto na `main`** sem confirmação explícita do usuário.

---

## Regras Gerais de Desenvolvimento

1. **Escopo focado**: implementar apenas o que foi solicitado na tarefa/issue, evitando refatorações ou mudanças cosméticas em arquivos não relacionados.
2. **Consistência com o código existente**: seguir a arquitetura, nomenclatura e padrões já utilizados no backend e no frontend (incluindo formatação Prettier no frontend).
3. **Migrations (Flyway)**: nunca alterar migrations já existentes/aplicadas; para mudanças no schema do banco, criar sempre um novo arquivo de migration.
4. **Segurança e arquivos sensíveis**: nunca commitar `.env`, senhas, tokens, arquivos temporários ou diretórios gerados (`target/`, `assets/`, resultados de testes).
5. **Comunicação**: responder sempre em **português (PT-BR)**, de forma objetiva e clara.

### Identidade Visual do Frontend
- Em qualquer criação ou alteração de telas/componentes no frontend, seguir rigorosamente a paleta de cores e tipografia definidas em `frontend/src/styles.scss` (`:root`):
  - **Cores principais**: `--primary` (`#5A3E2B`), `--secondary` (`#F1E8D6`), `--accent` (`#C9A84E`), `--espresso` (`#2b1a12`), `--cafe` (`#3a2418`), `--caramelo` (`#b98b5e`), `--dourado` (`#d4a96a`), `--creme` (`#f0e8d8`), `--textColor` (`#3D2A1D`), `--white` (`#FFF`), `--success` (`#2F5D4E`), `--alert` (`#cc3434`), `--info` (`#3F6FA5`).
  - **Tipografia**: `--title-font-family` (`Cinzel Decorative`) para títulos (`h1`, `h2`) e `--font-family` (`Lato`) para textos e controles.
- Evitar cores hardcoded fora da paleta, preservar o estilo clássico de livro/xadrez da plataforma, reutilizar os ícones FontAwesome/Material já carregados e manter o `.scss` de cada componente abaixo do budget de 4kB definido em `frontend/angular.json`.

---

## Ambiente e Validação

- O ambiente local roda **exclusivamente via Docker** (não assumir que Java, Maven, Node/npm ou Python estejam instalados diretamente no host).
- Para subir e validar o ambiente completo: `docker compose up --build`.
- Sempre que alterar código, lembrar de manter ou atualizar os testes correspondentes (backend, frontend ou Robot Framework) para que passem na CI do GitHub Actions.
