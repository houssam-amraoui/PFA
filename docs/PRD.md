# Product Requirements Document (PRD)

## RecruitAI — AI-Powered Recruitment and Job Matching Platform

**Document language:** English  
**Intended implementation agent:** Codex  
**Required architecture:** React frontend + one Spring Boot monolithic backend  
**Architecture constraint:** Do not use microservices

---

## 1. Product Summary

RecruitAI is a web-based recruitment platform that connects job candidates with companies and recruiters. Its main differentiator is the use of artificial intelligence to analyze candidate CVs, extract structured professional information, and rank job opportunities according to compatibility.

Instead of searching manually through many job listings, a candidate uploads a CV in PDF or DOCX format. The platform extracts the CV content, identifies skills, experience, education, certifications, and languages, then compares the candidate profile against all active jobs. The candidate receives a ranked list with a match percentage, matching strengths, missing skills, and a human-readable explanation.

Recruiters can publish jobs and receive a ranked list of suitable candidates for each job. They can review candidate profiles, view the original CV, track applications, update application statuses, add internal notes, and schedule interviews.

---

## 2. Mandatory Technical Constraints

Codex must implement the system according to the following constraints:

1. Use **React** for the frontend.
2. Use **Java and Spring Boot** for the backend.
3. Build exactly **one Spring Boot application** as a modular monolith.
4. Do **not** create microservices or independently deployable backend services.
5. Keep all domain models, repositories, business logic, controllers, security, AI integration, matching logic, notifications, and background jobs inside the same Spring Boot project.
6. Use one primary PostgreSQL database for the entire application.
7. Use PostgreSQL with the `pgvector` extension for embedding storage and semantic similarity search.
8. Store uploaded CV files locally for the initial version. The storage implementation must be behind a Java interface so it can be replaced later without changing business logic.
9. Use REST APIs between the React frontend and the Spring Boot backend.
10. Do not use Spring Cloud Gateway, Eureka, OpenFeign, Spring Cloud Config, Kafka, RabbitMQ, or database-per-service patterns.
11. If asynchronous work is needed, use Spring's internal asynchronous execution (`@Async`), scheduled jobs, or in-process application events. Do not introduce an external message broker for the MVP.

---

## 3. Problem Statement

Recruitment platforms commonly suffer from two problems:

- Candidates have difficulty identifying jobs that genuinely match their skills, experience, education, location, and preferences.
- Recruiters spend significant time reading, filtering, and ranking CVs.

Traditional keyword search cannot reliably understand related concepts. For example, a job may request a "Backend Developer" while a CV describes the candidate as a "Spring Boot Developer." The words differ, but the professional meaning is closely related.

RecruitAI combines structured matching rules with semantic similarity so that recommendations are relevant, explainable, and not based only on exact keyword matches.

---

## 4. Product Goals

- Allow candidates to generate a structured professional profile from an uploaded CV.
- Recommend and rank suitable jobs for each candidate.
- Recommend and rank suitable candidates for each job.
- Show a transparent match score and explanation.
- Reduce the time recruiters spend screening CVs.
- Allow candidates and recruiters to manage the full application lifecycle.
- Provide a coherent implementation that can be demonstrated and evaluated as a final-year project.

## 5. Non-Goals for the MVP

- Microservices or distributed-system architecture.
- Native Android or iOS applications.
- Payroll, employee onboarding, or human-resources management.
- Video interviews.
- Training or fine-tuning a custom machine-learning model.
- Integration with external job boards.
- Multi-tenant database isolation.
- External message brokers.
- Production-scale cloud file storage.

---

## 6. User Roles

### 6.1 Candidate

A candidate can:

- Register and sign in.
- Complete and update a professional profile.
- Upload one or more CV versions.
- View CV analysis results and correct extracted information.
- View recommended jobs ranked by match score.
- Search and filter jobs.
- Save jobs to favorites.
- Apply to jobs using a selected CV.
- Track application status.
- View notifications and interview invitations.

### 6.2 Recruiter

A recruiter belongs to a company and can:

- Manage the company profile when authorized.
- Create, edit, publish, close, and archive job listings.
- View applications submitted to company jobs.
- View candidates ranked for a job.
- Review candidate profiles and original CV files.
- Add internal notes.
- change application statuses.
- Schedule interviews.

### 6.3 Company Administrator

A company administrator can:

