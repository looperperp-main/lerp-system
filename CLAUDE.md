# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

ERP-VSD is a multi-tenant ERP system built as a Spring Boot microservices monorepo (Maven multi-module) with an Angular 21 frontend. Java 25, Spring Boot 4.x, Spring Cloud 2025.x.

## Modules

| Module | Port | Description |
|---|---|---|
| `registry` | 8761 | Eureka service discovery |
| `gateway` | 8090 | Spring Cloud Gateway MVC — JWT validation + routing |
| `auth-service` | 8085 | Auth, users, tenants, roles, permissions, Kafka audit |
| `cadastro-service` | 8086 | Master data CRUD (clients, products, suppliers, etc.) |
| `partner-service` | 8087 | Partner onboarding, approval, referral codes, trial engagement |
| `billing-service` | 8088 | Subscriptions, Asaas webhooks, commission payouts |
| `operacoes-service` | 8089 (planejado) | O2C + P2P + estoque num serviço só (schemas `vendas`/`compras`/`estoque`): orçamento→pedido→expedição→faturamento (`spec/modulos/o2c-vendas/o2c-vendas.md`) e requisição→cotação→pedido→recebimento→faturamento de NF de entrada (`spec/p2p-compras.md`) — ainda não criado |
| `fiscal-service` | 8093 | Motor fiscal IBS/CBS/IS de **saída** (`POST /fiscal/calcular`), determinístico e sem persistência; split payment atrás de feature flag (`fiscal.split-payment`, default off). Emissão NF-e/NFC-e, crédito de entrada e apuração ainda não existem |
| `migracao-service` | 8094 | Export (LGPD, self-service) e import (3 trilhas: template, self-service, concierge) de dados do tenant para onboarding e offboarding. Sem JPA: acessa o banco só por `JdbcClient`; arquivos em disco (`SYAX_EXPORT_DIR`/`SYAX_IMPORT_DIR`); os e-mails saem pelo `auth-service` via Kafka (`migracao.email.notification`). Specs: `spec/onboarding-pagamento/exportacao-dados-syax.md` e `migracao-dados-syax.md` |
| `liquibase-service` | — | Standalone app that runs all Liquibase migrations on startup |
| `common` | — | Shared library: `GlobalExceptionHandler`, `BusinessException`, `AuditEventDTO`, `Constants` |
| `Angular/erp-front-end-web` | 4200 | Angular 21 SPA |

## Commands

### Backend (Maven)

```bash
# Build entire project (skip tests)
./mvnw clean install -DskipTests

# Run all tests with JaCoCo coverage check (minimum 40% instruction coverage)
./mvnw verify

# Run tests for a single module
./mvnw test -pl auth-service

# Run a single test class
./mvnw test -pl auth-service -Dtest=AuthControllerTest

# Run a specific service
./mvnw spring-boot:run -pl auth-service

# Run a service with capped heap + lazy bean init (recommended locally when running multiple services at once)
JAVA_TOOL_OPTIONS="-Xmx256m -Xss512k" SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run -pl auth-service

# Build Docker image for a service
./mvnw spring-boot:build-image -pl auth-service -DskipTests

# Apply Liquibase migrations
./mvnw spring-boot:run -pl liquibase-service
```

### Infrastructure

```bash
# Start all infrastructure (PostgreSQL, Kafka, Zookeeper, monitoring stack)
docker compose up -d

# Start only essential infrastructure
# NOTE: inclua redis — billing-service usa Redis (DistributedLock dos jobs). Sem Redis, o
# health agregado do billing fica DOWN (503) e o painel de saúde do admin mostra billing DOWN.
docker compose up -d postgres zookeeper kafka redis

# Web UIs: Kafka UI :8080, Adminer :8081, Prometheus :9090, Grafana :3000 (métricas + logs)
```

### Frontend

```bash
cd Angular/erp-front-end-web
npm start         # ng serve (port 4200)
npm test          # ng test (Vitest)
npm run build
```

## Architecture & Key Patterns

### Multi-tenancy

Every authenticated request carries tenant context. The gateway's `SecurityFilter` validates the JWT and injects `X-Tenant-Id` and `X-Is-Owner` as downstream request headers. In `cadastro-service`, `TenantInterceptor` reads the tenant ID from the Spring `SecurityContext` via `SecurityUtils.getCurrentTenantId()` and stores it in a `ThreadLocal` (`TenantContext`). Repositories then filter all queries by that tenant ID.

### Authentication Flow

