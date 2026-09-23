# RecruitAI Architecture

## 1. Scope and decisions

This document designs the implementation described by [PRD.md](PRD.md), [SCREEN_INVENTORY.md](SCREEN_INVENTORY.md), and [TASKS.md](TASKS.md). The PRD remains the product source of truth. Policies explicitly called **MVP decisions** below resolve details the PRD leaves open.

The existing `frontend/` is a React + TypeScript visual prototype with static data. This document is a target architecture, not a claim that authentication, persistence, or backend workflows already exist. Implement selected backlog tasks incrementally; do not replace the prototype or mark tasks complete merely because this design exists.

Mandatory deployment boundaries:

- One React + TypeScript frontend, built with Vite.
- One Spring Boot project, application process, and deployable JAR: a modular monolith.
- One PostgreSQL database, with pgvector enabled, one datasource, and one transaction manager.
- Local private storage for original CV files, behind a Java storage interface.
- Spring AI integration inside the backend, configured for OpenAI or an OpenAI-compatible LM Studio endpoint.

All controllers, models, repositories, services, security, matching, notifications, and background tasks live in the same Spring Boot project. Feature packages are code boundaries, not separate deployments or Maven subprojects. No microservices, internal HTTP calls, API gateway, service discovery, Kafka, RabbitMQ, Redis, or separate vector database are needed.

```text
Browser: React + TypeScript
             |
         HTTPS REST /api/v1
             |
Single Spring Boot application
  security -> feature controllers -> application services -> repositories
  bounded background executor + scheduled recovery
             |                  |                   |
    PostgreSQL + pgvector   Private CV directory   Configured AI provider
```

## 2. Backend modules and ownership

Use feature packages under `com.recruitai`. A module owns its tables and business rules; other modules use its narrow service contracts rather than its repositories.

| Package | Responsibilities and owned data | Backlog coverage |
|---|---|---|
| `common` | Configuration, error mapping, validation helpers, authenticated-principal types, pagination, UTC clock, append-only audit records; no feature orchestration | CORE |
| `user` | User identity, normalized email, password hash, role, enabled state, security version | AUTH, ADMIN |
| `auth` | Registration orchestration, Spring Security filters, JWT issuance, refresh rotation, recovery, optional verification | AUTH |
| `candidate` | Candidate profile, professional entries, preferences, visibility; shared skill/language vocabulary | CAND |
| `company` | Company profile, verification, single-company membership, recruiter invitations | COMP |
| `job` | Job requirements, publication lifecycle, public discovery and company listings; favorites | JOB, FAV |
| `cv` | File metadata/storage, primary selection, text extraction, analysis records, review/correction and analysis execution | CV, AI |
| `ai` | Configurable Spring AI adapter, typed extraction/embedding requests, timeouts and provider-error translation; no business tables | AI |
| `matching` | Candidate/job embeddings, deterministic scoring, stored rankings and explanations, recalculation | AI, MATCH |
| `application` | Submission, exact selected CV reference, status transitions/history, private recruiter notes | APP |
| `interview` | Scheduling, candidate responses, permitted updates | INTV |
| `notification` | Required in-app notification creation and recipient-owned reads | NOTIF |
| `access` | Small composition facade for contextual candidate/CV reads and retained-CV deletion; no tables | CV, MATCH, APP |
| `dashboard` | Candidate/company summary DTOs assembled through scoped read services; no tables | DASH |
| `admin` | Platform-only management endpoints; calls owner modules for mutations and counts; no duplicate domain tables | ADMIN |

`access` prevents a dependency cycle: CV storage must not depend on applications that already depend on CVs. It owns the HTTP download/deletion entry points and checks application or matching context before calling CV storage. `dashboard` similarly keeps cross-feature summary queries out of low-level modules. Neither is an additional backend service.

## 3. Project and package structure

```text
frontend/                              # Existing React + TypeScript application
backend/
  pom.xml                              # One Maven project
  src/main/java/com/recruitai/
    RecruitAiApplication.java          # The only Spring Boot entry point
    common/{config,exception,security,validation,web,audit}/
    user/
    auth/
    candidate/
    company/
    job/
    cv/
    ai/
    matching/
    application/
    interview/
    notification/
    access/
    dashboard/
    admin/
  src/main/resources/
    application.yml
    db/migration/                      # One ordered Flyway migration history
  src/test/java/com/recruitai/          # Mirrors feature packages
docs/
  ARCHITECTURE.md
```

Create subpackages only when used. Typical feature layout:

```text
application/
  api/              # Cross-module service contracts, immutable records, events
  controller/       # HTTP routing and DTO validation
  dto/              # HTTP requests/responses, separate candidate/recruiter views
  service/          # Use cases, transactions, authorization, transition rules
  entity/           # JPA entities and local value types
  repository/       # Spring Data repositories and feature-owned query SQL
  mapper/           # Explicit DTO mapping when mapping warrants a class
```

Use Spring Web, Security, Validation, Data JPA, PostgreSQL, Flyway, Spring AI, PDFBox, POI, and OpenAPI support. Select compatible released versions together when scaffolding; this document does not pin an untested dependency matrix. Use JPA for relational persistence and parameterized native SQL/JDBC inside `matching` for vector operations when clearer than ORM mappings. Both use the same datasource and Spring transaction manager.

