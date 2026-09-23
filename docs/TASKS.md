# RecruitAI Implementation Tasks

This backlog decomposes the MVP from `PRD.md` and `SCREEN_INVENTORY.md` into small tasks intended to be implemented one at a time. Complete only the selected task and its direct prerequisites. Do not pull future tasks into scope.

## Task conventions

- `FE`: frontend prototype using local fixtures or mocked services; no live API dependency.
- `BE`: backend domain, persistence, service, security, or endpoint implementation.
- `INT`: connect an existing frontend prototype to implemented APIs and handle live states.
- `TEST`: focused automated tests or an explicit quality check.
- A task is complete only when relevant documentation, validation, authorization, loading, empty, and error behavior within that task are handled.

## 1. Application foundation (`CORE`)

### Frontend prototype

- [ ] `CORE-FE-01` Scaffold the React + TypeScript Vite application with lint, format, build, and test scripts.
- [ ] `CORE-FE-02` Add React Router and route placeholders for public, candidate, recruiter, company-admin, and platform-admin areas.
- [ ] `CORE-FE-03` Implement design tokens from `DESIGN_SYSTEM.md` as global CSS variables and base styles.
- [ ] `CORE-FE-04` Build accessible shared primitives for buttons, fields, badges, cards, dialogs, alerts, and loading indicators.
- [ ] `CORE-FE-05` Build responsive public and authenticated app-shell prototypes with skip link and focus management.
- [ ] `CORE-FE-06` Configure TanStack Query, React Hook Form, and the selected schema-validation library.
- [ ] `CORE-FE-07` Add shared not-found, forbidden, and unexpected-error route prototypes.

### Backend implementation

- [ ] `CORE-BE-01` Scaffold one Spring Boot application with feature-oriented packages and required base dependencies.
- [ ] `CORE-BE-02` Configure PostgreSQL, pgvector, JPA, and Flyway for local development.
- [ ] `CORE-BE-03` Add the initial migration enabling pgvector and common database conventions.
- [ ] `CORE-BE-04` Implement UTC auditing fields and JPA auditing configuration.
- [ ] `CORE-BE-05` Implement consistent API error DTOs and global exception handling.
- [ ] `CORE-BE-06` Configure Jakarta Bean Validation and map validation failures to safe API errors.
- [ ] `CORE-BE-07` Configure OpenAPI documentation for `/api/v1` endpoints.
- [ ] `CORE-BE-08` Configure safe CORS and environment-specific application settings.
- [ ] `CORE-BE-09` Add correlation IDs and logging rules that exclude secrets, tokens, and CV content.
- [ ] `CORE-BE-10` Add backend health reporting without exposing sensitive configuration.

### API integration

- [ ] `CORE-INT-01` Create the typed frontend HTTP client with base URL, JSON handling, and normalized API errors.
- [ ] `CORE-INT-02` Add global query defaults for retries, stale data, and mutation error handling.
- [ ] `CORE-INT-03` Connect frontend error routes and global feedback to API authorization and server failures.
- [ ] `CORE-INT-04` Generate or maintain TypeScript API types from the documented backend contract.

### Testing

- [ ] `CORE-TEST-01` Verify frontend lint, type-check, unit-test, and production-build commands.
- [ ] `CORE-TEST-02` Add accessibility tests for shared frontend primitives and app shells.
- [ ] `CORE-TEST-03` Add backend context-start and global error-contract tests.
- [ ] `CORE-TEST-04` Add a Testcontainers PostgreSQL + pgvector smoke test for migrations.
- [ ] `CORE-TEST-05` Verify OpenAPI is available in development and disabled or protected as configured elsewhere.

## 2. Authentication and accounts (`AUTH`)

### Frontend prototype

- [x] `AUTH-FE-01` Prototype the sign-in screen with validation and loading/error states.
- [x] `AUTH-FE-02` Prototype the registration screen with role-appropriate account inputs.
- [x] `AUTH-FE-03` Prototype forgot-password and reset-password screens.
- [x] `AUTH-FE-04` Prototype the conditional account-verification state.
- [x] `AUTH-FE-05` Prototype account settings with password change and sign-out actions.
- [x] `AUTH-FE-06` Add authenticated and role-based route guards using a mocked session.

### Backend implementation