1. Client calls `POST /auth/login` or `POST /auth/tenant/login` on the gateway (passes through unauthenticated).
2. `auth-service` validates credentials, checks brute-force lock, and issues a signed HS256 JWT (issuer: `L-ERP-auth-service`, 1 hour TTL) plus a refresh token stored in PostgreSQL.
3. JWT claims: `sub` (userId), `roles`, `authorities` (granular permissions), `isOwner`, `tenantId`, `tenantName`, `tenantCnpj`, `loginType`.
4. All subsequent requests hit the gateway's `SecurityFilter`, which verifies the JWT and injects headers before forwarding to downstream services.
5. Downstream services (`auth-service`, `cadastro-service`) have their own `SecurityConfig` but rely on the gateway's header injection — they do **not** re-validate JWT signatures; they read `X-Tenant-Id` from headers via `SecurityUtils`.

### JWT Secret

Configurado via variável de ambiente `JWT_SECRET` em ambos `auth-service` e `gateway`. O `TokenService` do auth-service valida no startup que o secret tem no mínimo 32 caracteres.

### Package Structure Convention

Both `auth-service` and `cadastro-service` follow the same layout:

```
api/
  controllers/   REST controllers (@RestController)
  dto/           Request/Response DTOs
  mappers/       MapStruct mappers (Entity ↔ DTO)
dominio| domain/ JPA entities
repositorios/    Spring Data JPA repositories
services/        Business logic
infra/
  config/        Spring configuration beans (Security, Kafka, etc.)
util/            Static utility classes
```

`auth-service` uses `dominio`/`repositorios` (Portuguese spelling); `cadastro-service` uses `domain`/`repository`. `migracao-service` also uses `domain`/`repository`, but without JPA: `domain/` are plain records and `repository/` classes talk to the database through `JdbcClient` (there is no `@Entity` and no `spring.jpa` block).

### Database Migrations

All schema changes go through `liquibase-service`. Changelog files are in `liquibase-service/src/main/resources/db/changelog/`, organized by schema (`auth/`, `audit/`, `cadastro/`, `billing/`). The master file is `db.changelog-master.yaml`. **Never use `ddl-auto=create` or `ddl-auto=create-drop` in production** — schema is owned by Liquibase.

Both `auth-service` and `cadastro-service` run with `spring.jpa.hibernate.ddl-auto=validate` — Hibernate checks the schema against the entities but never alters it; Liquibase owns all DDL.

### Audit Trail

`auth-service` publishes `AuditEventDTO` (from `common`) to Kafka on security events (login, logout, user creation, etc.). `auth-service` also consumes audit events via `AuditConsumer` and persists them to the `audit` schema.

### Observability Stack

- Prometheus scrapes `/actuator/prometheus` from each service.
- Grafana (`:3000`, admin/admin123) for dashboards.
- Logback → Loki (`:3100`, push HTTP direto via loki4j) → Grafana (`:3000`, Explore) for logs. Substituiu o ELK. Todos os 6 serviços têm `logback-spring.xml` com o appender `Loki4jAppender` e o `correlationId` no pattern; labels só de baixa cardinalidade (`app`/`host`/`level`) — `tenantId`, `correlationId` e ids de pagamento nunca viram label, filtram-se com `|=` no LogQL.
- Métricas de pagamento no `billing-service`: `webhook_processado_total{evento,resultado}`, `webhook_pendente` e `job_segundos_desde_ok{job}` em `/actuator/prometheus`.
- Sentry BOM is managed in the parent POM (not yet wired per service).

### Required Environment Variables

`auth-service`:
- `DB_USER`, `DB_PASS` — PostgreSQL credentials
- `DB_HOST`, `DB_PORT` — defaults to `localhost:5432`
- `JWT_SECRET` — HMAC-256 signing secret
- `KAFKA_BROKERS` — e.g. `localhost:9092`
- `EMAIL_USER`, `EMAIL_PASSWORD` — Gmail SMTP

`cadastro-service`:
- `DB_USER`, `DB_PASS`, `DB_HOST`, `DB_PORT`
- `KAFKA_BROKERS`

`billing-service`:
- `DB_USER`, `DB_PASS`, `DB_HOST`, `DB_PORT`
- `KAFKA_BROKERS`
- `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` — **obrigatório** (DistributedLock dos jobs); Redis fora do ar ⇒ health do billing DOWN
- `ASAAS_API_KEY`, `ASAAS_BASE_URL`, `ASAAS_WEBHOOK_TOKEN`

`migracao-service`:
- `DB_USER`, `DB_PASS`, `DB_HOST`, `DB_PORT`
- `KAFKA_BROKERS`
- `SYAX_EXPORT_DIR`, `SYAX_IMPORT_DIR`, `SYAX_PUBLIC_BASE_URL` — **obrigatórios no profile `prod`** (sem default; a URL pública precisa ser `https://`). O usuário do banco precisa de `SELECT` em `auth.tenant` (link de posse do export de cancelamento).