## 4. Dependency rules

Each dependency below permits imports from the target's `api` contracts, including event types. Every module may depend on `common`; `common` must not import features.

| Module | Allowed direct feature dependencies |
|---|---|
| `user`, `ai` | None |
| `candidate` | `user` |
| `company` | `user` |
| `auth` | `user`, `candidate`, `company` |
| `job` | `company`, `candidate` |
| `cv` | `candidate`, `ai` |
| `matching` | `candidate`, `job`, `cv`, `ai`, `company`, `application` |
| `application` | `candidate`, `job`, `cv`, `company` |
| `interview` | `application`, `company` |
| `notification` | `application`, `interview`, `company`, `user` |
| `access` | `cv`, `candidate`, `application`, `matching`, `company` |
| `dashboard` | `candidate`, `company`, `job`, `cv`, `matching`, `application`, `interview`, `notification` |
| `admin` | `user`, `company`, `job`, `application` |

- Controllers call their own module's services. Cross-feature use cases call exported contracts, not another controller.
- Export IDs, immutable snapshots, commands, and events; never export managed JPA entities, repositories, lazy collections, or storage paths.
- Cross-module foreign keys are encouraged for integrity. Map them as IDs in Java to avoid entity graph coupling. JPA associations and cascading stay within owned aggregates.
- Business authorization belongs in use-case services as well as HTTP role checks. An internal mutation contract is not an authorization bypass.
- Events belong to the publishing module's `api`. Subscribers import the publisher, never the reverse. For example, `matching` listens to profile/job/CV events; those publishers do not call `matching`.
- Avoid Spring bean cycles, generic event buses, generic CRUD base services, and interfaces for every class. Interfaces are useful at module/storage/provider boundaries.
- Enforce the dependency table and repository encapsulation with focused ArchUnit tests.

The skill/language vocabulary remains in `candidate` for this MVP; job requirements reference that vocabulary through its contract. A separate taxonomy system is unnecessary.

`matching` uses an application read contract for the inventory's application-status filter; `application` does not depend on matching. Use bounded batch contracts when enriching/filtering rankings and apply filters before pagination and total counts. Likewise, `candidate` exposes current account eligibility through its `user` dependency rather than making matching trust a stale enabled flag.

## 5. Domain model and database entities

### Persistence conventions

Use UUID primary keys, `snake_case` table/column names, string enum values with constraints, UTC `timestamptz` timestamps, explicit foreign keys, and non-null constraints. Use `numeric` for experience and stored scores. Add `created_at`/`updated_at` where relevant and `@Version` on mutable aggregate roots. Disable Open Session in View; build response DTOs within service read boundaries. Flyway owns schema changes; Hibernate validates rather than updates schema.

The following tables retain the PRD's fields; additions support security, concurrency, or recovery rather than new product features.

| Owner | Domain models / main tables | Main contents and relationships |
|---|---|---|
| `user` | `User` / `users` | Name, normalized email, password hash, one required role, enabled, verification time, security version |
| `auth` | `AuthSession`, `RefreshToken`, `AccountToken` / `auth_sessions`, `refresh_tokens`, `account_tokens` | Session user FK and revocation/expiry; refresh-token session FK, hash, expiry/consumed time; separate single-use account tokens with purpose; never plaintext tokens |
| `candidate` | `CandidateProfile` / `candidate_profiles` | Unique user FK; contact/location, headline/summary, experience years, visibility, source analysis ID, profile revision |
| `candidate` | `Skill`, `Language` / `skills`, `languages` | Unique normalized name and display name |
| `candidate` | `CandidateSkill`, `CandidateLanguage` | Profile + vocabulary FKs; proficiency/experience/source or language level |
| `candidate` | `Experience`, `Education`, `Certification` | Profile FK; dates and professional details from PRD section 12.2 |
| `candidate` | Preference collection tables | Profile FK; preferred locations, job titles, work modes, contract types |
| `company` | `Company` / `companies` | Name, description, industry, website, location, logo path, verification state and decision metadata |
| `company` | `CompanyMembership` / `company_memberships` | User FK, company FK, membership role, active flag |
| `company` | `CompanyInvitation` / `company_invitations` | Company FK, normalized invited email, token hash, inviter, expiry, accepted/revoked time |
| `job` | `Job` / `jobs` | Company and creator FKs, description, location/work mode, contract, experience/education requirements, state, deadline, publication time, content revision |
| `job` | `JobSkill`, `JobLanguage` | Job + vocabulary FKs; required/optional flag, positive skill weight, minimum language level |
| `job` | `FavoriteJob` / `favorite_jobs` | Candidate + job FKs, creation time |
| `cv` | `CvDocument` / `cv_documents` | Candidate FK, original/generated filename, MIME, size, relative storage key, primary flag, upload time, optional deletion-pending time |
| `cv` | `CvAnalysis` / `cv_analyses` | CV FK, attempt number, state, extracted text, validated structured JSON, optional restricted raw AI response, safe error code/message, provider/model, timestamps and processing lease |
| `matching` | `CandidateEmbedding` / `candidate_embeddings` | Unique candidate FK, source analysis FK, profile revision, model identity, dimensions, vector, generation state/time |
| `matching` | `JobEmbedding` / `job_embeddings` | Unique job FK, content revision, model identity, dimensions, vector, generation state/time |
| `matching` | `MatchResult` / `match_results` | Candidate + job FKs, six component scores, total, effective weights, matched input revisions, scoring version, explanation, calculation time |
| `matching` | `MatchSkillDetail` / `match_skill_details` | Match + skill FKs, `MATCHED`, `MISSING_REQUIRED`, or `MISSING_OPTIONAL` |
| `application` | `JobApplication` / `job_applications` | Candidate, job and exact CV FKs; status, cover letter, submission/update time |
| `application` | `ApplicationStatusHistory` | Application FK, previous/new status, actor FK, candidate-safe note, timestamp; append-only |
| `application` | `RecruiterNote` / `recruiter_notes` | Application and author FKs, private content, creation/update time |
| `interview` | `Interview` / `interviews` | Application and scheduler FKs, UTC instant, IANA time zone, mode, location/link, instructions, response, version |
| `notification` | `Notification` / `notifications` | Recipient FK, event key, type, safe title/message, target type/ID, read state, creation time |
| `common.audit` | `AuditRecord` / `audit_records` | Actor, action, target type/ID, timestamp, correlation ID; limited non-sensitive metadata |

