# Regras de Qualidade de Código e Pipeline CI — RatingUp

Este documento explica como funciona a **pipeline de Integração Contínua (CI)** configurada no GitHub Actions ([ci.yml](../.github/workflows/ci.yml)), o papel de cada ferramenta de qualidade/teste utilizada no **RatingUp** e como reproduzir as validações localmente via Docker.

---

## 1. Tecnologias e Ferramentas da Pipeline

| Tecnologia / Ferramenta | Estágio | O que é e o que faz no RatingUp |
| :--- | :---: | :--- |
| **GitHub Actions** | Orquestração | Plataforma de automação nativa do GitHub que dispara o workflow a cada `push` ou `pull_request` para `main`/`develop`. Usa `concurrency` para cancelar execuções antigas da mesma branch/PR, `needs` para encadear estágios, `upload-artifact` para guardar relatórios e `GITHUB_STEP_SUMMARY` / comentários de PR para resumir cobertura. |
| **ESLint v9 + `angular-eslint`** | Estágio 1 | Analisador estático (*linter*) para TypeScript e templates HTML do Angular (`frontend/eslint.config.js`). Detecta erros de sintaxe, maus usos de ciclo de vida Angular e atributos inválidos em templates antes mesmo de rodar testes. |
| **Angular Production Build & Budgets** | Estágio 1 | Executa compilação **AOT** (*Ahead-of-Time*), *tree-shaking* e minificação (`ng build --configuration=production`). Também aplica os **budgets** de [angular.json](../frontend/angular.json) (ex.: limite máximo de `1.5 MB` para bundle inicial e `14 kB` por `.scss` de componente, falhando o build se um componente inflar). |
| **Checkstyle (`10.21.2`)** | Estágio 1 | Analisador estático de código-fonte Java ([checkstyle.xml](../backend/config/checkstyle/checkstyle.xml)) que verifica padronização e armadilhas comuns (como `==` entre Strings, `equals` sem `hashCode`, `catch` vazio sem justificativa e imports redundantes). |
| **SpotBugs (`4.8.6.6`)** | Estágio 1 | Analisador estático sobre o **bytecode `.class` compilado** ([spotbugs-exclude.xml](../backend/config/spotbugs/spotbugs-exclude.xml)) focado em encontrar bugs reais de execução (null pointers, vazamento de recursos, concorrência), filtrando apenas falsos positivos estruturais de JPA/Lombok/Spring. |
| **Jest** | Estágio 2 | Framework de testes unitários do frontend Angular (`frontend/package.json`). Roda todas as suítes `.spec.ts` com `--runInBand` (execução sequencial previsível em CI) e gera relatório de cobertura (`coverage-summary.json`, HTML e LCOV). |
| **JaCoCo** | Estágio 2 | Ferramenta de instrumentação e cobertura de código Java configurada no [pom.xml](../backend/pom.xml). Durante `mvn clean verify`, gera os relatórios em `backend/target/site/jacoco/` e bloqueia a build (`jacoco:check`) se a cobertura ficar abaixo de **60% de instruções**. |
| **Docker Compose + Healthcheck** | Estágio 3 | Orquestrador de containers ([docker-compose.yml](../docker-compose.yml)) que sobe a stack completa (`postgres`, `minio`, `backend`, `frontend`, `nginx`) de forma isolada. O job E2E aguarda até 30 tentativas (`5s` cada) pelo status `healthy` do container `ratingup_back`. |
| **Robot Framework** | Estágio 3 | Framework de testes de aceitação e integração **E2E** (*End-to-End*) em Python ([tests/api/](../tests/api/)). Faz requisições HTTP reais contra `http://localhost/api` (passando pelo Nginx, backend, banco e MinIO) e gera `robot-report` ao final. |

---

## 2. Fluxo e Estrutura no Pipeline (`.github/workflows/ci.yml`)

```mermaid
flowchart LR
    subgraph E1["Estagio 1: Qualidade e Build (paralelo)"]
        FL["frontend-lint (ESLint)"]
        FB["frontend-build (Angular AOT + Budgets)"]
        BS["backend-static-analysis (Checkstyle + SpotBugs)"]
        BB["backend-build (mvn package -DskipTests)"]
    end

    subgraph E2["Estagio 2: Testes Unitarios e Cobertura"]
        FT["frontend-tests (Jest)"]
        BT["backend-tests (JUnit + JaCoCo >= 60%)"]
    end

    subgraph E3["Estagio 3: Integracao E2E"]
        RT["robot-tests (Docker Compose + Robot Framework)"]
    end

    FL --> FT
    FB --> FT
    BS --> BT
    BB --> BT
    FT --> RT
    BT --> RT
```