- Manage the company profile.
- Invite, activate, or deactivate recruiters belonging to the company.
- Perform all recruiter actions for the company.

### 6.4 Platform Administrator

A platform administrator can:

- Manage users and companies.
- Verify or reject company accounts.
- Moderate job listings.
- View basic platform statistics.
- Disable accounts or content when required.

### 6.5 Required Roles

Use these backend role constants:

- `CANDIDATE`
- `RECRUITER`
- `COMPANY_ADMIN`
- `PLATFORM_ADMIN`

---

## 7. Core User Flows

### 7.1 Candidate Registration and Profile Creation

1. The user registers with name, email, and password.
2. The user verifies the account if email verification is enabled.
3. The user signs in and receives a secure JWT-based session.
4. The candidate completes basic information, including city, education level, preferred job titles, preferred work modes, and employment preferences.

### 7.2 CV Upload and Analysis

1. The candidate uploads a PDF or DOCX CV.
2. The backend validates file type and file size.
3. The backend stores the original file locally using a generated safe filename.
4. The backend extracts plain text:
   - Apache PDFBox for PDF.
   - Apache POI for DOCX.
5. The backend sends the extracted text to the configured AI provider through Spring AI.
6. The AI response is validated and converted to structured domain data.
7. The backend saves the raw extracted text, structured analysis, and embedding.
8. The analysis status changes from `PENDING` to `PROCESSING`, then to `COMPLETED` or `FAILED`.
9. The candidate can review and correct extracted information.
10. The matching engine calculates job recommendations after successful analysis.

The structured CV result should include at least:

```json
{
  "suggestedJobTitle": "Backend Developer",
  "professionalSummary": "Java backend developer with two years of experience.",
  "skills": ["Java", "Spring Boot", "REST API", "MySQL", "Git"],
  "experienceYears": 2,
  "education": [
    {
      "degree": "Software Engineering",
      "institution": "Example University",
      "startDate": "2020-09",
      "endDate": "2024-06"
    }
  ],
  "experiences": [],
  "certifications": [],
  "languages": [
    {
      "name": "English",
      "level": "INTERMEDIATE"
    }
  ]
}
```

The backend must not trust AI output blindly. It must validate required fields, handle invalid JSON, tolerate missing optional values, and record a safe failure state.

### 7.3 Job Creation and Publication

1. An authorized recruiter creates a draft job.
2. The recruiter enters the job title, description, required skills, optional skills, experience, education, location, work mode, contract type, required languages, and application deadline.
3. The recruiter publishes the job.
4. The backend creates or updates the job embedding.
5. The matching engine ranks existing candidates for the job.

### 7.4 Candidate-to-Job Matching

1. The system loads an analyzed candidate profile.
2. It compares the candidate with active jobs whose deadlines have not passed.
3. It calculates structured component scores and semantic similarity.
4. It creates or updates match results.
5. It returns jobs ordered by the total score in descending order.
6. Each result includes the total score, component scores, matched skills, missing skills, and an explanation.

### 7.5 Job-to-Candidate Matching

1. A recruiter opens a published job.
2. The system retrieves candidate matches ordered by score.
3. The recruiter can filter by minimum score, location, experience, education, or application status.
4. Opening a result displays the structured profile, summary, skills, experience, missing requirements, explanation, and original CV when access is authorized.

### 7.6 Job Application Lifecycle

1. A candidate opens a job and selects a CV.
2. The candidate submits an application.
3. The initial status is `SUBMITTED`.
4. Recruiters may update the status using valid transitions.
5. The candidate can view the current status and status history.

Required application statuses:

- `SUBMITTED`
- `UNDER_REVIEW`
- `SHORTLISTED`
- `INTERVIEW`
- `ACCEPTED`
- `REJECTED`
- `WITHDRAWN`

### 7.7 Interview Scheduling

1. A recruiter schedules an interview for an eligible application.
2. The interview contains a date/time, time zone, location or online meeting link, and optional instructions.
3. The candidate receives an in-app notification.
4. The candidate may accept or decline the invitation.

---

## 8. Functional Requirements

### FR-01: Authentication and Authorization

- Support registration, login, logout, password change, and password reset.
- Hash passwords using BCrypt or Argon2.
- Use Spring Security and JWT access tokens.
- Enforce role-based and resource-ownership authorization on the backend.
- Do not rely on frontend route protection as the only authorization control.
- Prevent a recruiter from accessing another company's private applications or CVs.