- [x] `AUTH-BE-01` Create the `User` entity, `UserRole` enum, repository, and migration.
- [x] `AUTH-BE-02` Implement candidate account registration with normalized unique email and password hashing.
- [x] `AUTH-BE-03` Implement the supported recruiter/company-user registration behavior without creating extra roles.
- [x] `AUTH-BE-04` Implement credential authentication and short-lived JWT access-token issuance.
- [x] `AUTH-BE-05` Implement secure refresh-token persistence, rotation, revocation, and logout.
- [x] `AUTH-BE-06` Configure Spring Security route rules and method-level authorization.
- [x] `AUTH-BE-07` Implement forgot-password token creation with non-enumerating responses.
- [x] `AUTH-BE-08` Implement reset-password token validation, one-time use, and password update.
- [x] `AUTH-BE-09` Implement authenticated password change with current-password verification.
- [x] `AUTH-BE-10` Implement optional account-verification tokens behind configuration.
- [x] `AUTH-BE-11` Add authentication rate-limit protection for login and recovery endpoints.

### API integration

- [x] `AUTH-INT-01` Connect registration to the backend and route each successful account to its required setup state.
- [x] `AUTH-INT-02` Connect sign-in, session restoration, and role-dashboard routing.
- [x] `AUTH-INT-03` Connect access-token refresh and retry one eligible failed request safely.
- [x] `AUTH-INT-04` Connect logout and clear client-side authenticated state.
- [x] `AUTH-INT-05` Connect forgot-password and reset-password flows.
- [x] `AUTH-INT-06` Connect password change and account-verification states.
- [x] `AUTH-INT-07` Replace mocked route guards with authenticated role claims and forbidden handling.

### Testing

- [ ] `AUTH-TEST-01` Add backend unit tests for password hashing, token expiry, rotation, and revocation.
- [ ] `AUTH-TEST-02` Add API tests for registration, login, refresh, logout, and duplicate email.
- [ ] `AUTH-TEST-03` Add API tests for password recovery that prevent account enumeration and token reuse.
- [ ] `AUTH-TEST-04` Add authorization tests for all four roles and disabled users.
- [ ] `AUTH-TEST-05` Add frontend tests for auth form validation, session expiry, and role routing.

## 3. Candidate profiles (`CAND`)

### Frontend prototype

- [ ] `CAND-FE-01` Prototype the candidate profile summary screen with mocked professional data.
- [ ] `CAND-FE-02` Prototype editing personal details, headline, summary, location, phone, and visibility.
- [ ] `CAND-FE-03` Prototype repeatable skill and experience editors.
- [ ] `CAND-FE-04` Prototype repeatable education and certification editors.
- [ ] `CAND-FE-05` Prototype language, preferred location, work-mode, and contract-type editors.
- [ ] `CAND-FE-06` Add unsaved-change, validation, empty, and save-feedback states to the profile editor.

### Backend implementation

- [ ] `CAND-BE-01` Create candidate profile entities, enums, repositories, constraints, and migration.
- [ ] `CAND-BE-02` Create normalized `Skill` and candidate-skill persistence with source metadata.
- [ ] `CAND-BE-03` Create experience, education, certification, language, and candidate-language persistence.
- [ ] `CAND-BE-04` Implement candidate profile read DTO mapping for the current user.
- [ ] `CAND-BE-05` Implement transactional candidate profile updates with nested collection validation.
- [ ] `CAND-BE-06` Enforce candidate ownership and prevent other roles from editing candidate-owned data.
- [ ] `CAND-BE-07` Publish an in-process profile-changed event for later match recalculation.

### API integration

- [ ] `CAND-INT-01` Connect the profile summary to `GET /api/v1/candidates/me`.
- [ ] `CAND-INT-02` Populate and submit the basic profile editor through `PUT /api/v1/candidates/me`.
- [ ] `CAND-INT-03` Integrate skills and experience collection editing with server validation errors.
- [ ] `CAND-INT-04` Integrate education, certifications, and languages with server validation errors.
- [ ] `CAND-INT-05` Integrate employment preferences and refresh profile-dependent cached data after save.

### Testing

- [ ] `CAND-TEST-01` Add service tests for nested profile creation, replacement, and rollback behavior.
- [ ] `CAND-TEST-02` Add repository tests for normalized skill and language uniqueness.
- [ ] `CAND-TEST-03` Add API tests for profile ownership, validation, and role restrictions.
- [ ] `CAND-TEST-04` Add frontend tests for repeatable profile fields and failed-save value preservation.

## 4. Companies and memberships (`COMP`)

### Frontend prototype