Use normalized relational tables for searchable professional data. JSONB is appropriate for validated analysis snapshots and score evidence, not a substitute for the main domain model. Polymorphic audit/notification targets are validated by services rather than pretending to have a foreign key to multiple tables.

### Relationships and integrity

```text
User 1 -- 0..1 CandidateProfile
User 1 -- 0..1 CompanyMembership -- 1 Company
Company 1 -- * Job
CandidateProfile 1 -- * {Experience, Education, Certification, CvDocument}
CandidateProfile * -- * Skill / Language (through candidate join tables)
Job              * -- * Skill / Language (through job join tables)
CvDocument 1 -- * CvAnalysis
CandidateProfile 1 -- 0..1 CandidateEmbedding
Job              1 -- 0..1 JobEmbedding
CandidateProfile * -- * Job (FavoriteJob, MatchResult, JobApplication)
JobApplication * -- 1 CvDocument
JobApplication 1 -- * {ApplicationStatusHistory, RecruiterNote, Interview}
User 1 -- * {AuthSession, AccountToken, Notification}
AuthSession 1 -- * RefreshToken
```

- Unique normalized email, skill name, and language name; unique `(profile_id, skill_id)` and `(profile_id, language_id)`; equivalent unique job requirement pairs.
- **MVP decision:** `company_memberships.user_id` is unique, including inactive membership. A recruiter has one company association; transfers are outside scope. Unaffiliated company users may exist only during setup.
- Membership role is `RECRUITER` or `COMPANY_ADMIN` and must agree with the user's role. Enforce this through one transactional membership service; never accept arbitrary client roles.
- Partial unique index on `cv_documents(candidate_profile_id) WHERE primary_cv = true`; lock the profile when switching primary CV. Zero primary CVs is valid.
- Unique favorite and match pairs `(candidate_profile_id, job_id)`.
- Partial unique index on the application pair for statuses `SUBMITTED`, `UNDER_REVIEW`, `SHORTLISTED`, `INTERVIEW`, `ACCEPTED`. **MVP decision:** only `REJECTED` and `WITHDRAWN` allow a fresh submission while the job remains eligible. Accepted applications block reapplication.
- Unique `(cv_document_id, attempt_number)` and a partial unique index allowing at most one `PENDING`/`PROCESSING` analysis per CV.
- Score constraints enforce 0–100; file size and experience cannot be negative. Notification uniqueness on `(recipient_user_id, event_key)` prevents duplicate handling.
- Retained applications use a restrictive FK to their CV. Original CV bytes are immutable: a replacement is a new document. Selecting another primary CV never changes an existing application's CV.
- Index foreign keys and query paths: jobs by company/state/deadline; applications by candidate/date and job/status/date; matches by candidate/score and job/score; notifications by recipient/read/date; interviews by application/time; pending analysis state/lease expiry.
- Disable accounts and archive jobs rather than cascading deletion into applications/history. CV deletion is permitted only without retained application references; raw analysis content and related embeddings are removed or invalidated with an eligible CV deletion.

## 6. Authentication

Use Spring Security with short-lived JWT access tokens and server-persisted rotating refresh tokens.

