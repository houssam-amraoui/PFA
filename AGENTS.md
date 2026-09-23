# AGENTS.md

## Before coding

- Read [PRD.md](docs/PRD.md) and the sections relevant to the task in [ARCHITECTURE.md](docs/ARCHITECTURE.md), [API_CONTRACT.md](docs/API_CONTRACT.md), and [DATABASE.md](docs/DATABASE.md).
- For frontend work, also read [DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) and [SCREEN_INVENTORY.md](docs/SCREEN_INVENTORY.md), then inspect the approved prototype in `frontend/` and its existing tests.
- Treat the current user request and PRD as the product source of truth. The architecture, API contract, and database design define the implementation boundaries. Do not silently invent conflicting endpoints, schemas, permissions, or workflows; resolve conflicts within the authorized task and keep affected documents consistent.
- Inspect relevant existing code and tests before editing. Design documents describe target behavior, not proof that a feature already exists.

## Scope

- Implement only one requested task at a time. Complete its relevant validation and handoff before starting another backlog task; do not automatically advance through `docs/TASKS.md`.
- Implement only the requested task; do not build anticipated or future features.
- Do not refactor, rename, reformat, or otherwise change unrelated code.
- Preserve existing behavior unless the task explicitly requires changing it.
- Prefer the smallest complete change that satisfies the request and PRD.
- Do not add libraries, infrastructure, abstractions, or broad folder reorganizations unless needed for the current task. Do not mark implementation tasks complete for documentation or mock behavior alone.

## Frontend conventions and frozen UI

- Use React + TypeScript, Vite, React Router, functional components, and hooks. Type component props, form values, domain data, and API responses explicitly; avoid `any` and unchecked casts that conceal contract mismatches.
- Preserve the approved prototype as the frozen visual and UX baseline: layouts, spacing, typography, colors, icons, responsive behavior, navigation hierarchy, and interaction patterns. Do not redesign screens while integrating APIs or implementing backend tasks. Change UI only where the requested task authorizes it.
- Reuse the shared shell and components in `frontend/src/App.tsx` and `frontend/src/ui.tsx`, and the existing tokens/styles in `frontend/src/styles.css`. Extend reusable components for a task when necessary instead of duplicating controls or introducing a second styling system.
- Keep shared recruiter/company-admin screens shared. Keep role navigation, keyboard access, focus handling, semantic labels, dialogs, and mobile/tablet/desktop behavior intact.
- Use React Hook Form + Zod following existing form patterns. Keep form/dialog state local, and use URL parameters for shareable filters. Avoid storing derived data in redundant state.
- Group new API functions/types/hooks by the feature being integrated without rewriting unrelated prototype modules. Mock/static behavior remains appropriate for visual-only tasks; real integration must be explicitly in scope.

## Frontend API integration

- Follow API_CONTRACT exactly for `/api/v1` paths, methods, DTO fields, enum values, nullability, errors, pagination, filters, sorting, and versions. Map API DTOs to existing view models where needed to preserve the frozen UI.
- Use a shared typed HTTP client and TanStack Query for server state when integration is introduced. Keep network calls out of reusable presentational components; do not use the prototype's in-memory store as persistent business state.
- Preserve loading, empty, success, validation, forbidden, missing-record, and retry states. Show analysis progress separately from embedding/matching readiness; show stale scores with their provenance/time rather than fabricating zero scores.
- Submit expected versions and handle 409 conflicts by refetching/reconciling. Invalidate affected query data after mutations. Do not blindly retry non-idempotent POST operations after uncertain failures.
- Poll analysis only while pending/processing with bounded backoff; stop on terminal state or navigation. Do not trigger AI processing through list reads.
- Keep access tokens in memory; refresh tokens remain Secure HttpOnly cookies. Follow the contract's CSRF/origin rules and serialize refresh requests. Clear authenticated query data on logout/account changes; never persist tokens or private recruiter data in localStorage/sessionStorage.
- Route guards and returned capabilities support UX only; the backend must enforce authorization. Remove demo authentication/role switching from connected flows as part of the authorized integration task, without redesigning the workspace.
- The browser talks only to the Spring Boot API, never directly to PostgreSQL, file storage, or AI providers. Do not expose secrets, vectors, private notes, or raw AI output in frontend bundles or candidate DTOs.

## Backend structure and module dependencies

- Build exactly one Spring Boot application and Maven project as a modular monolith under `com.recruitai`, with one deployment, datasource, and transaction manager. All models, repositories, services, controllers, security, AI integration, and background work stay inside it.
- Follow ARCHITECTURE sections 2–4 for module ownership and the allowed direct dependency graph: `common`, `user`, `auth`, `candidate`, `company`, `job`, `cv`, `ai`, `matching`, `application`, `interview`, `notification`, `access`, `dashboard`, and `admin`.
- Every module may depend on `common`; `common` must not import feature modules. Never introduce circular imports, Spring bean cycles, or dependencies absent from the documented graph without a task-authorized architecture change.
- Cross-module calls use exported `api` service contracts, IDs, immutable DTOs, commands, or in-process events. Never import another feature's repositories or managed entities, call its controller, or use internal HTTP calls. Keep JPA associations/cascades within owned aggregates; use IDs and database FKs across modules.
- Events belong to the publishing module's `api`; subscribers depend on publishers. In particular, `matching` may read `application` through its API, but `application` must not depend on `matching`. Use `access` for contextual CV/candidate access and deletion; do not make `cv` depend on application repositories.
- Do not introduce microservices, separate module deployments, service discovery, gateways, external brokers, Redis, or separate vector storage. Use bounded in-process execution and persisted recovery state for asynchronous work.

## Backend responsibilities and transactions

