# Regras de Qualidade de Código e CI

Este documento descreve os checks de padronização e análise estática configurados no pipeline do GitHub Actions ([ci.yml](../.github/workflows/ci.yml)).

---

## 1. Estrutura no Pipeline (`.github/workflows/ci.yml`)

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

---

## 2. Frontend — ESLint (`frontend/eslint.config.js`)

Configurado com ESLint v9 (flat config), `typescript-eslint` e `angular-eslint`, analisando `src/**/*.ts` e `src/**/*.html` (incluindo templates inline).

### Regras críticas (severity: `error` — quebram o build)
- **Lógica e sintaxe TypeScript/JavaScript:** `no-debugger`, `no-dupe-keys`, `no-duplicate-case`, `no-unreachable`, `no-const-assign`, `no-misleading-character-class` (`allowEscape: true`), `@typescript-eslint/no-duplicate-enum-values`, `@typescript-eslint/no-extra-non-null-assertion`.
- **Ciclo de vida Angular:** `@angular-eslint/no-empty-lifecycle-method`, `@angular-eslint/use-lifecycle-interface`.
- **Templates HTML Angular:** `@angular-eslint/template/banana-in-box`, `@angular-eslint/template/no-negated-async`, `@angular-eslint/template/no-duplicate-attributes`.

### Avisos (severity: `warn` — alertam sem quebrar o build)
- `@typescript-eslint/no-explicit-any`, `@typescript-eslint/no-unused-vars` (ignorando prefixo `_`), `@angular-eslint/prefer-inject`, `@angular-eslint/no-output-native`, `no-empty` (blocos `catch` vazios permitidos), `@angular-eslint/template/eqeqeq` e `@angular-eslint/template/prefer-control-flow`.
- Em arquivos de teste (`**/*.spec.ts`), `no-explicit-any` e `no-empty-function` ficam desativados para facilitar mocks.

---

## 3. Backend — Checkstyle & SpotBugs

### Checkstyle (`backend/config/checkstyle/checkstyle.xml`)
Executado via `maven-checkstyle-plugin:3.6.0` (Checkstyle `10.21.2`) sobre `src/main/java`, com `failOnViolation=true` e `violationSeverity=error`:
- **Críticas (`error` — quebram o build):** `OuterTypeFilename`, `EmptyStatement`, `EqualsHashCode`, `SimplifyBooleanExpression`, `SimplifyBooleanReturn`, `StringLiteralEquality`, `FallThrough`, `RedundantImport`, `IllegalInstantiation`, `InnerAssignment`, `ModifiedControlVariable`, `OneStatementPerLine`, `UpperEll` e `EmptyCatchBlock` (exige comentário ou nome `expected`/`ignore`/`ignored`).
- **Informativas (`warning`):** `UnusedImports`, `NeedBraces`, `MissingSwitchDefault`.

### SpotBugs (`backend/config/spotbugs/spotbugs-exclude.xml`)
Executado via `spotbugs-maven-plugin:4.8.6.6` com `effort=Default`, `threshold=High` e `failOnError=true`.
- O filtro `spotbugs-exclude.xml` ignora apenas falsos positivos estruturais comuns de Spring Boot, Lombok e JPA (`EI_EXPOSE_REP`, `EI_EXPOSE_REP2`, `SE_BAD_FIELD`, `SE_NO_SERIALVERSIONID`).

---

## 4. Validação Local via Docker

### Atualizar `package-lock.json` e rodar ESLint
```bash
docker run --rm -v "$PWD/frontend:/app" -w /app node:22-alpine sh -c "npm install && npm run lint"
```

### Rodar compilação, Checkstyle e SpotBugs no backend
```bash
docker run --rm -v "$PWD/backend:/app" -w /app maven:3.9-eclipse-temurin-21 mvn -B compile checkstyle:check spotbugs:check
```
