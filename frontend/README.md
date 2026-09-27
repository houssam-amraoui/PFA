# RecruitAI frontend

React 19 + TypeScript + Vite frontend for the RecruitAI REST API. The approved layouts and shared components remain the frozen visual baseline.

## Run with Docker Compose

From the repository root:

```powershell
Copy-Item .env.example .env
docker compose up --build --wait
```

Open <http://localhost:5173>. The nginx container serves the production build, falls back to `index.html` for deep routes, and proxies same-origin `/api/` requests to the backend. No frontend API URL override is required in this mode.

The root [README](../README.md) lists synthetic local accounts and the shared demo password.

## Run natively

Requires Node.js 22.12 or newer. With the backend running on port 8080:

```powershell
npm ci
$env:VITE_API_BASE_URL = 'http://localhost:8080/api/v1'
npm run dev -- --host 127.0.0.1
```

Alternatively, save that value in an ignored `frontend/.env.local`. Access tokens remain in memory and refresh tokens remain HttpOnly cookies; do not add tokens or private recruiter data to browser storage.

## Test and build

```powershell
npm test
npm run build
npm run preview -- --host 127.0.0.1
```

The production build output is `dist/`. Browser traffic must go only to the Spring Boot API, never directly to PostgreSQL, CV storage, or an AI provider.