O workflow **CI** é executado automaticamente em eventos de `push` e `pull_request` para as branches `main` e `develop`, com `concurrency` habilitado para cancelar execuções obsoletas na mesma branch/PR e organizado em **3 estágios encadeados** (`needs`):

1. **Estágio 1 — Qualidade e Build (paralelos):**
   - **`frontend-lint` (`Frontend — Lint (ESLint)`)**: executa `npm ci` e `npm run lint` na pasta `frontend/` com Node `22.12.0`.
   - **`frontend-build` (`Frontend — Build de produção`)**: executa `npm ci` e `npm run build -- --configuration=production` na pasta `frontend/` com Node `22.12.0`, validando a geração do bundle e descartando `dist/` ao final.
   - **`backend-static-analysis` (`Backend — Análise estática (Checkstyle & SpotBugs)`)**: executa `mvn -B -ntp` compilando e chamando explicitamente `maven-checkstyle-plugin:3.6.0:check` e `spotbugs-maven-plugin:4.8.6.6:check` na pasta `backend/` com Java `21` (Temurin), com retry automático em caso de rate limit (`429`) no Maven Central.
   - **`backend-build` (`Backend — Build independente`)**: executa `mvn -B -ntp clean package -DskipTests` na pasta `backend/` com Java `21` (Temurin), sem depender de Docker, validando compilação e geração do JAR (com retry automático em falhas `429`).
2. **Estágio 2 — Testes Unitários e Cobertura:**
   - **`frontend-tests` (`Frontend — Testes e cobertura (Jest)`)** *(depende de `frontend-lint` e `frontend-build`)*: executa os testes Jest com cobertura (`npm test -- --runInBand`), publica o artefato `frontend-coverage-report` (`frontend/coverage/`), adiciona a tabela de cobertura ao resumo do check (`GITHUB_STEP_SUMMARY`) e atualiza comentário no PR.
   - **`backend-tests` (`Backend — Testes e cobertura (JaCoCo)`)** *(depende de `backend-static-analysis` e `backend-build`)*: executa `mvn -B -ntp clean verify` (o `pom.xml` já vincula `jacoco:report` à fase `test` e `jacoco:check` à fase `verify` com mínimo de 60% de instruções, com retry automático em falhas `429`), publica o artefato `backend-coverage-report` (`backend/target/site/jacoco/`), adiciona a tabela de cobertura ao resumo do check (`GITHUB_STEP_SUMMARY`) e atualiza comentário no PR.
3. **Estágio 3 — Testes de Integração E2E:**
   - **`robot-tests` (`E2E — Testes de integração (Robot Framework)`)** *(depende de `frontend-tests` e `backend-tests`)*: sobe o ambiente completo via Docker Compose, aguarda o healthcheck do backend (falhando se não ficar `healthy`), executa os testes Robot Framework e publica o artefato `robot-report`.

Qualquer violação classificada como **crítica** (`error` no ESLint/Checkstyle ou bug de severidade alta no SpotBugs), falha de build, falha de teste ou cobertura abaixo do mínimo retorna código de saída diferente de zero e **interrompe o estágio e as etapas dependentes automaticamente**.

### Resiliência contra Rate Limit (`429`) no Maven Central
Os runners compartilhados do GitHub Actions ocasionalmente recebem HTTP `429 Too Many Requests` do Maven Central ao baixar metadados ou plugins. Para evitar falsos negativos na CI:
- Os jobs de backend usam `-B -ntp -Daether.connector.basic.threads=2` (reduz concorrência de downloads paralelos no resolver).
- O job `backend-static-analysis` informa coordenadas explícitas (`groupId:artifactId:version:goal`) para Checkstyle e SpotBugs, evitando consultas extras de `maven-metadata.xml` por prefixo curto.
- O job `backend-tests` roda apenas `mvn ... clean verify` (sem prefixo redundante `jacoco:report`).
- Cada job Maven tenta até **3 execuções** com *backoff* progressivo (`15s`, `30s`), removendo arquivos `*.lastUpdated` em `~/.m2/repository` e passando `-U` nas retentativas quando ocorre erro `429` ou falha transitória de transferência.