- [ ] `COMP-FE-01` Prototype company creation, profile, and edit screens with verification status.
- [ ] `COMP-FE-02` Prototype the company-admin recruiter-management list.
- [ ] `COMP-FE-03` Prototype recruiter invitation and membership-detail tasks.
- [ ] `COMP-FE-04` Add permission-dependent company and membership action states.

### Backend implementation

- [ ] `COMP-BE-01` Create `Company`, verification enum, repository, constraints, and migration.
- [ ] `COMP-BE-02` Create `CompanyMembership`, membership role/status rules, repository, and migration.
- [ ] `COMP-BE-03` Implement company creation and associate the creating authorized user.
- [ ] `COMP-BE-04` Implement company read and update services with authorization checks.
- [ ] `COMP-BE-05` Enforce one active company association per recruiter for the MVP.
- [ ] `COMP-BE-06` Implement company-member listing with pagination.
- [ ] `COMP-BE-07` Implement recruiter invitation or membership creation using the MVP's supported account state.
- [ ] `COMP-BE-08` Implement company-admin membership activation and deactivation.

### API integration

- [ ] `COMP-INT-01` Connect company creation and route successful creation to company profile.
- [ ] `COMP-INT-02` Connect company profile read/edit and verification-status display.
- [ ] `COMP-INT-03` Connect recruiter-management pagination and membership status actions.
- [ ] `COMP-INT-04` Connect recruiter invitation with duplicate/conflict feedback.
- [ ] `COMP-INT-05` Hide unauthorized company actions while preserving backend enforcement.

### Testing

- [ ] `COMP-TEST-01` Add service tests for company creation and single-company membership rules.
- [ ] `COMP-TEST-02` Add authorization tests for recruiter versus company-admin actions.
- [ ] `COMP-TEST-03` Add API tests for company update, member listing, invitation, and activation state.
- [ ] `COMP-TEST-04` Add frontend tests for permission-dependent company and membership controls.

## 5. Job management and discovery (`JOB`)

### Frontend prototype

- [ ] `JOB-FE-01` Prototype the candidate job-search list with filters, sorting, pagination, and states.
- [ ] `JOB-FE-02` Prototype the candidate job-detail screen without match-specific data.
- [ ] `JOB-FE-03` Prototype the recruiter company-job list with status filters.
- [ ] `JOB-FE-04` Prototype the shared create/edit job form with skills and languages.
- [ ] `JOB-FE-05` Prototype recruiter job detail with status-dependent actions.
- [ ] `JOB-FE-06` Add publish, close, archive, and destructive-action confirmation states.

### Backend implementation

- [ ] `JOB-BE-01` Create job entities, status/work/contract enums, repositories, constraints, and migration.
- [ ] `JOB-BE-02` Create job-skill and job-language persistence with required/optional metadata.
- [ ] `JOB-BE-03` Implement draft job creation for an authorized company user.
- [ ] `JOB-BE-04` Implement job update rules and application-deadline validation.
- [ ] `JOB-BE-05` Implement job publication with required-field validation and timestamping.
- [ ] `JOB-BE-06` Implement valid job close and archive transitions.
- [ ] `JOB-BE-07` Implement public active-job search with safe filters, sort allowlist, and pagination.
- [ ] `JOB-BE-08` Implement public job detail while excluding private company data.
- [ ] `JOB-BE-09` Implement company-scoped job listing across all statuses.
- [ ] `JOB-BE-10` Enforce company ownership for every recruiter job mutation.
- [ ] `JOB-BE-11` Publish in-process job-changed events for embedding and match updates.

### API integration

- [ ] `JOB-INT-01` Connect candidate job search, URL-backed filters, sorting, and pagination.
- [ ] `JOB-INT-02` Connect candidate job detail with expired/closed/not-found handling.
- [ ] `JOB-INT-03` Connect the recruiter company-job list and status filters.
- [ ] `JOB-INT-04` Connect draft job creation and route to the created job detail.
- [ ] `JOB-INT-05` Connect job editing and map field validation errors.
- [ ] `JOB-INT-06` Connect publish, close, and archive actions with query invalidation.

### Testing

- [ ] `JOB-TEST-01` Add service tests for deadline validation and status transitions.
- [ ] `JOB-TEST-02` Add repository tests for job filtering, pagination, and allowed sorting.
- [ ] `JOB-TEST-03` Add API authorization tests preventing cross-company mutations.
- [ ] `JOB-TEST-04` Add frontend tests for job form validation and status-dependent actions.
- [ ] `JOB-TEST-05` Add API tests ensuring only eligible published jobs appear in candidate search.