### FR-02: Candidate Profile

- Create and update candidate personal and professional information.
- Manage skills, experiences, education, certifications, languages, preferred locations, work modes, and contract types.
- Allow candidates to correct AI-extracted information.

### FR-03: Company and Recruiter Management

- Create and update company information.
- Associate recruiters with exactly one company in the MVP.
- Support company verification status: `PENDING`, `VERIFIED`, or `REJECTED`.
- Only authorized company users can modify company jobs.

### FR-04: Job Management

- Create, read, update, publish, close, and archive jobs.
- Support job statuses: `DRAFT`, `PUBLISHED`, `CLOSED`, and `ARCHIVED`.
- Support search, pagination, sorting, and filters.
- Validate that application deadlines are valid.

### FR-05: CV Management

- Accept PDF and DOCX files only.
- Make the maximum upload size configurable; default to 10 MB.
- Store original filename, generated storage filename, MIME type, size, upload time, and owner.
- Prevent path traversal and executable upload attacks.
- Restrict CV download to the owner, authorized recruiters with a legitimate relationship, and platform administrators.
- Allow a candidate to select one primary CV.

### FR-06: AI Analysis

- Use Spring AI to integrate with either OpenAI or an OpenAI-compatible local LM Studio endpoint.
- Choose the provider through configuration, not code changes.
- Extract structured CV data.
- Generate a professional summary.
- Normalize skill names where possible.
- Generate embeddings for candidate profiles and jobs.
- Record provider errors without exposing API keys or sensitive CV content in logs.

### FR-07: Matching and Explainability

- Match one candidate against all eligible jobs.
- Match one job against all eligible candidates.
- Store scores so ranked results can be returned quickly.
- Recalculate relevant matches when a candidate profile, CV analysis, or job changes.
- Provide matched skills, missing required skills, component scores, and a concise explanation.
- The deterministic backend calculation is the source of truth for the numeric score. AI may help generate wording but must not invent or change the numeric score.

### FR-08: Favorites and Applications

- Candidates can add or remove job favorites.
- Prevent duplicate active applications by the same candidate to the same job.
- Store the exact CV selected for an application.
- Store application status history with actor and timestamp.
- Recruiters can add private notes that candidates cannot access.

### FR-09: Notifications

- Provide in-app notifications.
- Notify candidates when an application status changes or an interview is scheduled.
- Notify relevant recruiters when a candidate submits an application.
- Mark notifications as read or unread.
- Email delivery is optional for the MVP and must not block core operations.

### FR-10: Administration

- List and search users and companies.
- Verify company accounts.
- Activate or deactivate users.
- Moderate jobs.
- View dashboard counts such as users, companies, jobs, and applications.

---

## 9. Matching Score Specification

The total score must be between 0 and 100. The first implementation should use the following configurable weights:

| Component | Weight |
|---|---:|
| Required and preferred skill match | 45% |
| Experience match | 20% |
| Education match | 10% |
| Location and work-mode match | 10% |
| Language match | 5% |
| Semantic similarity | 10% |
| **Total** | **100%** |

Formula:

```text
Total Match Score =
  (Skill Score × 0.45) +
  (Experience Score × 0.20) +
  (Education Score × 0.10) +
  (Location/Work Mode Score × 0.10) +
  (Language Score × 0.05) +
  (Semantic Similarity Score × 0.10)
```

Each component score must be normalized to a value from 0 to 100 before applying its weight. Store both the total score and the components.

Example explanation:

> Your match score is 86%. You have 6 of the 8 required skills and meet the minimum experience requirement. Kafka and Kubernetes are missing from your current profile.

Rules for the initial implementation:

- Required skills have greater importance than optional skills.
- Having more experience than required must not reduce the score.
- A remote job can satisfy a location mismatch when the candidate accepts remote work.
- Missing optional data should not automatically produce a zero score; redistribute or handle the relevant component according to a documented rule.
- Semantic similarity must be calculated using pgvector distance and converted to a normalized score.
- Match explanations must be derived from stored component results so that they remain consistent with the score.

---

## 10. Example Match Scenario

A candidate profile contains:

- Java
- Spring Boot
- REST API
- MySQL
- Git
- Two years of experience
- Intermediate English

Expected example ordering:

1. **Backend Java Developer — approximately 95%**  
   Required skills: Java, Spring Boot, REST API, MySQL, Git.