### Test Strategy

Tests in `auth-service` use `@WebMvcTest` + `MockMvc` with Mockito for mocking service/repository layers. H2 is on the test classpath for repository-level tests. JaCoCo enforces ≥40% instruction coverage at `verify` phase, excluding DTOs, mappers, domain entities, and `@Configuration` classes. The test `WebSecurityConfig` replaces the production `SecurityConfig` with an in-memory user.

**ITs (`*IT.java`, Failsafe + Testcontainers 2.x):** rodam na fase `verify` (`./mvnw verify -pl <modulo> -am`) e exigem Docker local ativo. Para pular: `-DskipITs` (no PowerShell: `"-DskipITs"`); só unitários: `./mvnw test`. Se aparecer `Could not find a valid Docker environment` com 400/BadRequest, é o piso de API do Docker Engine 29 — workaround `DOCKER_API_VERSION=1.44`.

### CI/CD

CI/CD runs on **Jenkins + SonarQube** (TeamCity and Qodana were removed). The pipeline is defined in `Jenkinsfile` (declarative). Jenkins and SonarQube run via `compose.yaml`; the Jenkins controller image is built from `jenkins.Dockerfile`. Docker builds use a DinD daemon (`DOCKER_HOST=tcp://dind:2375`), and Testcontainers integration tests rely on `TESTCONTAINERS_HOST_OVERRIDE=dind`.

Pipeline stages: **Checkout → Build & Test (`mvnw clean verify` on all eight services with `-am`) → SonarQube Analysis → Quality Gate (aborts on failure, `main` only) → Docker Build & Push** (images `vitorff1234/<service>:<BUILD_NUMBER>` + `:latest` to Docker Hub). Tested + analyzed: all eight modules — `auth-service`, `cadastro-service`, `partner-service`, `billing-service`, `fiscal-service`, `migracao-service`, `gateway`, `registry` — now inherit from the root `erp-vsd` pom (not `spring-boot-starter-parent` directly) and run through `verify`/Sonar in the same reactor build, each with its own `jacoco-maven-plugin` `check` execution (`coverage.minimum` — 0.20 starting floor for `gateway`/`registry`). SonarQube Community Edition doesn't support Branch/PR Analysis, so the SonarQube Analysis and Quality Gate stages only run `when { branch 'main' }` — feature branches/PRs get Build & Test only. The Docker stage builds images straight from the jars `verify` already produced (no separate packaging step). Each of the eight modules has its own `Dockerfile` (`registry` is also a `<module>` in the root POM so `-pl registry` resolves). `liquibase-service` is still not imaged (runs migrations).

A local pre-push hook lives in `.githooks/pre-push` — enable once with `git config core.hooksPath .githooks`. It runs `./mvnw verify` only on the Java services touched by the push (changes under `common/` trigger a full verify; frontend/infra-only changes skip Java verify).

### Angular Frontend

Angular 21, standalone components (no NgModules). Pages in `src/app/pages/` (`login`, `cadastros`, `home`). Shared components in `src/app/components/` (`primary-button`, `primary-input`, `table`, `web-layout`, `default-login-layout`). Prettier is configured in `package.json` (100 char width, single quotes).

**Never use `[innerHTML]` with data that originates from user input or API responses.** Use Angular's template binding (`{{ }}`) instead, which escapes by default. If rich text rendering is truly required, sanitize explicitly with `DomSanitizer.sanitize(SecurityContext.HTML, value)` before binding.

## Workflow Directives

**Padrão de qualidade: o sistema precisa ficar o mais profissional possível.** Vale nas três frentes, não só numa:
- **UI/UX (os 3 front-ends):** nada de tela com cara de protótipo — estados de loading, erro e vazio tratados, responsividade, consistência com o design system `jb-*`/PrimeNG já em uso, mensagens em PT-BR claras pro usuário final (nunca stacktrace/erro técnico na tela).
- **Código/arquitetura:** seguir os padrões já fixados neste arquivo (camadas, `common/Constants`, tratamento de erro via `GlobalExceptionHandler`, etc.) em vez de atalho pontual; sem gambiarra "resolve e esquece".
- **Robustez funcional:** cobrir os edge cases da regra de negócio (não só o caminho feliz), sem deixar fluxo pela metade quando a spec já define o comportamento completo.

Ao decidir entre a solução rápida e a solução correta, puxar pra correta — a menos que o usuário peça explicitamente algo descartável/protótipo.

**Specs com Fable (SUSPENSO por ora — 2026-07-22):** o Fable **não está no plano atual**, então trabalho em specs (`spec/*.md`) segue no modelo disponível (Opus 4.8) sem trocar de modelo. Não sugerir `/model Fable`. Reavaliar/reativar esta diretiva se o Fable voltar ao plano.

