# RecruitAI

RecruitAI runs as one React frontend, one Spring Boot modular monolith, one PostgreSQL database with pgvector, and a private local CV directory. The browser communicates only with the backend REST API.

## Docker Compose quick start

Requirements: Docker Engine with Docker Compose v2.

```powershell
Copy-Item .env.example .env
# Replace POSTGRES_PASSWORD and AUTH_SIGNING_SECRET in .env.
docker compose up --build --wait
```

Open the frontend at <http://localhost:5173>. Backend readiness is available at <http://localhost:8080/actuator/health/readiness>. The database is exposed on port 5432 for local inspection. Change `FRONTEND_PORT`, `BACKEND_PORT`, or `POSTGRES_PORT` in `.env` if a port is occupied.

Compose waits for PostgreSQL readiness before starting the backend and waits for backend database readiness before starting the frontend. The frontend nginx container provides SPA fallback routing and proxies `/api/` to the backend.

Stop containers without deleting data:

```powershell
docker compose down
```

Delete containers and both persistent local volumes:

```powershell
docker compose down --volumes
```

The second command permanently removes the local PostgreSQL and CV data volumes.

## Local seed data

Compose enables the explicit `local-seed` Spring profile by default. It loads only synthetic data and is never active during normal backend startup unless selected. All seeded accounts use the public local password `RecruitAI-demo-2026!`:

| Role | Email |
|---|---|
| Candidate | `candidate@recruitai.local` |
| Recruiter | `recruiter@recruitai.local` |
| Company administrator | `company-admin@recruitai.local` |
| Platform administrator | `platform-admin@recruitai.local` |

The seed includes one verified company, a discoverable candidate, a synthetic PDF CV, and strong, partial, and low stored match scenarios. Fixed synthetic UUIDs and `.local` email addresses make the data recognizable and prevent it from being mistaken for real user data.

Set `SPRING_PROFILES_ACTIVE=` to disable seeds. Do not enable `local-seed` in production.

## Configuration

[.env.example](.env.example) contains every supported local delivery key and public placeholder values. Docker Compose reads root `.env` for interpolation and passes it to the backend. Root `.env`, `backend/.env`, and `frontend/.env.local` are ignored by Git.

Important production overrides include:

- database and migration-role credentials;
- a randomly generated `AUTH_SIGNING_SECRET` of at least 32 characters;
- HTTPS origins and secure-cookie settings;
- CV storage root and upload limits;
- executor limits and matching weights;
- AI provider URL, models, key, dimensions, and model revision.

Matching weights must total exactly `1.0`. Changing an embedding model, revision, or dimension invalidates incompatible embeddings and requires regeneration.

## AI provider

LM Studio is expected to run outside Compose. The default container URL is `http://host.docker.internal:1234`. Configure an OpenAI-compatible chat model and embedding model whose output dimension equals `AI_EMBEDDING_DIMENSIONS`.

For OpenAI, set `AI_PROVIDER=OPENAI`, `AI_BASE_URL=https://api.openai.com`, a real `AI_API_KEY`, compatible model names, and the correct embedding dimensions. Provider availability is separate from core readiness: PostgreSQL-backed non-AI operations remain available when the AI provider is offline.

## Native development

### Backend

Requirements: JDK 21, Docker for PostgreSQL/Testcontainers, and the checked-in Maven wrapper.

Start PostgreSQL only:

```powershell
docker compose up -d --wait database
```

From `backend/`, export the database, security, storage, and AI values shown in `.env.example`. When AI runs directly on the host, use `AI_BASE_URL=http://localhost:1234`. Then run:

```powershell
.\mvnw.cmd spring-boot:run
```

Use `--spring.profiles.active=local-seed` only when synthetic demonstration data is wanted. Flyway applies the ordered production migrations from `db/migration`; the profile additionally applies the repeatable local seed migration from `db/local`. Hibernate validates and never creates the schema.

### Frontend

Requirements: Node.js 22.12 or newer.

```powershell
cd frontend
npm ci
$env:VITE_API_BASE_URL = 'http://localhost:8080/api/v1'
npm run dev -- --host 127.0.0.1
```

The Compose frontend does not need `VITE_API_BASE_URL` because nginx proxies same-origin `/api/` requests.

## Delivery integration verification

With the local-seed Compose stack running, the delivery smoke verifier checks SPA deep-route fallback, the nginx API proxy, direct-backend CORS, CSRF rejection, access and refresh tokens, the HttpOnly refresh cookie, CV upload/download, and non-AI API access after an AI-provider failure:

```powershell
.\scripts\verify-delivery.ps1
```

To exercise the unavailable-provider path deterministically, set `AI_BASE_URL` to an unreachable local endpoint before starting Compose. The verifier creates a temporary CV and requests its deletion during cleanup. Its URL parameters allow the same checks against non-default Compose ports. Native frontend routing uses the documented `VITE_API_BASE_URL`; the production container intentionally uses same-origin `/api/v1` through nginx.

## Tests and builds

```powershell
cd backend
.\mvnw.cmd verify
.\mvnw.cmd -Pintegration verify

cd ..\frontend
npm test
npm run build
```

The integration profile requires Docker and uses actual PostgreSQL with pgvector; H2 is not used. See [backend/README.md](backend/README.md) and [frontend/README.md](frontend/README.md) for component-specific commands.