## 6. CV storage and management (`CV`)

### Frontend prototype

- [ ] `CV-FE-01` Prototype the candidate CV list with primary and analysis-status indicators.
- [ ] `CV-FE-02` Prototype PDF/DOCX upload with format, size, progress, and error states.
- [ ] `CV-FE-03` Prototype CV detail with metadata and authorized actions.
- [ ] `CV-FE-04` Prototype primary-CV selection and guarded deletion confirmations.

### Backend implementation

- [ ] `CV-BE-01` Create `CvDocument`, repository, indexes, and migration.
- [ ] `CV-BE-02` Define the file-storage interface and safe local-storage implementation.
- [ ] `CV-BE-03` Implement configurable file-size, MIME, extension, and content-signature validation.
- [ ] `CV-BE-04` Implement candidate CV upload with generated filename and transactional metadata persistence.
- [ ] `CV-BE-05` Implement the candidate-owned CV list and detail endpoints.
- [ ] `CV-BE-06` Implement primary-CV selection while enforcing exactly zero or one primary CV.
- [ ] `CV-BE-07` Implement authorized streamed CV download with safe response headers.
- [ ] `CV-BE-08` Implement deletion rules that protect CVs retained by applications.
- [ ] `CV-BE-09` Implement recruiter CV access only for a legitimate company/application relationship.
- [ ] `CV-BE-10` Record required CV access audit events without logging document content.

### API integration

- [ ] `CV-INT-01` Connect the CV list and metadata states.
- [ ] `CV-INT-02` Connect multipart upload with progress, cancellation, and validation feedback.
- [ ] `CV-INT-03` Connect CV detail and secure file download.
- [ ] `CV-INT-04` Connect primary selection and refresh dependent application selectors.
- [ ] `CV-INT-05` Connect guarded deletion and display retention conflicts.

### Testing

- [ ] `CV-TEST-01` Add unit tests for safe filenames and path-traversal prevention.
- [ ] `CV-TEST-02` Add upload validation tests for PDF, DOCX, spoofed, executable, oversized, and empty files.
- [ ] `CV-TEST-03` Add service tests for primary selection and retained-document deletion rules.
- [ ] `CV-TEST-04` Add API authorization tests for owner, related recruiter, unrelated recruiter, and admin download.
- [ ] `CV-TEST-05` Add frontend tests for upload validation, progress, failure, and retry states.

## 7. AI analysis and embeddings (`AI`)

### Frontend prototype

- [ ] `AI-FE-01` Prototype CV analysis pending, processing, completed, and failed states.
- [ ] `AI-FE-02` Prototype the extracted-data review and correction form.
- [ ] `AI-FE-03` Prototype reanalysis and AI-provider-unavailable feedback without blocking non-AI actions.

### Backend implementation

- [ ] `AI-BE-01` Create `CvAnalysis`, status enum, repository, and migration.
- [ ] `AI-BE-02` Configure a bounded task executor for in-process analysis work.
- [ ] `AI-BE-03` Implement PDF text extraction with Apache PDFBox.
- [ ] `AI-BE-04` Implement DOCX text extraction with Apache POI.
- [ ] `AI-BE-05` Define the configurable AI provider abstraction using Spring AI.
- [ ] `AI-BE-06` Configure OpenAI and OpenAI-compatible LM Studio settings through environment properties.
- [ ] `AI-BE-07` Implement the structured CV-analysis prompt and response DTO.
- [ ] `AI-BE-08` Validate AI JSON, tolerate missing optional values, and reject invalid required data safely.
- [ ] `AI-BE-09` Implement asynchronous analysis state transitions and safe failure recording.
- [ ] `AI-BE-10` Prevent duplicate concurrent analysis for the same CV.
- [ ] `AI-BE-11` Implement analysis-status/detail retrieval and authorized manual reanalysis.
- [ ] `AI-BE-12` Implement candidate correction of extracted data without trusting raw AI output.
- [ ] `AI-BE-13` Create candidate and job embedding entities using configurable vector dimensions.
- [ ] `AI-BE-14` Implement embedding generation and persistence for completed candidate analysis.
- [ ] `AI-BE-15` Implement embedding generation and persistence when a job is published or updated.
- [ ] `AI-BE-16` Detect embedding-model changes and mark incompatible embeddings for recreation.
- [ ] `AI-BE-17` Add stale-processing reconciliation for interrupted analysis jobs.