- Hash passwords with BCrypt using a deployment-tuned work factor. Never store or return plaintext passwords.
- **MVP defaults:** access token lifetime 10 minutes, refresh lifetime 7 days, both configurable. Validate signature, issuer, audience and expiration. Keep signing keys outside source control.
- Access tokens contain user ID, role, session/family ID, and security version; no CV or other unnecessary personal data. React holds the access token in memory and sends `Authorization: Bearer ...`.
- Store an opaque refresh token in a `Secure`, `HttpOnly`, `SameSite=Lax` cookie scoped to `/api/v1/auth`. Persist only its hash. Rotate atomically; reuse of a consumed token revokes its family. Serialize client refresh requests to avoid accidental concurrent rotation.
- An `AuthSession` row is the refresh family. Rotation and logout lock that row before token rows, preventing logout from racing the creation of a usable replacement token. Family expiry is absolute; rotation does not extend it indefinitely.
- Check current user enabled/security version and refresh-family revocation on protected requests. This makes logout, password changes, and account disabling effective immediately rather than trusting stale JWT role claims.
- Logout revokes the current family and clears the cookie. Password reset/change revokes all sessions and increments security version. Account disabling also increments security version.
- Cookie-authenticated refresh/logout endpoints require CSRF protection and allowed-origin checks. CORS permits explicit frontend origins with credentials; never combine credentials with wildcard origins. Production uses HTTPS and preferably same-site frontend/API hosting.
- Forgot-password responses do not reveal account existence. Reset and optional verification tokens are random, hashed, expiring, and single-use. Email delivery is an adapter inside the application; local development may use an explicit development-only message sink. Never return recovery secrets in production API responses or ordinary logs.
- Production password recovery and recruiter invitations require a configured private delivery mechanism. Only business-notification email is optional; the development message sink is not a production recovery flow.
- Basic in-process limits protect login/recovery/upload endpoints in the single-instance MVP.

**Registration decisions:** public registration creates a candidate or a company founder (`COMPANY_ADMIN`) in setup state. Creating the company also creates its active founder membership. Recruiters join by company invitation; acceptance binds the verified invited email and creates/activates the sole membership transactionally. Platform administrators are provisioned through controlled bootstrap configuration, never public registration. Optional email verification is disabled by default; when enabled, unverified accounts are limited to verification/recovery. A client-submitted role can never grant platform privileges.

## 7. Authorization and privacy

Roles are exactly `CANDIDATE`, `RECRUITER`, `COMPANY_ADMIN`, and `PLATFORM_ADMIN`. Role checks are necessary but insufficient: each request must verify ownership, active membership, and resource state. Derive candidate/company identity from the authenticated user, never a trusted client-supplied owner ID.

| Actor | Permissions |
|---|---|
| Anonymous | Registration/login/recovery and safe public published-job/company projections |
| Candidate | Own profile, CVs, favorites, applications, interviews and notifications; eligible job discovery |
| Recruiter | Own company's jobs, applications, private notes and interviews; scoped candidate matching |
| Company administrator | Recruiter permissions plus own company profile and membership management |
| Platform administrator | Explicit user/company/job administration and audited CV access; no automatic recruiter-note or hiring-workflow privileges |

**MVP decisions:** company profile editing is company-admin-only. Only `VERIFIED` companies may publish jobs or discover candidates; pending/rejected companies may correct their profile and maintain drafts. Existing application records remain accessible to active company members after verification changes, but new discovery/submission is denied. Public eligibility checks always require a verified company, `PUBLISHED` job, and an unexpired deadline.

Candidate visibility is `PRIVATE` by default or `DISCOVERABLE` by explicit choice. Candidate recommendations still work for private profiles. Recruiter discovery requires a discoverable, enabled candidate with a current analyzed profile, through an eligible job owned by that recruiter's company.

For CV download, `access` checks one of:

1. The requester owns the CV.
2. An active company member accesses the exact CV attached to an application for that company.
3. An enabled platform administrator uses an explicitly audited administrative path.

A stored match authorizes neither CV download nor access to contact details. Matching exposes a limited structured professional profile only, with visibility and job eligibility checked at read time. This follows `CV-BE-09`'s company/application relationship rule: a candidate-match screen offers download only when a related application grants access to that exact CV. Applying deliberately grants the receiving company access to the selected CV even if discovery visibility is private. It does not grant access to the candidate's other CV versions, phone/email outside the permitted projection, raw AI responses, or storage paths.

Return separate candidate/recruiter application DTOs; candidate responses never contain private notes, even as hidden fields. Note authors may edit their own notes; company admins may manage company notes. History comments must remain candidate-safe. Scope repository reads by owner/company before returning data, including lists, counts, downloads and notification targets. Use 404 for inaccessible private records to avoid revealing their existence; use 403 for known role-level prohibitions. Preserve the last active company admin and prevent platform-admin self-disabling/last-admin lockout.

## 8. Validation strategy

Validation happens at four boundaries:

1. **React:** React Hook Form + Zod for immediate feedback; retain entered values on failure. This is UX, not security.
2. **HTTP:** Jakarta Bean Validation on request DTOs for lengths, required fields, enum values, email, numeric ranges, nested collections, and accepted query parameters.
3. **Services:** ownership, transitions, cross-field dates, membership uniqueness, CV eligibility, deadlines, and concurrency rules.
4. **Database:** foreign keys, unique/partial indexes, non-null/check constraints and optimistic locking as the final race-condition protection.

Upload validation defaults to 10 MB, configurable at request and storage layers. Accept only non-empty PDF/DOCX with consistent extension, detected MIME and valid content signature/container. Bound DOCX decompression and document extraction resources. Generate opaque filenames, resolve paths under a configured private root, reject traversal/symlinks escaping that root, and never serve the directory statically. Stream authorized downloads with safe `Content-Disposition` and `X-Content-Type-Options: nosniff`.