**Delegar a modelos mais baratos (regra):** se a tarefa puder ser dividida e delegada, delegar via subagente (parâmetro `model`). Sessão em Fable → delegar pra Opus, Sonnet e Haiku; em Opus → Sonnet e Haiku; em Sonnet → Haiku o que der. Se uma tarefa estiver dando muita volta, mandar o Opus revisar. Passar brief fechado, com os valores já decididos; conferir e repassar o resultado ao usuário. Subagente também não roda build.

**Data no header dos docs:** todo doc em `spec/*.md` que tenha um header de "Última atualização" deve trazer a **data completa** (dia + mês + ano, ex. `20 de julho de 2026`), nunca só mês/ano. Ao editar qualquer doc desse tipo, atualizar esse header pra data corrente da edição.

**Constantes:** todo valor constante (strings de ação/auditoria, tipos de evento, mensagens reutilizáveis, códigos) deve ser declarado em `common/src/main/java/com/l/erp/common/util/Constants.java` e referenciado de lá — não usar literais "soltos" no código dos serviços.

**Nunca rodar build:** o Claude **não executa nenhum comando de build** — nem backend (`mvnw compile/verify/test/package/spring-boot:run`, Docker) nem frontend (`npm run build`, `ng build/serve`, `npm test`). O usuário roda tudo isso. Confiar na leitura do código pra verificar; marcar sempre o que não foi rodado como "não testado".

**Padrão de erros/logs (backend):** tratamento de erro passa pelo `common/GlobalExceptionHandler`. Regras: (1) status correto — erro de cliente (4xx) nunca vira 500 (`NoResourceFound`→404, validação→400, `AccessDenied`→403); (2) log por classe — 4xx → `WARN`, uma linha, **sem** stacktrace; 5xx → `ERROR` **com** stacktrace (único lugar que loga stack); (3) mensagens em **PT-BR**; (4) 5xx nunca vaza detalhe interno pro cliente; (5) corpo `StandardError` = `{timestamp, status, error, message, path, correlationId}`, com `correlationId` vindo do MDC (`CorrelationIdFilter` lê o header `X-Correlation-ID`). Pra correlationId sair em toda linha de log, falta `[%X{correlationId}]` no pattern do logback de cada serviço.

**Integrações externas longas são assíncronas:** qualquer chamada a serviço externo cujo tempo de resposta o ERP não controla (webservice de SEFAZ para NF-e/CT-e/NFS-e, gateway de pagamento, etc.) segue padrão assíncrono — endpoint responde `202` com um id, o desfecho chega por evento Kafka e por endpoint de consulta (`GET .../{id}`), nunca conexão síncrona presa esperando o externo. Depois de timeout, o único caminho correto é **consultar pelo identificador de negócio antes de qualquer retentativa** — retry cego duplica número/registro. Motivação: revisão de arquitetura da emissão fiscal (`spec/modulos/emissao-fiscal/emissao-fiscal.md`, 14/09/2026) apontou que tratar SEFAZ com o mesmo padrão síncrono do `fiscal-service` (que responde em milissegundos e é determinístico) seria o erro clássico dessa classe de integração — vale como regra geral do projeto, não só para emissão fiscal.

**Sempre revisar os testes ao mexer no back-end:** toda alteração em código backend (serviço, handler, config, entidade) exige passar o olho nos testes que cobrem aquele código **na mesma mudança** — verificar se algum teste passou a contradizer o novo comportamento e atualizá-lo (ou o código, conforme a intenção correta pela spec). Motivação: um fix de segurança/comportamento que não atualiza o teste correspondente deixa o teste validando a versão antiga e quebra o pipeline (ex.: auditoria 7.6 mudou `PaymentReceivedHandler` p/ usar `sub.getValue()`, mas o teste ficou esperando o valor do payload → build vermelho).

**Botões desabilitados vs. escondidos:** quando uma ação não pode ser realizada por regra de negócio (ex.: status não permite editar/excluir), o botão correspondente deve ser **escondido** (`*ngIf`/`hidden`), nunca desabilitado (`disabled`). Vale para toda tela nova e refactor de tela existente a partir de agora.

**Não gerar mensagem de commit:** o Claude não deve propor/gerar mensagens de commit ao final das mudanças, a menos que o usuário peça explicitamente.

**Testes nunca usam curl:** testes automatizados (backend ou frontend) nunca devem depender de `curl` (ou chamada HTTP externa equivalente) — usar os frameworks de teste do projeto (`MockMvc`/`@WebMvcTest` no backend, harness do Angular/Vitest no frontend). Só é aceitável abrir mão dessa regra havendo um impedimento técnico extremamente grande, e isso deve ficar explícito no código/PR.