### API integration

- [ ] `AI-INT-01` Poll or refresh CV analysis status without blocking the rest of the CV screen.
- [ ] `AI-INT-02` Connect completed analysis data to the review/correction form.
- [ ] `AI-INT-03` Connect corrected analysis data submission and refresh candidate profile data.
- [ ] `AI-INT-04` Connect manual reanalysis with duplicate-processing and provider-failure feedback.

### Testing

- [ ] `AI-TEST-01` Add text-extraction tests using minimal valid PDF and DOCX fixtures.
- [ ] `AI-TEST-02` Add service tests for valid, malformed, partial, and provider-error AI responses.
- [ ] `AI-TEST-03` Add tests for analysis status transitions, idempotency, and duplicate prevention.
- [ ] `AI-TEST-04` Add repository tests for pgvector candidate and job embeddings.
- [ ] `AI-TEST-05` Verify logs and API errors do not expose raw CV text, secrets, or provider internals.
- [ ] `AI-TEST-06` Add frontend tests for processing, completed, failed, correction, and retry states.

## 8. Matching and recommendations (`MATCH`)

### Frontend prototype

- [ ] `MATCH-FE-01` Build a reusable match-score summary and component-breakdown prototype.
- [ ] `MATCH-FE-02` Prototype candidate recommended-jobs ranking with matched and missing skills.
- [ ] `MATCH-FE-03` Extend candidate job detail with a match explanation prototype.
- [ ] `MATCH-FE-04` Prototype recruiter candidate-match ranking and filters.
- [ ] `MATCH-FE-05` Prototype recruiter candidate-match detail with authorized CV access.

### Backend implementation

- [ ] `MATCH-BE-01` Create match-result and match-skill-detail persistence with indexes and migration.
- [ ] `MATCH-BE-02` Implement required-versus-optional skill component scoring.
- [ ] `MATCH-BE-03` Implement experience component scoring without penalizing excess experience.
- [ ] `MATCH-BE-04` Implement education component scoring and documented missing-data handling.
- [ ] `MATCH-BE-05` Implement location/work-mode scoring including accepted remote work.
- [ ] `MATCH-BE-06` Implement required-language component scoring.
- [ ] `MATCH-BE-07` Implement pgvector semantic similarity lookup and normalized score conversion.
- [ ] `MATCH-BE-08` Implement configurable weight aggregation bounded from 0 to 100.
- [ ] `MATCH-BE-09` Implement explanations derived only from stored component results.
- [ ] `MATCH-BE-10` Implement transactional match upsert for one candidate/job pair.
- [ ] `MATCH-BE-11` Recalculate candidate-to-job matches after relevant candidate changes.
- [ ] `MATCH-BE-12` Recalculate job-to-candidate matches after relevant job changes.
- [ ] `MATCH-BE-13` Implement ranked candidate recommendations from stored eligible match results.
- [ ] `MATCH-BE-14` Implement company-authorized candidate-match ranking and filters for a job.
- [ ] `MATCH-BE-15` Implement match detail DTOs with components, skills, explanation, and calculation time.

### API integration

- [ ] `MATCH-INT-01` Connect recommended jobs to stored rankings with pagination and stale-data states.
- [ ] `MATCH-INT-02` Connect candidate job detail to match components and explanation.
- [ ] `MATCH-INT-03` Connect recruiter candidate rankings and URL-backed filters.
- [ ] `MATCH-INT-04` Connect recruiter candidate-match detail and authorized CV download.
- [ ] `MATCH-INT-05` Refresh relevant rankings after CV analysis, profile edits, or job changes complete.

### Testing

- [ ] `MATCH-TEST-01` Add unit tests for every component score boundary and missing-data rule.
- [ ] `MATCH-TEST-02` Add unit tests for configurable weighting, normalization, and 0–100 bounds.
- [ ] `MATCH-TEST-03` Add integration tests for pgvector distance ordering and score conversion.
- [ ] `MATCH-TEST-04` Add service tests proving explanation data matches stored numeric components.
- [ ] `MATCH-TEST-05` Add API tests for candidate and recruiter ranking order, filters, and authorization.
- [ ] `MATCH-TEST-06` Add frontend tests for score display, matched/missing skills, and no-match states.

## 9. Favorites (`FAV`)

### Frontend prototype

- [ ] `FAV-FE-01` Prototype the candidate favorites list with empty and pagination states.
- [ ] `FAV-FE-02` Add mocked favorite toggles to job lists and job detail.

