# RecruitAI backend

The backend is one Java 21 / Spring Boot modular monolith with one PostgreSQL datasource and transaction manager. PostgreSQL with pgvector stores relational and vector data; original CV bytes stay in private filesystem storage.

## Run with Docker Compose

From the repository root:

```powershell
Copy-Item .env.example .env
docker compose up --build --wait
```

The backend listens on <http://localhost:8080>. Health endpoints are `/actuator/health`, `/actuator/health/liveness`, and `/actuator/health/readiness`; readiness includes database connectivity without exposing component details.

Compose enables `local-seed`, mounts the named CV volume, and waits for PostgreSQL before starting the application. See the root [README](../README.md) for seed accounts, configuration, AI provider setup, persistence, and cleanup.

## Run natively

Install JDK 21 and set `JAVA_HOME`. Start PostgreSQL with pgvector, export the values from [`.env.example`](../.env.example), then run from this directory:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS uses `./mvnw`. For a host AI provider, change `AI_BASE_URL` from `host.docker.internal` to `http://localhost:1234` or the provider URL.

Normal startup uses only `classpath:db/migration`. Add `--spring.profiles.active=local-seed` to load the repeatable, synthetic local seed migration and synthetic PDF. Never enable that profile in production.

Private CV storage defaults to `var/recruitai/cvs` natively and `/var/lib/recruitai/cvs` in Compose. Configure it with `CV_STORAGE_ROOT`; never expose that directory through a static file server.

## Test and build

```powershell
.\mvnw.cmd verify
.\mvnw.cmd -Pintegration verify
```

The integration profile uses disposable PostgreSQL + pgvector Testcontainers and intentionally requires Docker. The standard build uses synthetic fixtures and stub providers; it does not require a paid AI service.