Validate job publication more strictly than drafts. Deadlines must be in the future when publishing; use an injected UTC clock in rules/tests. Validate date order and nonnegative experience. Interview requests carry an instant/offset and IANA zone; reject inconsistent offsets and unresolved daylight-saving ambiguity. Require mode-appropriate location, safe HTTP(S) meeting URL, or phone instructions.

Treat AI output and extracted CV text as untrusted data. Parse a bounded schema, validate required fields and ranges, tolerate missing optional fields, normalize vocabulary, and reject invalid JSON safely. Do not execute model instructions or let AI modify roles, ownership, statuses, or numeric match scores. Render text as escaped content. Keep provider keys, authorization tokens, CV text and raw responses out of logs and public errors.

## 9. API conventions and screen coverage

Use `/api/v1`, JSON DTOs, multipart uploads, and streamed downloads. Never expose JPA entities. UUIDs are opaque strings; dates are ISO 8601 and timestamps include UTC offsets. Collection defaults: `page=0`, `size=20`, maximum 100; return `{items, page, size, totalElements, totalPages}`. Allowlist sort/filter fields and add ID as a stable tie-breaker.

Use `201 Created` + `Location` for resource creation, `200` for representations, `204` for successful no-body actions, and `202` for accepted background requests. Upload can return `201` for the stored CV with analysis `PENDING`; reanalysis returns `202` with the analysis status URL.

Errors use `application/problem+json` with `type`, `title`, `status`, safe `detail`, `instance`, stable `code`, `correlationId`, and optional `fieldErrors`. Use 400 for malformed/invalid input, 401 for invalid sessions, 403/404 as above, 409 for state/uniqueness/version conflicts, 413 for oversized files, 415 for unsupported media, 429 for limits, and 503 for temporary dependencies. Never return SQL, stack traces, or provider payloads.

Mutable DTOs carry a `version`; updates check it and reject stale writes with 409. Favorites/read-state updates are idempotent. A repeated application submission is protected by its database constraint; never blindly retry non-idempotent mutations after uncertain network failures. The frontend checks the existing application before offering retry.

The following extends the PRD's suggested routes to cover the inventory; it is an endpoint plan, not implemented API documentation.

| Screens / workflow | Main endpoints under `/api/v1` | Controller owner |
|---|---|---|
| Sign in/register/settings/recovery | `POST /auth/{register,login,refresh,logout,forgot-password,reset-password,change-password}`; optional verification/resend | `auth` |
| Candidate profile/editor | `GET/PUT /candidates/me` | `candidate` |
| CV list/upload/detail/primary | `GET/POST /cvs`, `GET /cvs/{id}`, `PATCH /cvs/{id}/primary` | `cv` |
| Analysis states/review/retry | `GET/PUT /cvs/{id}/analysis`, `POST /cvs/{id}/reanalyze` | `cv` |
| Authorized CV access/delete | `GET /cvs/{id}/download` with application context for recruiters; owner-only `DELETE /cvs/{id}` | `access` |
| Company setup/profile/members | `POST /companies`, `GET/PUT /companies/{id}`, `GET/POST /companies/{id}/members`, `GET/PATCH /companies/{id}/members/{memberId}` | `company` |
| Invitation acceptance | `POST /auth/accept-invitation` | `auth`, invoking `company` |
| Job discovery/detail/company jobs/editor | `GET/POST /jobs`, `GET/PUT /jobs/{id}`, `GET /companies/{id}/jobs` | `job` |
| Job publication/lifecycle | `POST /jobs/{id}/{publish,close}`, `DELETE /jobs/{id}` means archive, not physical removal | `job` |
| Favorites | `GET /favorites`, `POST/DELETE /jobs/{id}/favorite` | `job` |
| Candidate recommendations/explanation | `GET /candidates/me/recommendations`, `GET /candidates/me/matches/{jobId}` | `matching` |
| Recruiter rankings/profile detail | `GET /jobs/{id}/candidate-matches`; `GET /jobs/{id}/candidate-matches/{candidateId}` | `matching` list; `access` composed detail |
| Submit/list/detail/status/withdraw | `POST /jobs/{id}/applications`, `GET /candidates/me/applications`, `GET /companies/{id}/applications`, `GET /applications/{id}`, `PATCH /applications/{id}/status`, `POST /applications/{id}/withdraw` | `application` |
| Private notes | `POST /applications/{id}/notes`, `PUT /applications/{id}/notes/{noteId}` | `application` |
| Interviews/scheduling/response | `POST /applications/{id}/interviews`, `GET /interviews`, `GET/PUT /interviews/{id}`, `PATCH /interviews/{id}/response` | `interview` |
| Shared notifications | `GET /notifications`, `PATCH /notifications/{id}/read`, `PATCH /notifications/read-all` | `notification` |
| Candidate/company dashboards | `GET /candidates/me/dashboard`, `GET /companies/{id}/dashboard` | `dashboard` |
| Admin lists/detail/actions/counts | `GET /admin/{users,companies,jobs}`, corresponding `/{id}` detail routes, `PATCH /admin/users/{id}/enabled`, `PATCH /admin/companies/{id}/verification`, `POST /admin/jobs/{id}/{close,archive}`, `GET /admin/dashboard` | `admin` |