### Backend implementation

- [ ] `FAV-BE-01` Create favorite-job persistence with candidate/job uniqueness and migration.
- [ ] `FAV-BE-02` Implement idempotent add-favorite and remove-favorite operations.
- [ ] `FAV-BE-03` Implement the candidate-owned paginated favorites endpoint.

### API integration

- [ ] `FAV-INT-01` Connect favorite toggles with optimistic state and rollback on failure.
- [ ] `FAV-INT-02` Connect the favorites list and keep job-list favorite state synchronized.

### Testing

- [ ] `FAV-TEST-01` Add repository and service tests for duplicate and idempotent favorite operations.
- [ ] `FAV-TEST-02` Add API tests for ownership and inaccessible jobs.
- [ ] `FAV-TEST-03` Add frontend tests for optimistic toggle success and rollback.

## 10. Applications and recruiter notes (`APP`)

### Frontend prototype

- [ ] `APP-FE-01` Prototype candidate application submission with CV selection and cover letter.
- [ ] `APP-FE-02` Prototype candidate application list and detail with status history.
- [ ] `APP-FE-03` Prototype the recruiter application pipeline with job/status filters.
- [ ] `APP-FE-04` Prototype recruiter application detail with status controls and private notes.
- [ ] `APP-FE-05` Add candidate-withdrawal and recruiter-status confirmation states.

### Backend implementation

- [ ] `APP-BE-01` Create application and status-history entities, enums, repositories, and migration.
- [ ] `APP-BE-02` Add database protection against duplicate active candidate/job applications.
- [ ] `APP-BE-03` Implement candidate application submission with an owned CV snapshot reference.
- [ ] `APP-BE-04` Implement candidate-owned paginated application listing and detail.
- [ ] `APP-BE-05` Define and enforce valid application status transitions.
- [ ] `APP-BE-06` Implement authorized recruiter status updates with actor and timestamp history.
- [ ] `APP-BE-07` Implement valid candidate withdrawal and status history.
- [ ] `APP-BE-08` Implement company-scoped application pipeline filtering and pagination.
- [ ] `APP-BE-09` Create recruiter-note persistence and migration.
- [ ] `APP-BE-10` Implement authorized private recruiter note creation and update.
- [ ] `APP-BE-11` Ensure recruiter notes are excluded from all candidate-facing DTOs.
- [ ] `APP-BE-12` Publish in-process events for application submission and status changes.

### API integration

- [ ] `APP-INT-01` Connect application submission, CV selection, duplicate feedback, and success routing.
- [ ] `APP-INT-02` Connect candidate application list, detail, and status history.
- [ ] `APP-INT-03` Connect candidate withdrawal with valid-state handling.
- [ ] `APP-INT-04` Connect recruiter pipeline filters and pagination.
- [ ] `APP-INT-05` Connect recruiter application detail, status transitions, and history refresh.
- [ ] `APP-INT-06` Connect private recruiter note creation/editing without exposing notes in candidate views.

### Testing

- [ ] `APP-TEST-01` Add unit tests for every allowed and rejected status transition.
- [ ] `APP-TEST-02` Add service tests for duplicate submission and selected-CV ownership.
- [ ] `APP-TEST-03` Add API authorization tests for candidate, related recruiter, unrelated recruiter, and admin access.
- [ ] `APP-TEST-04` Add tests proving recruiter notes never appear in candidate responses.
- [ ] `APP-TEST-05` Add frontend tests for submission, status updates, withdrawal, and private-note behavior.

## 11. Interviews (`INTV`)

### Frontend prototype

- [ ] `INTV-FE-01` Prototype recruiter interview scheduling with time zone, mode, and location/link rules.
- [ ] `INTV-FE-02` Prototype recruiter interview list and detail.
- [ ] `INTV-FE-03` Prototype candidate interview invitation list and detail.
- [ ] `INTV-FE-04` Prototype candidate accept and decline confirmation states.

### Backend implementation

- [ ] `INTV-BE-01` Create interview entities, mode/response enums, repository, and migration.
- [ ] `INTV-BE-02` Implement scheduling eligibility and date/time/time-zone validation.
- [ ] `INTV-BE-03` Implement authorized recruiter interview scheduling for an application.
- [ ] `INTV-BE-04` Implement company-scoped interview listing and detail.
- [ ] `INTV-BE-05` Implement candidate-owned interview listing and detail.
- [ ] `INTV-BE-06` Implement candidate accept/decline response rules.
- [ ] `INTV-BE-07` Implement permitted recruiter interview updates without overwriting candidate response improperly.
- [ ] `INTV-BE-08` Publish an in-process interview-scheduled event.