2. **Full Stack Developer — approximately 65%**  
   Required skills: Spring Boot, React, PostgreSQL, Docker. Missing React and Docker reduce the score.
3. **Python Data Analyst — approximately 25%**  
   Required skills: Python, Pandas, Power BI, SQL.

The exact score may vary according to the configured weights, but the explanation and component scores must justify the result.

---

## 11. Modular Monolith Architecture

The backend is one Spring Boot application and one deployable unit. Organize it by business feature rather than as microservices.

Recommended package structure:

```text
com.recruitai
├── RecruitAiApplication.java
├── common
│   ├── config
│   ├── exception
│   ├── security
│   ├── validation
│   └── web
├── auth
├── user
├── candidate
├── company
├── job
├── cv
├── ai
├── matching
├── application
├── interview
├── notification
└── admin
```

Each feature package may contain its own:

```text
controller/
dto/
entity/
repository/
service/
mapper/
```

Rules:

- All packages remain in the same Spring Boot project.
- All JPA entities and repositories use the same database configuration.
- Feature modules communicate through direct Java service calls or in-process application events.
- Avoid circular dependencies between feature packages.
- Controllers must use DTOs and must not expose JPA entities directly.
- Business rules belong in services, not controllers.
- Use transactions for operations that update multiple related entities.

### 11.1 Runtime Components

- **React single-page application:** user interface.
- **Spring Boot modular monolith:** REST API, security, domain logic, AI integration, matching, notifications, file access, and background execution.
- **PostgreSQL + pgvector:** relational data and embeddings.
- **Local file directory:** original CV files for the MVP.
- **Configured AI provider:** OpenAI or local LM Studio, accessed from the Spring Boot application through Spring AI.

---

## 12. Backend Domain Model

All of the following models must be implemented inside the single Spring Boot application. Codex may refine attributes and relationships while preserving the described behavior.

### 12.1 Identity and Organization

- `User`: id, firstName, lastName, email, passwordHash, role, enabled, createdAt, updatedAt.
- `CandidateProfile`: userId, city, country, phone, headline, summary, totalExperienceYears, preferredWorkModes, preferredContractTypes, profileVisibility.
- `Company`: id, name, description, industry, website, city, country, logoPath, verificationStatus, createdAt, updatedAt.
- `CompanyMembership`: id, userId, companyId, membershipRole, active, createdAt.

### 12.2 Candidate Professional Data

- `Skill`: id, normalizedName, displayName.
- `CandidateSkill`: candidateProfileId, skillId, proficiencyLevel, yearsOfExperience, source.
- `Experience`: id, candidateProfileId, jobTitle, companyName, startDate, endDate, current, description.
- `Education`: id, candidateProfileId, degree, fieldOfStudy, institution, startDate, endDate.
- `Certification`: id, candidateProfileId, name, issuer, issueDate, expirationDate, credentialUrl.
- `Language`: id, normalizedName, displayName.
- `CandidateLanguage`: candidateProfileId, languageId, level.

### 12.3 CV and AI Analysis

- `CvDocument`: id, candidateProfileId, originalFilename, storedFilename, mimeType, sizeBytes, storagePath, primaryCv, uploadedAt.
- `CvAnalysis`: id, cvDocumentId, status, extractedText, professionalSummary, suggestedJobTitle, extractedExperienceYears, rawAiResponse, errorMessage, startedAt, completedAt.
- `CandidateEmbedding`: id, candidateProfileId, cvAnalysisId, embeddingModel, vector, updatedAt.

### 12.4 Jobs

- `Job`: id, companyId, createdByUserId, title, description, city, country, workMode, contractType, minimumExperienceYears, educationLevel, status, applicationDeadline, publishedAt, createdAt, updatedAt.
- `JobSkill`: jobId, skillId, required, weight.
- `JobLanguage`: jobId, languageId, minimumLevel, required.
- `JobEmbedding`: id, jobId, embeddingModel, vector, updatedAt.
- `FavoriteJob`: candidateProfileId, jobId, createdAt.

### 12.5 Matching, Applications, and Interviews

