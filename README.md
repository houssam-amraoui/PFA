# RecruitAI

RecruitAI runs as one React frontend, one Spring Boot modular monolith, one MySQL 8.4 database, and a private local CV directory. The browser communicates only with the backend REST API.

## Local development with XAMPP

Start MySQL from the XAMPP Control Panel and create an empty `recruitai` database. Create a local MySQL user matching `.env.example`, or change `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` to credentials available in your XAMPP installation. The default JDBC URL uses port 3306.

Flyway creates and validates the application schema when the Spring Boot backend starts. Open the frontend at <http://localhost:5173>; backend readiness is available at <http://localhost:8080/actuator/health/readiness>.

## Local seed data

The explicit `local-seed` Spring profile loads only synthetic data and is never active unless selected. All seeded accounts use the public local password `RecruitAI-demo-2026!`:

| Role | Email |
|---|---|
| Candidate | `candidate@recruitai.local` |
| Recruiter | `recruiter@recruitai.local` |
| Company administrator | `company-admin@recruitai.local` |
| Platform administrator | `platform-admin@recruitai.local` |

The seed includes one verified company, a discoverable candidate, a synthetic PDF CV, and strong, partial, and low stored match scenarios. Fixed synthetic UUIDs and `.local` email addresses make the data recognizable and prevent it from being mistaken for real user data.

Set `SPRING_PROFILES_ACTIVE=` to disable seeds. Do not enable `local-seed` in production.

## Configuration

[.env.example](.env.example) contains the supported local configuration keys and public placeholder values. Set them in your shell or IDE run configuration. Root `.env`, `backend/.env`, and `frontend/.env.local` are ignored by Git.

Important production overrides include:

- database and migration-role credentials;
- a randomly generated `AUTH_SIGNING_SECRET` of at least 32 characters;
- HTTPS origins and secure-cookie settings;
- CV storage root and upload limits;
- executor limits and matching weights;
- AI provider URL, chat model, and key.

Matching weights must total exactly `1.0`; scores are derived from five structured components.

## AI provider

LM Studio is expected to run locally at `http://localhost:1234`. Configure an OpenAI-compatible chat model.

For OpenAI, set `AI_PROVIDER=OPENAI`, `AI_BASE_URL=https://api.openai.com`, a real `AI_API_KEY`, and a compatible chat model. Provider availability is separate from core readiness: MySQL-backed non-AI operations remain available when the AI provider is offline.

## Native development

### Backend

Requirements: JDK 21, XAMPP with MySQL running, and the checked-in Maven wrapper. Docker is only needed for the optional Testcontainers integration suite.

From `backend/`, export the database, security, storage, and AI values shown in `.env.example`. When AI runs directly on the host, use `AI_BASE_URL=http://localhost:1234`. Then run:

```powershell
.\mvnw.cmd spring-boot:run
```

Use `--spring.profiles.active=local-seed` only when synthetic demonstration data is wanted. Flyway applies the MySQL production baseline from `db/migration-mysql`; the profile additionally applies the repeatable local seed migration from `db/local`. The local profile disables Hibernate schema validation because XAMPP's MariaDB JDBC metadata reports JSON columns as `LONGTEXT`; Flyway remains responsible for the schema. Normal MySQL 8.4 startup continues to validate the schema with Hibernate.

### Frontend

Requirements: Node.js 22.12 or newer.

```powershell
cd frontend
npm ci
$env:VITE_API_BASE_URL = 'http://localhost:8080/api/v1'
npm run dev -- --host 127.0.0.1
```

## Tests and builds

```powershell
cd backend
.\mvnw.cmd verify
.\mvnw.cmd -Pintegration verify

cd ..\frontend
npm test
npm run build
```

The integration profile requires Docker and uses actual MySQL 8.4; H2 is not used. See [backend/README.md](backend/README.md) and [frontend/README.md](frontend/README.md) for component-specific commands.