### API integration

- [ ] `INTV-INT-01` Connect recruiter scheduling and return to the created interview detail.
- [ ] `INTV-INT-02` Connect recruiter interview list/detail and permitted edits.
- [ ] `INTV-INT-03` Connect candidate invitation list/detail.
- [ ] `INTV-INT-04` Connect candidate accept/decline and refresh related application state.

### Testing

- [ ] `INTV-TEST-01` Add service tests for scheduling eligibility, time validation, and response transitions.
- [ ] `INTV-TEST-02` Add API authorization tests for related and unrelated candidates/recruiters.
- [ ] `INTV-TEST-03` Add frontend tests for scheduling validation and candidate response states.

## 12. Notifications (`NOTIF`)

### Frontend prototype

- [ ] `NOTIF-FE-01` Prototype the shared notifications list with read/unread, empty, and pagination states.
- [ ] `NOTIF-FE-02` Prototype a notification indicator and authorized deep-link behavior in each app shell.

### Backend implementation

- [ ] `NOTIF-BE-01` Create notification entities, type enum, repository, indexes, and migration.
- [ ] `NOTIF-BE-02` Create candidate notifications for application status changes.
- [ ] `NOTIF-BE-03` Create candidate notifications for scheduled interviews.
- [ ] `NOTIF-BE-04` Create relevant recruiter notifications for new applications.
- [ ] `NOTIF-BE-05` Implement recipient-owned paginated notification listing.
- [ ] `NOTIF-BE-06` Implement recipient-owned mark-one-read and mark-all-read operations.
- [ ] `NOTIF-BE-07` Map notification targets without leaking unauthorized entity information.

### API integration

- [ ] `NOTIF-INT-01` Connect notification list pagination and unread counts.
- [ ] `NOTIF-INT-02` Connect mark-one-read and mark-all-read with rollback on failure.
- [ ] `NOTIF-INT-03` Connect notification deep links with safe missing/forbidden target handling.

### Testing

- [ ] `NOTIF-TEST-01` Add event-handler tests for each required notification type.
- [ ] `NOTIF-TEST-02` Add API tests for recipient isolation and read operations.
- [ ] `NOTIF-TEST-03` Add frontend tests for unread state, mark-all, and deep-link behavior.

## 13. Role dashboards (`DASH`)

### Frontend prototype

- [ ] `DASH-FE-01` Prototype the candidate dashboard with profile, CV, recommendation, application, and interview summaries.
- [ ] `DASH-FE-02` Prototype the recruiter/company-admin dashboard with job, application, interview, and notification summaries.
- [ ] `DASH-FE-03` Prototype dashboard loading, partial-data, empty, and unavailable-AI states.

### Backend implementation

- [ ] `DASH-BE-01` Implement a candidate dashboard summary assembled from authorized stored data.
- [ ] `DASH-BE-02` Implement a company-scoped recruiter dashboard summary.
- [ ] `DASH-BE-03` Ensure dashboard queries use counts/summaries rather than unbounded entity loading.

### API integration

- [ ] `DASH-INT-01` Connect candidate dashboard summary and navigation targets.
- [ ] `DASH-INT-02` Connect recruiter/company-admin dashboard summary and navigation targets.
- [ ] `DASH-INT-03` Keep non-AI dashboard areas usable when AI summaries are unavailable.

### Testing

- [ ] `DASH-TEST-01` Add API tests for candidate and company dashboard scoping.
- [ ] `DASH-TEST-02` Add repository/query tests for dashboard counts.
- [ ] `DASH-TEST-03` Add frontend tests for role-specific dashboard content and partial failures.

## 14. Platform administration (`ADMIN`)

### Frontend prototype

- [ ] `ADMIN-FE-01` Prototype the admin dashboard with user, company, job, and application counts.
- [ ] `ADMIN-FE-02` Prototype user management list/detail and enable/disable confirmation.
- [ ] `ADMIN-FE-03` Prototype company verification list/detail and verify/reject actions.
- [ ] `ADMIN-FE-04` Prototype job moderation list/detail and moderation confirmation.

### Backend implementation