- `MatchResult`: id, candidateProfileId, jobId, totalScore, skillScore, experienceScore, educationScore, locationScore, languageScore, semanticScore, explanation, calculatedAt.
- `MatchSkillDetail`: id, matchResultId, skillId, matchType (`MATCHED`, `MISSING_REQUIRED`, `MISSING_OPTIONAL`).
- `JobApplication`: id, candidateProfileId, jobId, cvDocumentId, currentStatus, coverLetter, submittedAt, updatedAt.
- `ApplicationStatusHistory`: id, applicationId, fromStatus, toStatus, changedByUserId, note, changedAt.
- `RecruiterNote`: id, applicationId, authorUserId, content, createdAt, updatedAt.
- `Interview`: id, applicationId, scheduledByUserId, scheduledAt, timeZone, mode, locationOrUrl, instructions, candidateResponse, createdAt, updatedAt.

### 12.6 Notifications

- `Notification`: id, recipientUserId, type, title, message, relatedEntityType, relatedEntityId, read, createdAt.

### 12.7 Recommended Enumerations

- `UserRole`
- `CompanyVerificationStatus`
- `WorkMode`: `ONSITE`, `REMOTE`, `HYBRID`
- `ContractType`
- `JobStatus`
- `CvAnalysisStatus`: `PENDING`, `PROCESSING`, `COMPLETED`, `FAILED`
- `ApplicationStatus`
- `LanguageLevel`
- `ProficiencyLevel`
- `InterviewMode`: `ONSITE`, `PHONE`, `VIDEO`
- `CandidateResponse`: `PENDING`, `ACCEPTED`, `DECLINED`
- `NotificationType`

---

## 13. REST API Requirements

Use the `/api/v1` prefix. Return JSON except for file upload and authorized file download.

Suggested endpoint groups:

### Authentication

- `POST /api/v1/auth/register`
- `POST /api/v1/auth/login`
- `POST /api/v1/auth/refresh`
- `POST /api/v1/auth/forgot-password`
- `POST /api/v1/auth/reset-password`

### Candidate

- `GET /api/v1/candidates/me`
- `PUT /api/v1/candidates/me`
- `GET /api/v1/candidates/me/recommendations`
- `GET /api/v1/candidates/me/applications`

### CVs

- `POST /api/v1/cvs` using `multipart/form-data`
- `GET /api/v1/cvs`
- `GET /api/v1/cvs/{id}`
- `GET /api/v1/cvs/{id}/analysis`
- `POST /api/v1/cvs/{id}/reanalyze`
- `PATCH /api/v1/cvs/{id}/primary`
- `GET /api/v1/cvs/{id}/download`
- `DELETE /api/v1/cvs/{id}`

### Companies and Recruiters

- `POST /api/v1/companies`
- `GET /api/v1/companies/{id}`
- `PUT /api/v1/companies/{id}`
- `POST /api/v1/companies/{id}/members`
- `GET /api/v1/companies/{id}/members`

### Jobs

- `GET /api/v1/jobs`
- `POST /api/v1/jobs`
- `GET /api/v1/jobs/{id}`
- `PUT /api/v1/jobs/{id}`
- `POST /api/v1/jobs/{id}/publish`
- `POST /api/v1/jobs/{id}/close`
- `DELETE /api/v1/jobs/{id}`
- `GET /api/v1/jobs/{id}/candidate-matches`

### Favorites and Applications

- `POST /api/v1/jobs/{id}/favorite`
- `DELETE /api/v1/jobs/{id}/favorite`
- `GET /api/v1/favorites`
- `POST /api/v1/jobs/{id}/applications`
- `GET /api/v1/applications/{id}`
- `PATCH /api/v1/applications/{id}/status`
- `POST /api/v1/applications/{id}/notes`
- `POST /api/v1/applications/{id}/interviews`

### Notifications

- `GET /api/v1/notifications`
- `PATCH /api/v1/notifications/{id}/read`
- `PATCH /api/v1/notifications/read-all`

### Administration

- `GET /api/v1/admin/users`
- `PATCH /api/v1/admin/users/{id}/enabled`
- `GET /api/v1/admin/companies`
- `PATCH /api/v1/admin/companies/{id}/verification`
- `GET /api/v1/admin/dashboard`

API requirements:

- Use consistent error responses.
- Validate request DTOs with Jakarta Bean Validation.
- Use pagination for collection endpoints.
- Support safe sorting and filtering.
- Return appropriate HTTP status codes.
- Document APIs with OpenAPI/Swagger.

---

## 14. Frontend Requirements

### 14.1 Required Technology

