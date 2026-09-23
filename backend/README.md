# Backend foundation

One Spring Boot 3.5.16 application, Java 21, Maven Wrapper 3.9.11, PostgreSQL, and pgvector. See the [architecture](../docs/ARCHITECTURE.md), [API contract](../docs/API_CONTRACT.md), and [database design](../docs/DATABASE.md).

## Implemented scope

- Application entry point and documented module packages; no business controllers, entities, repositories, or tables.
- PostgreSQL datasource, Hibernate schema validation (OSIV off), UTC persistence, and one Flyway history. V1 enables the vector extension only.
- Stateless security chain, method security, BCrypt encoder, explicit CORS origins, CSRF protection, and safe 401/403 responses. Default generated users, HTTP Basic, form login, and built-in logout are disabled.
- Jakarta validation, strict JSON unknown-field rejection, global problem-detail errors, safe field errors, and server-generated correlation IDs.
- Actuator health/readiness/liveness, without database details exposed publicly.
- Unit/web/architecture test foundation plus opt-in PostgreSQL/pgvector integration tests.

JWT issuance/verification, sessions, registration, business authorization, AI calls, embedding tables, file handling, and all product workflows are deliberately deferred. All routes except GET health probes require authentication, but no production authentication mechanism exists yet. Test-only mock users/controllers are not shipped. Public job/auth routes will be opened individually when their features are implemented.

## Run locally

Install JDK 21 and set `JAVA_HOME`. Maven is downloaded by the checked-in wrapper. Start an existing PostgreSQL server with the vector extension available, or, with Docker running, create a local development database:

```powershell
$env:DB_PASSWORD = '123456'
docker run --name recruitai-postgres --env "POSTGRES_DB=recruitai" --env "POSTGRES_USER=recruitai" --env "POSTGRES_PASSWORD=$env:DB_PASSWORD" --publish 127.0.0.1:5432:5432 --volume recruitai-postgres:/var/lib/postgresql/data -d pgvector/pgvector:0.8.2-pg17
./mvnw.cmd spring-boot:run
```

Run commands from `backend/`. On Linux/macOS use `sh ./mvnw` instead. The example database container is local development infrastructure, not a production role/credential setup. It is not started automatically by Spring Boot.

`DB_PASSWORD` is required; no password is committed or defaulted. See [.env.example](.env) for settings; it is a reference, not an automatically loaded file. Export environment variables or configure your IDE. Defaults: PostgreSQL at localhost:5432/recruitai, user recruitai, HTTP port 8080, frontend origins localhost/127.0.0.1:5173. Production must override origins and use HTTPS.

Flyway's connecting role must be allowed to install pgvector for first migration. For separate migration credentials, set `SPRING_FLYWAY_USER` and `SPRING_FLYWAY_PASSWORD`; the runtime role then only needs its runtime schema privileges. Do not grant extension-install privileges to the runtime role in production.

`AI_EMBEDDING_DIMENSIONS` is a positive configurable setting (default 1536), not a fixed SQL column dimension. No provider is selected or called in this foundation. Actual provider/model compatibility validation and vector columns will arrive with the matching feature, following DATABASE.md.

Health: `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`. Readiness includes database connectivity. Startup requires PostgreSQL and a successful migration. No in-memory fallback is configured.

## Test and build

```powershell
./mvnw.cmd verify
./mvnw.cmd -Pintegration verify
```

The first command runs web/security/validation/configuration and ArchUnit tests, and packages the executable JAR in `target/`. It does not need a running database. The second also runs `PostgresFoundationIT` using a disposable Testcontainers PostgreSQL + pgvector container: empty migration, extension availability, dimension/nonzero constraints, exact cosine, application startup, and health security. It intentionally fails if Docker is unavailable rather than silently skipping database validation. No H2, external AI service, or real personal data is used.

Architecture tests enforce the documented direct dependency graph and cross-feature access through `api` packages. Empty feature packages contain only package documentation; the rules become more substantive as feature classes are added. Keep future HTTP fixture controllers in test sources.

CSRF is enabled for unsafe requests and uses a Secure cookie; its API token/bootstrap flow is deferred to authentication. The cookie is an anti-CSRF token, not an authentication token. No test-only security bypass is enabled in production.