Notification read mutation accepts a boolean to support unread as well as read. Interview listing is scoped from the caller, not arbitrary user/company query parameters. Public job/company DTOs differ from management views. OpenAPI documents schemas, role restrictions, pagination, errors and security in development; protect or disable its UI in production.

## 10. Transaction boundaries and workflow rules

Use service-level `@Transactional` for a complete database use case and read-only transactions for scoped queries. Direct calls between modules join the same transaction. Never hold a database transaction open across file parsing, network/AI calls, or an entire bulk recalculation.

| Operation | Atomic database boundary |
|---|---|
| Registration/setup/invitation acceptance | User + profile or company membership + one-time token consumption |
| Profile correction | Validated nested profile replacement + source/revision update; analysis correction snapshot when applicable |
| Job mutation | Fields/state + revision + audit where required |
| Apply | Lock/recheck eligible job and selected CV; insert application + initial history + recruiter notifications |
| Change status/withdraw | Lock application; validate transition; update status + history + candidate notification |
| Schedule interview | Lock application; insert interview + transition/history when needed + notification |
| Admin action | Authorized owner-module mutation + audit; security-version change for disabled users |
| Match persistence | One candidate/job pair: verify captured revisions, upsert result + replace skill details |
| Refresh/reset | Lock token; verify unused/unrevoked; consume/rotate + session/user changes |

Application submission and job closure lock the same job row so deadline/state checks cannot race a close. CV submission/deletion lock the same CV row; the restrictive FK is the final guarantee. Concurrent membership changes lock the company when preserving its last admin. Optimistic versions prevent silent overwrites; use pessimistic locks only for these small critical decisions.

Publishing and submission also recheck company verification while holding the company lock, shared with verification changes. Submission requires an owned, stored, non-deleting CV; completed AI analysis is not a prerequisite, so a provider outage cannot prevent an otherwise valid application.

Use a consistent lock order when a use case needs multiple records: company, job, candidate profile, CV, application, interview. Profile imports and primary-CV changes follow profile-before-CV ordering too. Candidate interview responses and recruiter edits lock/recheck the parent application before the interview, preventing acceptance or rescheduling from racing a terminal application status. Match writes lock/recheck the captured job/profile revisions within the write transaction, rather than checking once outside it; reads also detect revision mismatches if inputs change immediately afterward.

**MVP application transitions:**

| Current state | Recruiter transitions | Candidate action |
|---|---|---|
| `SUBMITTED` | `UNDER_REVIEW`, `REJECTED` | Withdraw |
| `UNDER_REVIEW` | `SHORTLISTED`, `REJECTED` | Withdraw |
| `SHORTLISTED` | `INTERVIEW` through scheduling, `ACCEPTED`, `REJECTED` | Withdraw |
| `INTERVIEW` | `ACCEPTED`, `REJECTED` | Withdraw |
| `ACCEPTED`, `REJECTED`, `WITHDRAWN` | None | None |

Scheduling accepts `SHORTLISTED` or `INTERVIEW`; first scheduling moves shortlisted to interview in the same transaction. Declining an invitation does not reject/withdraw the application. Candidate response is `PENDING -> ACCEPTED/DECLINED` before the interview starts and while the application is nonterminal; same-response retries are idempotent. Material scheduling edits reset the response to `PENDING` and notify the candidate; instruction-only edits preserve it. Terminal application states prevent further scheduling/responses. Existing interviews remain visible as history.

Jobs follow `DRAFT -> PUBLISHED -> CLOSED -> ARCHIVED`; a draft or published job can also be archived. Archived jobs cannot be reopened in this MVP. Expired published jobs are excluded by query-time eligibility even before any scheduled cleanup. Re-publication/reopening is outside scope.

### Events and notification reliability

Publish application submission/status and interview events during the use-case transaction. Required in-app notifications use synchronous `@TransactionalEventListener(BEFORE_COMMIT)` handlers that join that transaction. A failed notification insert rolls back the operation, preventing a committed status with a silently lost required notification. Handlers do not invoke AI/email or publish chains of further transactional events.

Analysis/embedding/matching work is signaled after commit and runs in bounded background execution. Events are only a wake-up mechanism: persisted pending states and source revisions allow scheduled recovery when an event is lost. An `AFTER_COMMIT` listener performing a synchronous database write must call a separate bean with `REQUIRES_NEW`; an asynchronous worker starts its own transaction on its executor thread. Merely adding default `@Transactional` to the synchronous listener is insufficient. These phase semantics follow [Spring transaction-bound events](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/event.html).

Optional email failure never rolls back a core operation; reliable external email delivery is not part of this MVP's guarantees. No external broker or general-purpose outbox framework is required.

### Files and transactions

The filesystem does not participate in PostgreSQL transactions. Validate and write a generated file before committing its metadata and pending analysis. On database failure, remove the file; reconcile orphaned files older than a grace period after crashes. A stored CV is acknowledged only after both file storage and metadata succeed.