- React with TypeScript.
- Vite as the build tool.
- React Router for routing.
- A consistent component library or styling system.
- A data-fetching layer such as TanStack Query.
- A form library such as React Hook Form with schema validation.

### 14.2 Candidate Pages

- Registration and login.
- Candidate dashboard.
- Profile editor.
- CV list, upload, analysis progress, and extracted-data review.
- Job search with filters.
- Recommended jobs ranked by match score.
- Job detail with score breakdown and explanation.
- Favorites.
- Application form.
- Application tracking.
- Interview invitations.
- Notifications.

### 14.3 Recruiter and Company Pages

- Recruiter dashboard.
- Company profile editor.
- Job list and job editor.
- Job details and ranked candidate matches.
- Application pipeline.
- Candidate detail and authorized CV viewer/download.
- Recruiter notes.
- Interview scheduling.
- Notifications.

### 14.4 Administrator Pages

- Admin dashboard.
- User management.
- Company verification.
- Job moderation.

### 14.5 UX Requirements

- Provide loading, empty, success, and error states.
- Show CV analysis progress without blocking the page.
- Make match score explanations easy to understand.
- Use accessible labels, keyboard navigation, and sufficient color contrast.
- Confirm destructive actions.
- Make the UI responsive for desktop and mobile web browsers.
- Never expose private recruiter notes to candidates.

---

## 15. Data and Persistence Requirements

- Use PostgreSQL as the only application database.
- Enable and use `pgvector` for embeddings.
- Use Spring Data JPA for relational persistence.
- Use Flyway or Liquibase for schema migrations.
- Use database constraints and indexes for data integrity and query performance.
- Add unique constraints where appropriate, including normalized skill names and candidate/job application uniqueness.
- Store timestamps in UTC.
- Keep embedding dimension configurable and consistent with the selected embedding model.
- Recreate embeddings when the configured model changes.
- Do not store CV binary content directly in the database for the MVP; store file metadata and the local storage path.

---

## 16. AI Provider Configuration

The backend must support:

- OpenAI, or
- An OpenAI-compatible LM Studio endpoint.

Configure the provider through environment variables or Spring configuration. At minimum, support:

```text
AI_PROVIDER
AI_BASE_URL
AI_API_KEY
AI_CHAT_MODEL
AI_EMBEDDING_MODEL
AI_EMBEDDING_DIMENSIONS
```

Requirements:

- Never commit API keys.
- Define timeouts and limited retries.
- Validate structured AI output.
- Record analysis status and user-safe failure messages.
- Avoid logging complete CV text, authorization tokens, or secrets.
- The application must remain usable for non-AI administration and data access when the AI provider is temporarily unavailable.

---

## 17. Background Processing

CV analysis and bulk match recalculation can take several seconds. Implement them inside the same Spring Boot application using controlled background execution.

- Use a configured `TaskExecutor` and `@Async`, or in-process application events.
- Persist job status before background work begins.
- Make operations idempotent where practical.
- Prevent duplicate concurrent analysis of the same CV.
- Limit concurrency to avoid exhausting AI-provider or database resources.
- Recover stale `PROCESSING` records after an application restart through a scheduled reconciliation job if required.
- Do not use Kafka, RabbitMQ, or a separate worker service in the MVP.

---

## 18. Security and Privacy Requirements

- Enforce HTTPS in production.
- Use secure password hashing.
- Use short-lived access tokens and a secure refresh-token strategy.
- Validate authorization for every protected resource.
- Validate uploaded file type by MIME type and content signature where possible, not filename extension only.
- Generate storage filenames; never trust user-provided paths.
- Prevent SQL injection by using parameterized persistence APIs.
- Apply safe CORS configuration for the deployed frontend origin.
- Add login and upload rate limits if practical.
- Do not expose stack traces or sensitive internal data in API responses.
- Apply least-privilege access to CVs and candidate data.
- Record important audit actions such as company verification, account disabling, application status changes, and CV access.
- Provide a way for a candidate to delete a CV when it is not required by retained application records or documented retention rules.

---

## 19. Non-Functional Requirements

### Performance

- Paginated read endpoints should respond within 500 ms under normal local development load, excluding AI calls and file transfers.
- CV upload should acknowledge successful storage quickly, while analysis proceeds asynchronously.
- Recommendation queries should use stored match results and indexes rather than recalculating every score on each request.

### Reliability