- Controllers handle HTTP routing, request DTO validation, status codes, and response DTOs; they call their own module's services. Never return JPA entities or place business workflows in controllers.
- Services own use cases, authorization, lifecycle transitions, cross-field validation, orchestration, and transaction boundaries. Repositories own scoped persistence/query operations; keep business policies out of repositories and SQL string concatenation out of queries.
- Use service-level `@Transactional` for each atomic use case and read-only transactions for scoped reads. Keep related state/history/required in-app notifications in the same transaction. Disable Open Session in View and assemble DTOs within service read boundaries.
- Never hold database transactions/locks across AI/network calls, document extraction, filesystem operations, or entire bulk recalculations. Filesystem changes need compensation/reconciliation; they do not participate in PostgreSQL transactions.
- Use optimistic versions for mutable aggregates. Follow the lock order when multiple records are required: company → job → candidate profile → CV → application → interview. Authentication flows lock session family before token. Recheck eligibility/revisions while holding the relevant locks.
- Required notifications use synchronous BEFORE_COMMIT handlers in the parent transaction. Background work starts after commit from persisted pending state. A synchronous AFTER_COMMIT database write requires a separate bean with REQUIRES_NEW; an asynchronous worker starts its own transaction.
- Bound retries and worker concurrency; use claim/lease checks and reconciliation so missed events, restarts, and late provider results cannot corrupt current data. Never overwrite candidate-reviewed profile data automatically on later analysis.

## Validation and security

- Apply validation at all boundaries: frontend feedback, Jakarta Bean Validation on DTOs, service-level ownership/state/cross-field rules, and database constraints. Reject unknown request fields and unsupported enums/filters; use parameterized persistence APIs.
- Follow the contract's `application/problem+json` errors, stable codes, safe field errors, 403 role prohibitions, and 404 inaccessible private records. Apply authorization and filters before pagination and counts; use allowlisted sorting and deterministic ID tie-breakers.
- Use Spring Security with the four documented roles and current account/session checks. Enforce ownership, active company membership, company verification, and resource state in services, not only controllers or frontend guards.
- Hash passwords with BCrypt; hash opaque refresh/recovery/invitation tokens at rest. Rotate refresh tokens atomically and revoke sessions on logout/password changes/account disabling as documented. Never allow public registration to grant platform-admin privileges.
- Separate candidate and recruiter DTOs. Candidate responses must never contain private recruiter notes. A stored match grants neither contact details nor CV download: recruiters may access only the exact CV of an application to their company. Platform administrators use explicit audited access, not implicit hiring privileges.
- Validate PDF/DOCX content, size, signature, and extraction limits; generate safe filenames and keep CV storage private behind its Java interface. Retained application references block CV deletion in every application status.
- Treat CV text and AI output as untrusted. Validate structured output; never let AI set ownership, roles, statuses, or numeric match scores. Keep secrets, tokens, CV text, and raw provider output out of logs/errors. Use safe audit records for sensitive actions.
- Externalize secrets, allowed origins, storage limits, and provider configuration. Production uses HTTPS; cookie-authenticated endpoints require the contract's CSRF protection. Preserve last-admin protections and immediate access revocation.

## PostgreSQL and pgvector

- Use one PostgreSQL database with pgvector for all relational and vector data. Follow DATABASE.md for tables, types, FKs, unique/partial indexes, checks, retention, and query indexes. No second database or per-module database/schema isolation.
- Use one ordered Flyway migration history; Hibernate validates rather than mutates the schema. Do not edit already-applied migrations. Keep UUID IDs, UTC timestamps, string enums/checks, numeric scores, and aggregate versions consistent with the contract.
- Preserve database guarantees for same-owner CV/analysis references, one primary CV, one running analysis, and duplicate active/accepted applications. Restrict cross-feature deletion; disable/archive records instead of cascading through hiring history.
- Only canonical candidate profiles and jobs require embeddings. Store them in the same PostgreSQL database using dimension-unspecified `vector` columns and dimension/norm checks. Keep `AI_EMBEDDING_DIMENSIONS` configurable and validate provider output; never pad/truncate vectors.
- Compare only compatible provider/model/revision/dimension identities with current input revisions. Model/dimension/template changes invalidate and regenerate embeddings; preserve old scores only as explicitly stale results. Do not relabel old vectors with new identities.
- Use exact cosine comparisons across all eligible pairs in bounded background batches. No semantic top-K preselection or HNSW/IVFFlat index in the MVP. Persist deterministic component scores, weights, evidence, and provenance; AI wording cannot change numeric scores.
- Serve rankings from stored results and recheck current eligibility/privacy before paging. Missing embeddings mean pending/unavailable, not a fabricated complete score. Add indexes based on documented access paths and measured query plans, not speculation.

## Validation and handoff

- Add/update focused tests for changed behavior and run relevant checks. Do not weaken tests to hide a regression or claim unimplemented behavior is verified.
- For frontend changes, run relevant Vitest/Testing Library tests and `npm run build` from `frontend/`; check affected layouts, responsive states, and keyboard interactions against the frozen prototype when applicable.
- For backend changes, run relevant unit/service/API/security tests and the backend build. Check module dependencies with ArchUnit when boundaries change. Use synthetic fixtures and stub AI providers in normal tests.
- Test persistence/migrations/vector behavior against actual PostgreSQL + pgvector, preferably Testcontainers; do not substitute H2. Exercise affected constraints, authorization, transaction rollback, and concurrency cases.
- Documentation-only work requires document/link/consistency checks, not application builds unless code behavior was also changed. Do not present structural document checks as runtime database or API tests.
- At completion, report every changed file, what changed, tests/checks run and outcomes, failures, and relevant checks not run with reasons. State remaining limitations candidly.