---

## 3. Frontend — ESLint (`frontend/eslint.config.js`)

Configurado com ESLint v9 (flat config), `typescript-eslint` e `angular-eslint`, analisando `src/**/*.ts` e `src/**/*.html` (incluindo templates inline).

### Regras críticas (severity: `error` — quebram o build)
- **Lógica e sintaxe TypeScript/JavaScript:** `no-debugger`, `no-dupe-keys`, `no-duplicate-case`, `no-unreachable`, `no-const-assign`, `no-misleading-character-class` (`allowEscape: true`), `@typescript-eslint/no-duplicate-enum-values`, `@typescript-eslint/no-extra-non-null-assertion`.
- **Ciclo de vida Angular:** `@angular-eslint/no-empty-lifecycle-method`, `@angular-eslint/use-lifecycle-interface`.
- **Templates HTML Angular:** `@angular-eslint/template/banana-in-box`, `@angular-eslint/template/no-negated-async`, `@angular-eslint/template/no-duplicate-attributes`.

### Avisos (severity: `warn` — alertam sem quebrar o build)
- `@typescript-eslint/no-explicit-any`, `@typescript-eslint/no-unused-vars` (ignorando prefixo `_`), `@angular-eslint/prefer-inject`, `@angular-eslint/no-output-native`, `no-empty` (blocos `catch` vazios permitidos), `@angular-eslint/template/eqeqeq` e `@angular-eslint/template/prefer-control-flow`.
- Em arquivos de teste (`**/*.spec.ts`), `no-explicit-any` e `no-empty-function` ficam desativados para facilitar mocks.

---

## 4. Backend — Checkstyle & SpotBugs

### Checkstyle (`backend/config/checkstyle/checkstyle.xml`)
Executado via `maven-checkstyle-plugin:3.6.0` (Checkstyle `10.21.2`) sobre `src/main/java`, com `failOnViolation=true` e `violationSeverity=error`:
- **Críticas (`error` — quebram o build):** `OuterTypeFilename`, `EmptyStatement`, `EqualsHashCode`, `SimplifyBooleanExpression`, `SimplifyBooleanReturn`, `StringLiteralEquality`, `FallThrough`, `RedundantImport`, `IllegalInstantiation`, `InnerAssignment`, `ModifiedControlVariable`, `OneStatementPerLine`, `UpperEll` e `EmptyCatchBlock` (exige comentário ou nome `expected`/`ignore`/`ignored`).
- **Informativas (`warning`):** `UnusedImports`, `NeedBraces`, `MissingSwitchDefault`.

### SpotBugs (`backend/config/spotbugs/spotbugs-exclude.xml`)
Executado via `spotbugs-maven-plugin:4.8.6.6` com `effort=Default`, `threshold=High` e `failOnError=true`.
- O filtro `spotbugs-exclude.xml` ignora apenas falsos positivos estruturais comuns de Spring Boot, Lombok e JPA (`EI_EXPOSE_REP`, `EI_EXPOSE_REP2`, `SE_BAD_FIELD`, `SE_NO_SERIALVERSIONID`).

---

## 5. Validação Local via Docker

### Atualizar `package-lock.json` e rodar ESLint
```bash
docker run --rm -v "$PWD/frontend:/app" -w /app node:22-alpine sh -c "npm install && npm run lint"
```

### Rodar build de produção (budgets) e testes Jest no frontend
```bash
docker run --rm -v "$PWD/frontend:/app" -w /app node:22-alpine sh -c "npm run build -- --configuration=production && npm test -- --runInBand"
```

### Rodar compilação, Checkstyle e SpotBugs no backend
```bash
docker run --rm -v "$PWD/backend:/app" -w /app maven:3.9-eclipse-temurin-21 mvn -B compile org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0:check com.github.spotbugs:spotbugs-maven-plugin:4.8.6.6:check
```

### Rodar testes unitários e validação de cobertura (JaCoCo) no backend
```bash
docker run --rm -v "$PWD/backend:/app" -w /app maven:3.9-eclipse-temurin-21 mvn -B clean verify
```