- AI failures must not corrupt candidate profiles or jobs.
- Failed analysis can be retried safely.
- Database migrations must run consistently in development and deployment.
- Use structured logging with correlation IDs where practical.

### Maintainability

- Keep clear boundaries between feature packages.
- Use DTOs, mappers, services, repositories, and global exception handling.
- Document non-obvious matching rules.
- Keep configuration externalized.

### Accessibility and Localization

- Meet basic WCAG 2.1 AA practices for forms, navigation, contrast, and keyboard access.
- Keep frontend text ready for future internationalization, even if the MVP ships in one language.

---

## 20. Testing Requirements

### Backend

- Unit tests for matching component calculations and score weighting.
- Unit tests for authorization and application-status transition rules.
- Service tests for CV analysis success and failure handling.
- Repository integration tests using PostgreSQL-compatible testing, preferably Testcontainers.
- Controller/API integration tests for critical flows.
- File-upload validation tests.

### Frontend

- Component tests for core forms and match-score display.
- Integration tests for authentication, CV upload, job application, and recruiter status updates.
- At least one end-to-end happy-path test covering candidate registration through application submission.

### Quality Gate

- The application builds successfully.
- Automated tests pass.
- Database migrations apply to an empty database.
- No secrets are committed.
- API documentation is available in development.

---

## 21. Deployment and Development Environment

Provide a Docker Compose configuration for local development containing:

- PostgreSQL with pgvector enabled.
- The Spring Boot backend.
- The React frontend.
- Optionally LM Studio is configured as an external host endpoint; it does not need to run inside Docker Compose.

Also provide:

- `.env.example` without secrets.
- Backend and frontend README instructions.
- Database migration scripts.
- A configurable local CV upload directory mounted as a volume.
- Health checks for the backend and database.

Prometheus, Grafana, and distributed tracing are optional and outside the initial MVP unless time remains. Zipkin is not required because the backend is not distributed.

---

## 22. MVP Acceptance Criteria

The MVP is complete when all of the following are demonstrated:

1. A candidate can register, log in, and edit a profile.
2. A company user can create a company and an authorized recruiter can publish a job.
3. A candidate can upload a valid PDF or DOCX CV.
4. The system stores the CV, extracts text, invokes the configured AI provider, and saves validated structured analysis.
5. The system creates candidate and job embeddings in PostgreSQL with pgvector.
6. The system calculates and stores explainable match scores.
7. A candidate can view jobs ordered by match score, including matched and missing skills.
8. A recruiter can view candidates ordered by match score for a company job.
9. A candidate can favorite and apply to a job using a selected CV.
10. A recruiter can update application status and the candidate can see the change.
11. A recruiter can schedule an interview and the candidate receives an in-app notification.
12. Role and ownership rules prevent unauthorized access.
13. All backend features are contained in one Spring Boot project and use one database.
14. No microservices, service discovery, API gateway, external message broker, or database-per-service architecture is present.
15. The main automated tests pass and local setup is documented.

---

## 23. Suggested Implementation Order for Codex

Implement the product incrementally in this order:

1. Create the React and Spring Boot project foundations.
2. Configure PostgreSQL, pgvector, migrations, validation, error handling, and OpenAPI.
3. Implement users, authentication, JWT security, and role authorization.
4. Implement candidate, company, and recruiter models and APIs.
5. Implement job creation, publication, search, and filtering.
6. Implement secure local CV upload and text extraction.
7. Implement Spring AI integration and structured CV analysis.
8. Implement embeddings and the matching algorithm with tests.
9. Implement candidate recommendations and recruiter candidate ranking.
10. Implement favorites, applications, status history, recruiter notes, and interviews.
11. Implement in-app notifications and administrator features.
12. Complete frontend screens and connect them to the APIs.
13. Add integration and end-to-end tests.
14. Add Docker Compose, environment examples, seed data, and final documentation.

Codex should keep the application runnable after each phase and should not introduce microservices at any later phase.

---

## 24. Final Architecture Decision

RecruitAI is a **modular monolith**:

- One React frontend.
- One Spring Boot backend application.
- One PostgreSQL database with pgvector.
- One local file-storage implementation for CVs.
- One configurable AI integration layer inside the backend.
- All domain models and business modules in the same Spring Boot codebase.

This decision is mandatory for the project. Any future scaling discussion may describe possible evolution, but the implementation defined by this PRD must not use microservices.
