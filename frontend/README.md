# RecruitAI frontend

React 19 + TypeScript + Vite frontend for the RecruitAI REST API. The approved layouts and shared components remain the frozen visual baseline.

## Source structure

```text
src/
├── app/          # Application composition, providers, routing, and preview state
├── components/   # Reusable presentational components
├── features/     # Business features and their API contracts/screens
├── shared/       # Cross-feature messages, prototype data, and shared domain types
├── styles/       # Global design-system styles
└── main.tsx      # Browser entry point
```

Feature modules own their API client and screens. Cross-feature imports should use another feature's exported types or API module rather than reaching into implementation details. New reusable visual primitives belong in `components/`; application-wide composition belongs in `app/`.

## Run locally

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

The production build output is `dist/`. Browser traffic must go only to the Spring Boot API, never directly to MySQL, CV storage, or an AI provider.