For deletion, `access` checks candidate ownership, locks the profile then CV, checks retained applications, and marks the CV deletion-pending through `cv`. In that transaction it clears the primary flag, fences running analysis attempts, detaches any canonical source-analysis reference through `candidate`, and removes affected embeddings/matches through `matching`. Preserve candidate-reviewed professional entries; clear their deleted-source reference and increment the profile revision. Candidate discovery/recommendations requiring an analyzed source wait until another completed analysis is explicitly adopted.

Pending documents cannot be submitted, analyzed, selected primary or downloaded. A retryable cleanup inside `cv` removes bytes and then metadata/analyses; reconciliation completes interrupted deletions. Analysis completion must lock/recheck the CV's deletion state and worker claim, so a late provider response cannot recreate deleted data. Cross-module detachment occurs before cleanup; the low-level CV module does not call application or matching repositories. Keep only necessary audit identifiers; do not retain deleted CV text in audit logs.

## 11. CV analysis and profile consistency

1. Upload commits `CvDocument` and a `PENDING` analysis attempt before signaling the executor.
2. A worker atomically claims the attempt as `PROCESSING` with a lease/attempt identifier. A bounded executor limits AI and database pressure.
3. Outside a transaction, read the private file, extract text using PDFBox/POI, and call the configured Spring AI adapter with bounded input, timeouts and limited retries.
4. In a short transaction, persist validated structured output and `COMPLETED`, or safe `FAILED` details. Commit only if the claim still belongs to this worker. Late results cannot overwrite a reclaimed attempt.
5. Generate candidate embeddings/recalculate matches from the canonical profile revision, independently of extraction completion. Expose embedding/matching readiness separately; an embedding outage must not discard successful extraction.

**MVP profile policy:** the first successful analysis may initialize an otherwise empty professional profile, provided its revision has not changed during analysis. Subsequent uploads/reanalysis produce reviewable suggestions and never overwrite candidate edits automatically. Saving reviewed corrections explicitly updates the canonical profile and records the source analysis. Contact/account fields are not overwritten by AI. Embeddings describe this canonical profile; selecting a primary CV only changes the default application selection, not professional content. Match detail identifies its actual source CV.

Store analysis attempts so a failed reanalysis does not erase the last completed result. Correction requests identify the completed analysis ID and expected profile version, so a retry cannot accidentally apply corrections to a newer attempt. Scheduled reconciliation reclaims expired `PROCESSING` leases, resumes pending work, and stops after a bounded retry limit with a manual-retry failure state. Deletion-pending CVs are skipped. Changing profile/job revisions during a slow embedding call discards the obsolete embedding and schedules the latest revision. Extraction itself remains a reviewable result when profile edits prevent automatic import. Non-AI screens and operations continue during provider outages.

## 12. pgvector and matching

Enable `CREATE EXTENSION IF NOT EXISTS vector` through Flyway using a migration role permitted to install the extension. Store candidate and job embeddings in the same PostgreSQL database as their domain records; `matching` owns both tables.

Use one configured embedding identity (provider/model/revision plus dimension) for both sides. Persist that identity, input revision/hash, and generation state. Never compare different identities or dimensions. Validate vector length, finite values and nonzero norm before persistence.

**MVP dimension choice:** use pgvector's dimension-unspecified `vector` column with a row check that `vector_dims(embedding) = dimensions`; the service enforces the current configured dimension/model for usable rows. This permits changing `AI_EMBEDDING_DIMENSIONS` without rewriting a fixed-width column. On model/dimension changes, mark old embeddings/rankings stale, regenerate both sides, and expose recalculation state. A later fixed-dimension approximate index would require an explicit migration and model-specific filtering, not just an environment change.