- [ ] `ADMIN-BE-01` Implement platform dashboard count queries and endpoint.
- [ ] `ADMIN-BE-02` Implement paginated user search/filter and safe user detail DTOs.
- [ ] `ADMIN-BE-03` Implement user enable/disable with self-lockout and authorization safeguards.
- [ ] `ADMIN-BE-04` Implement paginated company search/filter for verification workflows.
- [ ] `ADMIN-BE-05` Implement company verification transitions with audit information.
- [ ] `ADMIN-BE-06` Implement paginated job moderation listing and admin job detail.
- [ ] `ADMIN-BE-07` Implement the PRD-required job moderation action without expanding moderation scope.
- [ ] `ADMIN-BE-08` Restrict every admin endpoint to `PLATFORM_ADMIN`.

### API integration

- [ ] `ADMIN-INT-01` Connect admin dashboard counts.
- [ ] `ADMIN-INT-02` Connect user search/detail and enable/disable actions.
- [ ] `ADMIN-INT-03` Connect company verification queues and decisions.
- [ ] `ADMIN-INT-04` Connect job moderation list/detail and actions.
- [ ] `ADMIN-INT-05` Add consistent forbidden and stale-record feedback across admin screens.

### Testing

- [ ] `ADMIN-TEST-01` Add authorization tests rejecting every non-platform-admin role.
- [ ] `ADMIN-TEST-02` Add API tests for user search, enable/disable, and safeguards.
- [ ] `ADMIN-TEST-03` Add API tests for company verification transitions and audit data.
- [ ] `ADMIN-TEST-04` Add API tests for job moderation behavior.
- [ ] `ADMIN-TEST-05` Add frontend tests for admin filters, confirmations, and stale-record errors.

## 15. Local delivery and end-to-end quality (`DELIV`)

### Frontend prototype

- [ ] `DELIV-FE-01` Audit all inventory screens for responsive behavior at mobile, tablet, and desktop widths.
- [ ] `DELIV-FE-02` Audit keyboard navigation, focus order, labels, contrast, and reduced motion across shared flows.
- [ ] `DELIV-FE-03` Replace remaining hard-coded user-facing strings with localization-ready message keys or structured resources.

### Backend implementation

- [ ] `DELIV-BE-01` Create Docker Compose services for pgvector PostgreSQL, the Spring Boot backend, and React frontend.
- [ ] `DELIV-BE-02` Add database and backend health checks and dependency-aware startup configuration.
- [ ] `DELIV-BE-03` Add a configurable local CV-storage volume.
- [ ] `DELIV-BE-04` Create `.env.example` with all required non-secret configuration keys.
- [ ] `DELIV-BE-05` Add safe local seed data for all roles and representative match scenarios.
- [ ] `DELIV-BE-06` Document frontend, backend, database, AI-provider, and Docker Compose setup.

### API integration

- [ ] `DELIV-INT-01` Verify frontend routing and API base URLs in local and container environments.
- [ ] `DELIV-INT-02` Verify CORS, authentication cookies/tokens, uploads, and downloads through Docker Compose.
- [ ] `DELIV-INT-03` Verify the application remains usable for non-AI operations when the configured AI provider is unavailable.

### Testing

- [ ] `DELIV-TEST-01` Add an end-to-end candidate flow from registration through application submission.
- [ ] `DELIV-TEST-02` Add an end-to-end recruiter flow from company/job setup through status update and interview scheduling.
- [ ] `DELIV-TEST-03` Add an end-to-end candidate check for receiving status and interview notifications.
- [ ] `DELIV-TEST-04` Run all frontend and backend automated tests in a clean environment.
- [ ] `DELIV-TEST-05` Verify migrations apply to an empty PostgreSQL + pgvector database.
- [ ] `DELIV-TEST-06` Scan committed content for secrets and sensitive test data.
- [ ] `DELIV-TEST-07` Verify the production frontend and backend builds succeed.
- [ ] `DELIV-TEST-08` Perform the final MVP acceptance-criteria walkthrough and record any unmet criterion.

## Suggested execution order

1. `CORE`
2. `AUTH`
3. `CAND` and `COMP`
4. `JOB`
5. `CV`
6. `AI`
7. `MATCH`
8. `FAV` and `APP`
9. `INTV` and `NOTIF`
10. `DASH` and `ADMIN`
11. `DELIV`

Within a module, implement only the prerequisites needed for the selected task. A typical vertical slice is prototype task → backend task(s) → integration task → focused test task, but backend foundations may precede the prototype when required by the selected task.