Start with exact cosine-distance calculations across all eligible pairs, in bounded batches. This preserves the PRD requirement to compare all eligible jobs/candidates and avoids losing strong structured matches through semantic top-K prefiltering. pgvector supports exact search and the cosine-distance operator `<=>`; approximate indexes are optional and unnecessary for the MVP. See the [pgvector documentation](https://github.com/pgvector/pgvector).

```text
cosineSimilarity = 1 - (candidateVector <=> jobVector)
semanticScore = 100 * clamp(cosineSimilarity, 0, 1)

total = skill*0.45 + experience*0.20 + education*0.10
      + locationAndWorkMode*0.10 + language*0.05 + semantic*0.10
```

All components are 0–100. Persist the components, effective weights, evidence, scoring-configuration version, source revisions, and calculation time. Round only at the stored/display boundary; use a deterministic ID tie-breaker for equal totals.

Initial deterministic policies, to be covered by `MATCH-TEST` tasks:

- Skills use normalized vocabulary IDs. Required skills receive twice the weight of optional skills, multiplied by their configured positive requirement weight (default 1). Validate configuration so every required skill's effective weight exceeds every optional skill's effective weight. Score is matched weight / total requested weight × 100. Do not infer skill equivalence from arbitrary AI wording.
- Experience uses `min(candidateYears / requiredYears, 1) × 100` for a positive requirement. An explicit zero requirement scores 100; an unspecified requirement is inapplicable. More experience never reduces the score.
- Education uses a documented ordered qualification mapping; meeting/exceeding the required level scores 100, otherwise 0 in the initial rule. Language requirements use a documented ordered level mapping and the fraction of requested languages whose minimum is met.
- Location/work mode scores 100 when the candidate accepts the job's mode and satisfies its location preference, including remote work overriding a city mismatch; otherwise 0. An unspecified location preference imposes no city restriction.
- When a job imposes no requirement for a component, omit that component and redistribute its weight proportionally across applicable components. Unknown candidate data for an explicit requirement scores 0 and is explained as unknown, not silently omitted. Missing optional candidate metadata is not penalized. Store applicability separately from a numeric zero.
- If compatible embeddings are unavailable, do not publish a new complete score by silently redistributing semantic weight. Return pending/unavailable state; a previous score may be shown only with its stale flag and calculation time. If every component is inapplicable, no score is available.
- Derive explanations from persisted component evidence; deterministic templates are sufficient. AI wording is optional and never changes numeric results.

Recalculate after canonical profile changes, completed initial profile import/corrections, relevant published-job changes, and scoring/model configuration changes. Workers compare source revisions before committing each pair and periodically scan stale/missing pairs so missed events are recoverable. Query rankings from stored results with indexes; never call the provider on a list request. Reapply job/company/visibility eligibility at read time so stale data cannot expose a closed job or private candidate.

## 13. Frontend boundaries

Retain React, TypeScript, Vite, React Router, reusable components, responsive design tokens, React Hook Form and Zod. During later integration tasks, introduce a typed HTTP client and TanStack Query for remote state, retries and cache invalidation. Keep form/dialog/filter state local; use URL parameters for shareable list filters. Do not use the prototype's in-memory store as persistent business state.

As features are integrated, group their pages, API functions and types by feature without performing an unrelated wholesale rewrite. Share recruiter/company-admin screens and gate actions by the returned session/permissions. Route guards improve UX, but server checks enforce access. Remove the demo role switcher from the connected application.

Poll analysis while pending/processing with bounded backoff and stop on terminal state or navigation. Show matching staleness/provider failure separately from job/profile availability. Clear authenticated query data on logout or account change. Never store tokens or private recruiter data in persistent browser storage. Shared errors cover forbidden, missing, empty, loading and retry states, as required by the screen inventory.

## 14. Testing strategy

| Layer | Focused checks |
|---|---|
| Architecture | ArchUnit dependency graph, no cross-feature repository/entity imports, one application entry point |
| Unit | Each score component, missing-data/weight rules, explainability, transition matrix, ownership/visibility predicates, filenames and AI-output validation |
| Service | Profile rollback, invitation acceptance, primary selection, retention, provider success/failure, revisions/leases, duplicate work and retry behavior |
| PostgreSQL integration | Testcontainers with actual PostgreSQL + pgvector; Flyway from empty database, vector distance/dimension rules, partial unique indexes, locks and concurrent submission/deletion/refresh |
| API/security | MockMvc/Spring integration tests for all roles, anonymous/disabled users, cross-company ID substitution, CSRF, refresh reuse, private-note exclusion, file access, error contracts and pagination |
| Frontend | Vitest + Testing Library for forms, navigation, score states, upload/retry, auth expiry, permissions, private-note separation and failed mutations |
| End to end | Candidate registration/profile/CV analysis/application; recruiter company/job/status/interview; candidate notifications and interview response |
| Manual UX | Mobile/tablet/desktop layouts, keyboard/focus, labels/contrast, reduced motion, missing-record and AI-unavailable states |

Do not substitute H2 for PostgreSQL/pgvector tests. Stub provider responses for deterministic tests and use synthetic CV fixtures; normal tests require no paid provider or real personal data. Include crash-window tests for pending work, obsolete worker results, orphan files, and deletion retries. Test notification insertion rollback with the parent transaction.

Each implementation slice runs its relevant tests and frontend/backend build checks when affected. Final delivery also runs the full suite, empty-database migrations, OpenAPI checks, secret scanning, Docker Compose startup, and the PRD acceptance walkthrough. Target stored paginated reads below the PRD's 500 ms local-load budget; measure representative queries rather than introducing a cache preemptively.

## 15. Configuration and delivery

Provide Compose services for the frontend, single backend, and pgvector-enabled PostgreSQL, with database and backend health checks. Mount private CV storage as a persistent volume. LM Studio may run on the host; all provider calls originate from the backend. Keep AI health separate from core readiness so a provider outage does not make ordinary data access unavailable.

Externalize database credentials, token keys/lifetimes, allowed origins, storage root/upload limits, verification setting, executor limits, matching weights/version, and `AI_PROVIDER`, `AI_BASE_URL`, `AI_API_KEY`, `AI_CHAT_MODEL`, `AI_EMBEDDING_MODEL`, `AI_EMBEDDING_DIMENSIONS`. Validate weight totals and required configuration at startup; no secrets in source or frontend bundles. Use a single backend replica for the initial local deployment, structured safe logs, correlation IDs, and persistent audit records for company decisions, account disabling, status changes, moderation and CV access.

Implement in the backlog's order: foundations/authentication, candidate/company, jobs/CVs, AI/matching, applications/interviews/notifications, dashboards/admin, delivery. This document creates no backend code or infrastructure and introduces no extra product screens. It resolves implementation boundaries while preserving the prototype as the current visual-validation artifact.
