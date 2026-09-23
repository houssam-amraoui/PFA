# RecruitAI API Contract

## 1. Scope and notation

Target REST contract for [PRD.md](PRD.md), [SCREEN_INVENTORY.md](SCREEN_INVENTORY.md), and [ARCHITECTURE.md](ARCHITECTURE.md). This document defines the later integration of the React frontend with the single Spring Boot application. No endpoints or application code are implemented by this document. PostgreSQL, pgvector, storage, and AI providers remain behind that application; browsers never call them directly.

Every path below is relative to `/api/v1`. Tables specify method, path, request, successful response, access, and endpoint-specific failures. Common errors and validation rules in sections 2–3 apply to **every** endpoint. `—` means no request body, or no response body for 204. Named schemas are defined below; they are contract notation, not implementation code.

Schema notation: `field: Type` is required; `field?: Type` may be omitted in a request; `Type|null` explicitly allows null; `Type[]` is an array; `A + {…}` includes all fields of A. Response fields are always present unless an explicitly different projection is specified. `UUID`, `Instant`, `Date`, and `Month` are strings; `version` is a nonnegative integer. All enum strings are case sensitive.

Choices not fixed by the source documents, including limits and enum members, are **MVP contract decisions** here. They add no new product screens. Existing lifecycle action routes from the architecture are retained; ordinary data edits use PUT/PATCH, collections use GET/POST, and deletion uses DELETE.

## 2. Transport, access, pagination, and concurrency

- JSON requests/responses use `application/json`; errors use `application/problem+json`. Multipart is limited to CV upload. Downloads return binary content.
- IDs are opaque UUIDs. Instants include an offset on input and return UTC `Z`. Calendar dates use `YYYY-MM-DD`; education/experience months use `YYYY-MM`. Country values are ISO two-letter uppercase codes. Text is plain text, not executable HTML.
- Reject unknown request fields, filters, sort fields, malformed IDs, enum values, dates, and JSON with 400. Reject duplicate scalar query parameters. Never accept owner IDs, roles, scores, or statuses except where expressly listed.
- PUT replaces the defined editable aggregate: required arrays must be sent, `[]` clears them, and nullable scalars must be sent as null to clear them. PATCH changes only its specifically listed fields. No generic JSON Patch or implicit mass assignment.
- Protected calls use `Authorization: Bearer <accessToken>`. Each checks current account eligibility and session revocation. Access tokens remain in memory; refresh tokens are cookie-only. Private responses use `Cache-Control: no-store`.
- Access aliases: **Public** = anonymous permitted; **Session** = any enabled authenticated user; **C** = candidate, own resources; **R** = active RECRUITER or COMPANY_ADMIN in the resource's company; **CA** = active COMPANY_ADMIN in that company; **PA** = PLATFORM_ADMIN. Setup-only CA access is explicitly noted. Roles confer no cross-company access. PA has no implicit hiring-workflow or private-note access.
- Return 401 for absent/expired/invalid authentication; 403 for a role-level prohibition; 404 for an inaccessible private resource. Ownership applies before counts, pagination, nested projections, or file streaming. Conditional actions are rechecked on mutation, even if a previous response advertised permission.
- All collection endpoints use `Page<T> = {items:T[], page:integer, size:integer, totalElements:integer, totalPages:integer}`. Defaults `page=0`, `size=20`; `page>=0`, `1<=size<=100`. Empty/out-of-range pages return 200 and `items:[]`; zero results have `totalPages:0`.
- Sort syntax is one `sort=field,asc|desc`; each list below specifies its allowlist and default. Always append `id ASC` as a tie-breaker. Default direction is the listed default; an explicitly supplied sort must include direction. No arbitrary database fields.
- `q` is trimmed case-insensitive text, 1–200 characters if supplied, and searches only the fields specified for that collection. Omit empty filters. Enum list filters use repeated parameters, e.g. `status=SUBMITTED&status=SHORTLISTED`. Values within a field are OR; different fields are AND. Filters and access predicates apply before pagination/counts.
- Date filters use instants: `from` inclusive, `to` exclusive, with `from<to`. Numeric `min`/`max` pairs are inclusive and require `min<=max`. Booleans are `true` or `false`.
- Mutable resource responses include `version`. Content/state mutations require that version in their payload. DELETE uses `?version=N`, avoiding a DELETE body. A mismatch returns 409 `VERSION_CONFLICT`; refetch before resubmitting. Creation starts at version 0. A change in a nested owned entry increments its aggregate's version.
- Favorite and notification read-state setters are intentionally idempotent without versions. Primary-CV selection also requires the profile version because it affects multiple CVs. Interview creation requires the application version. These exceptions are explicit below.
- 201 includes `Location` for the created resource. Pollable 202 responses include `Location` for the polling resource and `Retry-After: 3`; generic recovery/verification delivery acknowledgements have neither a polling resource nor those headers. 204 has no body. 429/temporary 503 include `Retry-After` when known. Clients must not blindly retry non-idempotent POST requests after an uncertain network result; first reconcile through the relevant list/detail.

## 3. Errors, validation, and shared enums

All failed operations are atomic from the caller's perspective except explicitly accepted asynchronous cleanup/work. Example:

```json
{
  "type": "urn:recruitai:problem:validation-error",
  "title": "Validation failed",
  "status": 400,
  "detail": "Correct the indicated fields.",
  "instance": "/api/v1/jobs",
  "code": "VALIDATION_ERROR",
  "correlationId": "69c7c5a8-e882-4da3-a20e-9d46527c1da1",
  "fieldErrors": [
    {"field": "skills[0].weight", "code": "OUT_OF_RANGE", "message": "Must be greater than zero."}
  ]
}
```

`fieldErrors` is omitted for non-field failures. Each field error contains exactly `field`, `code`, and safe `message`; never echo passwords, tokens, CV content, or raw provider output. Field paths also address query/multipart fields. Error `type` uses the lowercase hyphenated form of the top-level code. Messages are displayable; frontend decisions use stable codes.

| HTTP | Common code(s) | Meaning |
|---|---|---|
| 400 | `MALFORMED_REQUEST`, `VALIDATION_ERROR` | Invalid syntax, unsupported field/filter, or field/cross-field validation |
| 401 | `UNAUTHENTICATED`, `SESSION_EXPIRED`, `INVALID_CREDENTIALS` | Missing/invalid session; login failure is generic, including disabled users |
| 403 | `FORBIDDEN`, `CSRF_FAILED`, `VERIFICATION_REQUIRED` | Role prohibition, invalid CSRF/origin, or verification gate |
| 404 | `NOT_FOUND` | Missing or inaccessible resource; no distinction for private IDs |
| 409 | `VERSION_CONFLICT`, `STATE_CONFLICT` | Stale version or operation incompatible with current state |
| 413 | `FILE_TOO_LARGE` | Upload exceeds returned configured limit |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Wrong request media type or unsupported/mismatched CV format |
| 429 | `RATE_LIMITED` | Request limit exceeded |
| 500 | `INTERNAL_ERROR` | Safe generic server error with correlation ID |
| 503 | `SERVICE_UNAVAILABLE` | Required synchronous storage/database/delivery dependency temporarily unavailable |

Field error codes: `REQUIRED`, `INVALID_FORMAT`, `INVALID_ENUM`, `TOO_LONG`, `TOO_MANY_ITEMS`, `OUT_OF_RANGE`, `DUPLICATE`, `INVALID_DATE_ORDER`, `INVALID_TIME_ZONE`, `OFFSET_MISMATCH`, `MUTUALLY_EXCLUSIVE`, `UNKNOWN_REFERENCE`. Endpoint-specific 409/token codes are listed in the endpoint tables. A structurally valid request failing a current-state business rule uses 409, not a field error. AI failures after acceptance appear in status DTOs rather than changing a successful upload into an HTTP failure.

Common limits (enforced by server and mirrored by forms): names 1–100 characters each, titles/company names 1–200, city 1–100, phone at most 30, email at most 254 with normalized case-insensitive uniqueness, URLs at most 2048 and HTTP(S) without embedded credentials. Optional text uses null for absence, not whitespace. Passwords have at least 12 characters and at most 72 UTF-8 bytes; never trim or silently truncate. Confirmation fields are frontend-only. Terms acceptance must be true at registration.

Professional summary at most 5000; descriptions at most 10000; cover letters and interview instructions at most 5000; notes at most 5000. Experience values are decimal years in [0,80], up to two decimals. Collections: at most 100 skills, 50 experiences, 30 education entries, 50 certifications, 30 languages, and 20 entries per preference array. Duplicate normalized vocabulary or preference entries are invalid. Dates must be ordered; a current experience has null endDate, a finished experience requires endDate. Credential expiration cannot precede issue date. Numeric scores are 0–100; effective weights are 0–1.

| Enum | Values |
|---|---|
| Role | `CANDIDATE`, `RECRUITER`, `COMPANY_ADMIN`, `PLATFORM_ADMIN` |
| Visibility | `PRIVATE`, `DISCOVERABLE` |
| Verification | `PENDING`, `VERIFIED`, `REJECTED` |
| WorkMode | `ONSITE`, `REMOTE`, `HYBRID` |
| ContractType | `FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`, `TEMPORARY` |
| EducationLevel (ordered) | `NONE`, `SECONDARY`, `ASSOCIATE`, `BACHELOR`, `MASTER`, `DOCTORATE` |
| LanguageLevel (ordered) | `BEGINNER`, `INTERMEDIATE`, `ADVANCED`, `FLUENT`, `NATIVE` |
| ProficiencyLevel | `BEGINNER`, `INTERMEDIATE`, `ADVANCED`, `EXPERT` |
| JobStatus | `DRAFT`, `PUBLISHED`, `CLOSED`, `ARCHIVED` |
| AnalysisStatus | `PENDING`, `PROCESSING`, `COMPLETED`, `FAILED` |
| Readiness | `NOT_READY`, `PENDING`, `PROCESSING`, `READY`, `FAILED` |
| ApplicationStatus | `SUBMITTED`, `UNDER_REVIEW`, `SHORTLISTED`, `INTERVIEW`, `ACCEPTED`, `REJECTED`, `WITHDRAWN` |
| InterviewMode | `ONSITE`, `PHONE`, `VIDEO` |
| CandidateResponse | `PENDING`, `ACCEPTED`, `DECLINED` |
| NotificationType | `APPLICATION_SUBMITTED`, `APPLICATION_STATUS_CHANGED`, `INTERVIEW_SCHEDULED`, `INTERVIEW_UPDATED`, `INTERVIEW_RESPONSE_CHANGED` |

Education null means unknown/no explicit requirement; `NONE` is a known no-qualification value. Application status is distinct from candidate interview response. Unknown enum values are never silently coerced.

## 4. Authentication, registration, account settings

Schemas:

- `UserIdentity = {id:UUID, firstName:string, lastName:string, email:string, role:Role, enabled:boolean, emailVerified:boolean, version:integer}`.
- `MembershipContext = {id:UUID, companyId:UUID, role:RECRUITER|COMPANY_ADMIN, active:boolean, verificationStatus:Verification}`.
- `SessionView = {user:UserIdentity, membership:MembershipContext|null, setupRequired:boolean, permissions:string[]}`. Permission names are `CREATE_COMPANY`, `EDIT_COMPANY`, `MANAGE_MEMBERS`, `MANAGE_JOBS`, `DISCOVER_CANDIDATES`, `MANAGE_APPLICATIONS`, `ADMINISTER_PLATFORM`; the list contains only applicable permissions. Candidate ownership is implicit in C routes.
- `TokenResponse = {accessToken:string, tokenType:"Bearer", expiresIn:integer, session:SessionView}`. `expiresIn` is seconds (default 600). Refresh secrets are never JSON fields.
- `AuthConfig = {emailVerificationEnabled:boolean, termsVersion:string, passwordMinCharacters:integer, passwordMaxUtf8Bytes:integer}`.
- `Acknowledgement = {message:string}` with a generic account-independent message.

| Method / endpoint | Request | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| GET `/auth/config` | — | 200 AuthConfig | Public | Common errors only |
| GET `/auth/csrf` | — | 200 `{token:string, headerName:"X-CSRF-TOKEN"}` | Public | Creates/refreshes anti-CSRF context; no account data |
| POST `/auth/register` | `{firstName,lastName,email,password,accountType:"CANDIDATE"\|"COMPANY",termsAccepted:boolean,termsVersion:string}` | 201 `{userId:UUID,nextStep:"VERIFY_EMAIL"\|"SIGN_IN"}`; Location `/auth/me` | Public | 400 field rules/unknown terms version; 409 `EMAIL_IN_USE`; COMPANY creates only a setup CA identity, no arbitrary role accepted |
| POST `/auth/login` | `{email:string,password:string}` | 200 TokenResponse; set refresh cookie | Public | 401 `INVALID_CREDENTIALS`; 403 `VERIFICATION_REQUIRED` only after correct credentials |
| POST `/auth/refresh` | —; refresh cookie + CSRF header | 200 TokenResponse; rotate cookie | Cookie session | 401 `SESSION_EXPIRED`, `REFRESH_REUSED`; reuse revokes family |
| POST `/auth/logout` | —; refresh cookie + CSRF header | 204; revoke family and clear cookie | Cookie session | Valid CSRF required; already absent/revoked session returns 204 |
| GET `/auth/me` | — | 200 SessionView | Session | Common errors; inactive members retain account access but no company permissions |
| POST `/auth/forgot-password` | `{email:string}` | 202 Acknowledgement | Public | 400 malformed email; uniform result for existing/absent/disabled accounts |
| POST `/auth/reset-password` | `{token:string,newPassword:string}` | 204; revoke all sessions and clear cookie | Public token | 400 password; 400 `INVALID_TOKEN` for expired/used/invalid token |
| POST `/auth/change-password` | `{currentPassword:string,newPassword:string}` | 204; revoke all sessions and clear cookie | Session | 400 password; 400 `CURRENT_PASSWORD_INVALID`; new password must differ |
| POST `/auth/verify-email` | `{token:string}` | 204 | Public token; conditional feature | 400 `INVALID_TOKEN`; 409 `VERIFICATION_DISABLED` when feature disabled |
| POST `/auth/resend-verification` | `{email:string}` | 202 Acknowledgement | Public; conditional feature | 400 email; 409 `VERIFICATION_DISABLED`; otherwise generic result |
| POST `/auth/accept-invitation` | New account: `{token,firstName,lastName,password,termsAccepted:true,termsVersion}`; existing account: `{token}` with Bearer | 201 `{membership:MembershipContext,nextStep:"SIGN_IN"}`; Location `/companies/{companyId}/members/{id}` | Valid invitation; existing identity must authenticate | 400 `INVALID_TOKEN`; 409 `ACCOUNT_LOGIN_REQUIRED`, `MEMBERSHIP_EXISTS`, `INVITATION_CONFLICT`; token email must match identity |

Public registration yields no JWT; sign in next. COMPANY users see Create company after login. Unverified accounts cannot obtain a normal session when verification is enabled. An invitation proves access to its invited email; successful acceptance marks that email verified. Invitation creates a RECRUITER, never a CA/PA. Existing acceptance is allowed only for an enabled RECRUITER without any existing membership; it never changes a candidate/admin role. Reject expired, revoked, consumed, or wrong-email tokens generically. Client renders invitation acceptance using the registration entry flow; no separate workspace screen is required.

Use a Secure, HttpOnly, SameSite=Lax refresh cookie with path `/api/v1/auth`, absolute family expiry (default seven days), and atomic rotation. CSRF token comes from `/auth/csrf`; send credentials and the returned header for refresh/logout. Also apply this CSRF/origin protection to login and invitation acceptance to prevent session substitution; the frontend obtains it before those calls. Bootstrap config/CSRF reads do not require a JWT. On reload, obtain CSRF then perform one serialized refresh. On password change/reset return to sign in. Never return recovery/invitation tokens from production APIs. Private delivery is configured in the backend; operational delivery failures must not reveal account existence through recovery responses.

## 5. Candidate profile and professional editor

Vocabulary is entered as display names and normalized server-side to shared skill/language records. This avoids requiring a separate taxonomy management UI. Responses return canonical IDs and names; clients send names back when editing. Normalization is trimmed, case-insensitive exact identity, not AI-inferred equivalence.

Editable nested schemas:

```text
SkillInput = {name:string, proficiencyLevel:ProficiencyLevel|null, yearsOfExperience:number|null}
LanguageInput = {name:string, level:LanguageLevel}
ExperienceInput = {jobTitle:string, companyName:string, startDate:Month,
  endDate:Month|null, current:boolean, description:string|null}
EducationInput = {degree:string, fieldOfStudy:string|null, institution:string,
  level:EducationLevel|null, startDate:Month|null, endDate:Month|null}
CertificationInput = {name:string, issuer:string|null, issueDate:Date|null,
  expirationDate:Date|null, credentialUrl:string|null}
Location = {city:string|null, country:string}
ProfessionalInput = {headline:string|null, summary:string|null,
  totalExperienceYears:number|null, educationLevel:EducationLevel|null,
  skills:SkillInput[], experiences:ExperienceInput[], education:EducationInput[],
  certifications:CertificationInput[], languages:LanguageInput[]}
ProfileInput = ProfessionalInput + {firstName:string, lastName:string,
  city:string|null, country:string|null, phone:string|null,
  preferredJobTitles:string[], preferredLocations:Location[],
  preferredWorkModes:WorkMode[], preferredContractTypes:ContractType[],
  profileVisibility:Visibility}
ProfessionalView = ProfessionalInput with skills replaced by
  (SkillInput + {id:UUID, source:"MANUAL"|"AI_REVIEWED"|"AI"})[],
  languages replaced by (LanguageInput + {id:UUID})[],
  experiences/education/certifications each enriched with {id:UUID}
ReadinessView = {embedding:Readiness, matching:Readiness,
  reasonCode:string|null, updatedAt:Instant|null}
CandidateProfile = ProfileInput with professional fields from ProfessionalView,
  plus {id:UUID, userId:UUID, email:string, version:integer,
  primaryCvId:UUID|null, sourceAnalysisId:UUID|null,
  readiness:ReadinessView, updatedAt:Instant}
```

Nested entry IDs are read-only. PUT replaces each collection atomically; entries need not preserve IDs across replacement. Email is read-only in the profile. Editing first/last name updates the owning identity in the same use case. Contact/account changes never come from AI corrections. `source` is server-assigned. Profile starts private with empty professional/preferences collections and nullable unknown scalars.

| Method / endpoint | Request | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| GET `/candidates/me` | — | 200 CandidateProfile | C | Common errors |
| PUT `/candidates/me` | ProfileInput + `{version:integer}` | 200 CandidateProfile with new version/readiness | C | 400 nested limits, duplicate skills/languages, date order; 409 `VERSION_CONFLICT` |

Skill/language names are 1–100 characters. Degree, institution, certification, issuer, and employer names are at most 200. A city requires a country; a preferred location has at least a country. Empty preference arrays mean no preference, not exclusion. Saving canonical professional content marks affected scores stale; it does not wait for AI.

## 6. CVs, analysis, corrections, and download

```text
AnalysisSummary = {id:UUID, attempt:integer, status:AnalysisStatus,
  createdAt:Instant, startedAt:Instant|null, completedAt:Instant|null}
CvView = {id:UUID, version:integer, originalFilename:string, mimeType:string,
  sizeBytes:integer, uploadedAt:Instant, primary:boolean,
  deletionState:"ACTIVE"|"PENDING", latestAnalysis:AnalysisSummary,
  lastCompletedAnalysisId:UUID|null,
  capabilities:{canDownload:boolean, canSetPrimary:boolean,
    canReanalyze:boolean, canDelete:boolean, deleteBlockedReason:string|null}}
AnalysisView = AnalysisSummary + {cvId:UUID, result:ProfessionalInput|null,
  failure:{code:string,message:string,retryable:boolean}|null,
  importedProfileVersion:integer|null, readiness:ReadinessView}
AnalysisReview = {latest:AnalysisView, lastCompleted:AnalysisView|null,
  profileVersion:integer, sourceAnalysisId:UUID|null}
```

`result` contains suggested headline/summary, experience years, skills, education, experiences, certifications, and languages, mapped to the professional editor schema. Unavailable optional extracted values are null/empty arrays; never fabricated. Pending/processing/failed attempts have null result. `lastCompleted` preserves a previous successful analysis during a retry. `importedProfileVersion` is non-null only when that attempt initialized the empty canonical profile automatically. Raw text, raw AI JSON, storage filenames/paths, vectors, and provider secrets are absent.

| Method / endpoint | Request/query | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| GET `/cvs/upload-policy` | — | 200 `{maxBytes:integer,acceptedMimeTypes:string[],acceptedExtensions:string[]}` | C | Default 10485760 bytes, PDF/DOCX |
| GET `/cvs` | Page; `analysisStatus` repeated, `primary`; sort `uploadedAt` (default desc), `originalFilename` | 200 Page<CvView> | C | 400 filter/page; excludes deletion-pending records |
| POST `/cvs` | Multipart: one required `file`; no other fields | 201 CvView; Location `/cvs/{id}` | C | 400 `EMPTY_FILE`, `INVALID_DOCUMENT`; 413; 415; 429; 503 storage |
| GET `/cvs/{id}` | — | 200 CvView | C owner | 404 inaccessible/deleted; pending deletion remains pollable |
| PATCH `/cvs/{id}/primary` | `{primary:true,version:integer,profileVersion:integer}` | 200 `{cv:CvView,profileVersion:integer}` | C owner | 400 primary must be true; 409 `CV_DELETING`, version conflict |
| GET `/cvs/{id}/analysis` | Optional `analysisId:UUID` | 200 AnalysisReview; specified attempt becomes `latest` | C owner | 404 attempt not belonging to CV; 409 `CV_DELETING` |
| POST `/cvs/{id}/reanalyze` | `{version:integer}` | 202 AnalysisSummary; Location `/cvs/{id}/analysis?analysisId={analysisId}` | C owner | 409 `ANALYSIS_IN_PROGRESS`, `CV_DELETING`, version conflict |
| PUT `/cvs/{id}/analysis` | `{analysisId:UUID,profileVersion:integer,professional:ProfessionalInput}` | 200 CandidateProfile | C owner | 400 professional validation; 404 wrong attempt; 409 `ANALYSIS_NOT_COMPLETED`, `CV_DELETING`, version conflict |
| GET `/cvs/{id}/download` | R requires `applicationId:UUID`; PA requires `purpose:string` (1–500); C no context | 200 binary PDF/DOCX | C owner; R exact application CV; PA audited | 400 missing context/purpose; 404 no authorized relationship; 409 `CV_DELETING`; 503 storage unavailable |
| DELETE `/cvs/{id}` | `version` required | 202 `{id:UUID,deletionState:"PENDING"}`; Location `/cvs/{id}` | C owner only | 409 `CV_RETAINED_BY_APPLICATION`, version conflict; 404 absent/inaccessible |

Upload validates extension, detected MIME, signature/container, resource limits, and non-empty content; default accepted MIME values are `application/pdf` and `application/vnd.openxmlformats-officedocument.wordprocessingml.document`. Client-reported MIME is insufficient. File storage and metadata succeed before 201; latest analysis starts PENDING. New uploads are not automatically primary. Primary selection atomically clears any previous primary and changes no application or professional content.

Analysis status is polled with bounded backoff starting at three seconds; no fabricated percent complete. Stop at terminal state or navigation. Safe failure codes include `TEXT_EXTRACTION_FAILED`, `NO_EXTRACTABLE_TEXT`, `PROVIDER_UNAVAILABLE`, `PROVIDER_TIMEOUT`, `INVALID_AI_OUTPUT`, `PROCESSING_FAILED`. AI errors do not prevent submitting a stored CV. A completed extraction may coexist with pending/failed embeddings.

Saving corrections adopts that completed analysis as the canonical source and replaces only professional content, preserving personal information/preferences/visibility. A stale profileVersion returns 409 without applying partial edits. Reanalysis does not erase previous completed results or overwrite reviewed profile changes. Deleting a source CV preserves reviewed professional entries but detaches the analyzed source and invalidates affected matches until another analysis is adopted.

Delete acknowledges the durable pending state; the CV immediately becomes unusable and disappears from lists. GET returns PENDING until cleanup finishes, then 404. Retrying DELETE while pending returns the same 202 (authorization checked, stale version ignored for this already-achieved state). Retained application references block deletion in every application status.

Downloads use safe `Content-Disposition: attachment`, detected `Content-Type`, `Content-Length`, and `X-Content-Type-Options: nosniff`. A frontend viewer may fetch the authorized response into a temporary object URL, then revoke it. No public file URLs or tokens in query strings. A match alone never enables download. PA purpose is audit-only and never shown to candidates/recruiters.

## 7. Company setup, profile, and recruiter membership

```text
CompanyInput = {name:string, description:string|null, industry:string|null,
  website:string|null, city:string|null, country:string|null}
PublicCompany = CompanyInput + {id:UUID, logoUrl:string|null}
CompanyView = PublicCompany + {version:integer,verificationStatus:Verification,
  verificationReason:string|null,createdAt:Instant,updatedAt:Instant,
  capabilities:{canEdit:boolean,canManageMembers:boolean,canPublish:boolean}}
MemberView = {id:UUID,companyId:UUID,user:UserIdentity,
  role:"RECRUITER"|"COMPANY_ADMIN",active:boolean,version:integer,
  createdAt:Instant,canChangeActive:boolean}
InvitationView = {id:UUID,companyId:UUID,email:string,
  status:"PENDING"|"ACCEPTED"|"EXPIRED"|"REVOKED",expiresAt:Instant,createdAt:Instant}
```

Company logo is an optional read-only configured asset in this MVP; no logo-upload workflow is required by the inventory. A missing logo renders a fallback. Pending/rejected companies can edit their profile and draft jobs. Editing does not automatically change verification state.

| Method / endpoint | Request/query | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| POST `/companies` | CompanyInput | 201 CompanyView; Location `/companies/{id}` | Setup CA with no membership | 400 company fields; 409 `MEMBERSHIP_EXISTS`; creates company PENDING + active founder membership |
| GET `/companies/{id}` | — | 200 CompanyView for R; PublicCompany otherwise | Public only if VERIFIED; R own company in any state | 404 nonpublic company; PA uses admin route |
| PUT `/companies/{id}` | CompanyInput + `{version:integer}` | 200 CompanyView | CA | 400 fields; 409 version conflict |
| GET `/companies/{id}/members` | Page; `q` name/email, `active`, `role`; sort `createdAt` (default desc), `lastName` | 200 Page<MemberView> | CA | 400 filters |
| GET `/companies/{id}/members/{memberId}` | — | 200 MemberView | CA | 404 wrong company/member |
| POST `/companies/{id}/members` | `{email:string}` | 201 InvitationView; Location `/companies/{id}/invitations/{id}` | CA | 400 email; 409 `INVITATION_PENDING`, `MEMBERSHIP_EXISTS`, `INVITATION_CONFLICT` |
| PATCH `/companies/{id}/members/{memberId}` | `{active:boolean,version:integer}` | 200 MemberView | CA | 409 `LAST_COMPANY_ADMIN`, version conflict |
| GET `/companies/{id}/invitations` | Page; `q` email, `status`; sort `createdAt` (default desc), `expiresAt` | 200 Page<InvitationView> | CA | 400 filters |
| GET `/companies/{id}/invitations/{invitationId}` | — | 200 InvitationView | CA | 404 wrong company/invitation |

POST members initiates an invitation, not an active membership, preserving the architecture route. Pending invitations appear alongside the membership list in the existing management screen using the invitation collection. Resending while still pending returns conflict; after expiry a new invitation can be issued. No token is returned. Delivery acceptance must succeed before reporting creation; on uncertain failure the frontend checks invitation list before retrying. Existing memberships, including inactive ones, cannot move companies. Member activation never overrides a globally disabled user. Preserve at least one active enabled company administrator.

## 8. Job discovery, management, and favorites

```text
JobSkillInput = {name:string,required:boolean,weight:number}
JobLanguageInput = {name:string,minimumLevel:LanguageLevel,required:boolean}
JobInput = {title:string,description:string|null,city:string|null,country:string|null,
  workMode:WorkMode|null,contractType:ContractType|null,
  minimumExperienceYears:number|null,educationLevel:EducationLevel|null,
  applicationDeadline:Instant|null,skills:JobSkillInput[],languages:JobLanguageInput[]}
JobCard = {id:UUID,title:string,company:{id:UUID,name:string,logoUrl:string|null},
  city:string|null,country:string|null,workMode:WorkMode|null,
  contractType:ContractType|null,minimumExperienceYears:number|null,
  status:JobStatus,applicationDeadline:Instant|null,publishedAt:Instant|null,
  eligibility:{canApply:boolean,reasonCode:string|null},favorite:boolean|null}
JobDetail = JobCard + {description:string|null,educationLevel:EducationLevel|null,
  skills:(JobSkillInput + {id:UUID})[],languages:(JobLanguageInput + {id:UUID})[],
  currentApplication:{id:UUID,status:ApplicationStatus}|null}
ManagedJob = JobDetail + {version:integer,createdAt:Instant,updatedAt:Instant,
  createdByUserId:UUID,readiness:ReadinessView,applicationCount:integer,
  allowedActions:("EDIT"|"PUBLISH"|"CLOSE"|"ARCHIVE"|"VIEW_MATCHES")[]}
FavoriteView = {id:UUID,job:JobCard,savedAt:Instant,available:boolean}
```

`favorite` is null for non-candidates. `currentApplication` is the candidate's latest submission for this job (by submittedAt then ID), otherwise null; accepted/active submissions block another application. `canApply` is false for non-candidates and ineligible jobs; reason codes are `SIGN_IN_REQUIRED`, `CANDIDATE_REQUIRED`, `JOB_UNAVAILABLE`, `COMPANY_UNVERIFIED`, `DEADLINE_PASSED`, `APPLICATION_EXISTS`, or null. Selecting a stored CV is checked on submission, not hidden by the job search filter.

`JobFilters`: `q` searches title/description/company name; repeated `workMode`, `contractType`, `skill` (normalized name); `city`, `country`, `companyId`; `minExperience`, `maxExperience` filter the job's required years (null excluded when bounded); `educationLevel` repeated. Location equality is case-insensitive. Repeated skill values match ANY requested skill. Public results require VERIFIED company + PUBLISHED + future deadline.

| Method / endpoint | Request/query | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| GET `/jobs` | Page + JobFilters; sort `publishedAt` (default desc), `title`, `applicationDeadline` | 200 Page<JobCard> | Public | 400 filters/ranges |
| GET `/jobs/{id}` | — | 200 ManagedJob for R owner; JobDetail otherwise | Public if eligible; C retained favorite/application may read unavailable job; R own company | 404 inaccessible/draft; historical candidate reads omit management fields |
| GET `/companies/{id}/jobs` | Page; `q` title/description, repeated `status`, `workMode`, `contractType`; sort `createdAt` (default desc), `title`, `applicationDeadline`, `status` | 200 Page<ManagedJob> | R | 400 filters |
| POST `/jobs` | JobInput (company derived from membership) | 201 ManagedJob, DRAFT; Location `/jobs/{id}` | R | 400 draft fields; 403 active membership required |
| PUT `/jobs/{id}` | JobInput + `{version:integer}` | 200 ManagedJob | R | 400 fields; 409 `JOB_NOT_EDITABLE`, version conflict |
| POST `/jobs/{id}/publish` | `{version:integer}` | 200 ManagedJob | R, VERIFIED company | 400 missing publication fields/deadline; 409 `COMPANY_NOT_VERIFIED`, `INVALID_JOB_TRANSITION`, version conflict |
| POST `/jobs/{id}/close` | `{version:integer}` | 200 ManagedJob | R | 409 `INVALID_JOB_TRANSITION`, version conflict |
| DELETE `/jobs/{id}` | `version` required | 204; archive, retain history | R | 409 version conflict |
| GET `/favorites` | Page; `q` title/company, `available:boolean`; sort `savedAt` (default desc), `title` | 200 Page<FavoriteView> | C | 400 filters |
| POST `/jobs/{id}/favorite` | — | 204; create if absent | C, eligible public job | 409 `JOB_UNAVAILABLE`; repeat existing favorite returns 204 even if subsequently unavailable |
| DELETE `/jobs/{id}/favorite` | — | 204 including already absent | C | No existence disclosure for another user's data |

Drafts require a title; other scalar requirements may be null, arrays empty. Every supplied value still obeys limits and cross-field validation. Publishing requires description, work mode, contract type, future deadline, and country/city for ONSITE/HYBRID. Remote location is optional. Experience/education/skills/languages may be unspecified (no requirement). Supplied draft deadlines must be future on create/edit; reading an expired draft is allowed. Published edits enforce publication validation and trigger recalculation. CLOSED/ARCHIVED jobs cannot be edited.

Maximum 100 job skills and 30 languages. Skill weight is (0,100], up to two decimals; default form value 1. Required skill effective weight is `2*weight`, optional is `weight`; every required effective weight must exceed every optional effective weight. Duplicate normalized requirements are invalid. Never accept a client-supplied total score or company ownership.

Lifecycle: DRAFT → PUBLISHED → CLOSED → ARCHIVED; DRAFT/PUBLISHED may also archive. No reopen. Repeated archive of an already archived authorized job returns 204. Create-and-publish is two calls; failed publish preserves the saved draft. Favorites retain an unavailable job card, show `available:false`, and disable applying. A former favorite alone does not expose draft jobs that were never public. Sort null values last for all nullable sortable fields.

## 9. Recommendations, ranking, and explanations

```text
ScoreComponent = {applicable:boolean,score:number|null,effectiveWeight:number,evidence:string}
MatchScore = {id:UUID,totalScore:number,
  components:{skills:ScoreComponent,experience:ScoreComponent,education:ScoreComponent,
    locationAndWorkMode:ScoreComponent,language:ScoreComponent,semantic:ScoreComponent},
  matchedSkills:{id:UUID,name:string}[],missingRequiredSkills:{id:UUID,name:string}[],
  missingOptionalSkills:{id:UUID,name:string}[],explanation:string,
  calculatedAt:Instant,stale:boolean,sourceCvId:UUID,sourceAnalysisId:UUID,
  profileRevision:integer,jobRevision:integer,scoringVersion:string}
MatchAvailability = {state:Readiness,reasonCode:string|null,score:MatchScore|null}
Recommendation = {id:UUID,job:JobCard,match:MatchAvailability}
ProfessionalDiscovery = {id:UUID,displayName:string,city:string|null,country:string|null,
  professional:ProfessionalView}
CandidateMatchCard = {id:UUID,candidate:{id:UUID,displayName:string,headline:string|null,
  city:string|null,country:string|null,totalExperienceYears:number|null,
  educationLevel:EducationLevel|null},match:MatchAvailability,
  latestApplication:{id:UUID,status:ApplicationStatus}|null}
CandidateMatchDetail = {candidate:ProfessionalDiscovery,match:MatchAvailability,
  latestApplication:{id:UUID,status:ApplicationStatus}|null,
  cvAccess:{canDownload:boolean,cvId:UUID|null,applicationId:UUID|null}}
Ranking<T> = Page<T> + {readiness:ReadinessView,eligibleCount:integer,scoredCount:integer,
  staleCount:integer,unscoredCount:integer,asOf:Instant}
```

Ranking IDs are stable pair/result IDs, not row numbers. Discovery includes only structured professional data, no email/phone/account settings/raw CV. Source IDs are provenance, not download permission. If an application authorizes a different CV from the analyzed source, `cvAccess` refers to the exact submitted CV, and the UI labels that distinction.

| Method / endpoint | Request/query | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| GET `/candidates/me/recommendations` | Page + JobFilters + `minScore` 0–100; sort `totalScore` (default desc), `publishedAt`, `title` | 200 Ranking<Recommendation> | C, including PRIVATE profile | 400 filters; no analyzed source returns empty items with NOT_READY |
| GET `/candidates/me/matches/{jobId}` | — | 200 MatchAvailability | C; job accessible as in job detail | 404 inaccessible job; no match is 200 with null score, not 404 |
| GET `/jobs/{id}/candidate-matches` | Page; `minScore`, `city`, `country`, `minExperience`, `maxExperience`, repeated `educationLevel`, repeated `applicationStatus` (ApplicationStatus or `NONE`); sort `totalScore` (default desc), `totalExperienceYears`, `displayName` | 200 Ranking<CandidateMatchCard> | R, own eligible published job, VERIFIED company | 400 ranges; 409 `JOB_NOT_ELIGIBLE`, `COMPANY_NOT_VERIFIED` |
| GET `/jobs/{id}/candidate-matches/{candidateId}` | — | 200 CandidateMatchDetail | R, same eligibility + enabled DISCOVERABLE candidate with current analyzed source | 404 candidate no longer discoverable; 409 job/company eligibility |

Score components follow architecture section 12: 45% skills, 20% experience, 10% education, 10% location/work mode, 5% languages, 10% semantic. Return effective weights after documented redistribution; inapplicable components have null score and zero weight. Values round to two decimals; do not recompute totals in the browser. Unknown candidate data for an explicit requirement is a scored zero with evidence. Optional languages do not count as required minimums.

`state=READY` requires a current score. Pending/processing/failed work may return a previous score only with `stale:true`; without a previous score it is null. `NOT_READY` reasons include `NO_ANALYZED_PROFILE` and `RESOURCE_INELIGIBLE`; other reasons include `EMBEDDING_PENDING`, `EMBEDDING_FAILED`, `RECALCULATING`. No fabricated zero score for missing AI output.

Rankings list only pairs with a stored score, including explicitly stale ones, and order/filter by that displayed stored score. `totalElements` counts those rows after all filters including minScore; it does not imply all eligible pairs have finished. Summary counts apply after non-score filters: `eligibleCount=scoredCount+unscoredCount`, `staleCount<=scoredCount`. Counts and page contents share an asOf snapshot. Unscored eligible pairs appear in counts, not as zero-ranked candidates/jobs. Poll while readiness is pending/processing; failed readiness enables retry of reads later, with no provider call in GET.

Application-status filtering uses the latest application for this candidate/job, including terminal states; `NONE` means no submission ever. Query access/visibility is reapplied even for stale results. Changing primary CV does not change match provenance. Ineligible jobs can still have a historical match on an authorized candidate detail, marked stale with RESOURCE_INELIGIBLE; they never appear in recommendations.

## 10. Applications, history, and private notes

```text
ApplicationCard = {id:UUID,version:integer,job:{id:UUID,title:string,
  company:{id:UUID,name:string}},currentStatus:ApplicationStatus,
  submittedAt:Instant,updatedAt:Instant}
RecruiterApplicationCard = ApplicationCard + {candidate:{id:UUID,displayName:string}}
HistoryEntry = {id:UUID,fromStatus:ApplicationStatus|null,toStatus:ApplicationStatus,
  actor:{displayName:string,role:Role},note:string|null,changedAt:Instant}
SubmittedCv = {id:UUID,originalFilename:string,mimeType:string,sizeBytes:integer}
CandidateApplication = ApplicationCard + {coverLetter:string|null,cv:SubmittedCv,
  canWithdraw:boolean}
RecruiterApplication = RecruiterApplicationCard + {coverLetter:string|null,
  cv:SubmittedCv,candidateProfile:ProfessionalDiscovery,
  allowedStatusTransitions:ApplicationStatus[],canScheduleInterview:boolean}
NoteView = {id:UUID,version:integer,author:{id:UUID,displayName:string},
  content:string,createdAt:Instant,updatedAt:Instant,canEdit:boolean}
```

Application profile is the current professional profile, not a falsely immutable snapshot; label the selected CV as the original submission. Private visibility does not block a company's application relationship. No phone/email is added to that DTO; the deliberately submitted CV may itself contain contact information. CandidateApplication is a separate schema with no notes, note counts, note authors, or private data.

| Method / endpoint | Request/query | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| POST `/jobs/{id}/applications` | `{cvId:UUID,coverLetter:string\|null}` | 201 CandidateApplication; Location `/applications/{id}` | C | 400 cover letter; 404 foreign CV; 409 `JOB_UNAVAILABLE`, `COMPANY_NOT_VERIFIED`, `DEADLINE_PASSED`, `CV_DELETING`, `DUPLICATE_APPLICATION` |
| GET `/candidates/me/applications` | Page; repeated `status`, `jobId`, `q` title/company; sort `submittedAt` (default desc), `updatedAt`, `currentStatus` | 200 Page<ApplicationCard> | C | 400 filters |
| GET `/companies/{id}/applications` | Page; repeated `status`, `jobId`, `q` candidate name/job title; sort `submittedAt` (default desc), `updatedAt`, `currentStatus` | 200 Page<RecruiterApplicationCard> | R | 400 filters; foreign job filters produce no rows, never foreign data |
| GET `/applications/{id}` | — | 200 CandidateApplication for C; RecruiterApplication for R | C owner or R | 404 inaccessible |
| GET `/applications/{id}/history` | Page; sort `changedAt` (default asc) | 200 Page<HistoryEntry> | C owner or R | 400 page/sort; notes here are candidate-safe |
| PATCH `/applications/{id}/status` | `{status:ApplicationStatus,note:string\|null,version:integer}` | 200 RecruiterApplication | R | 400 note max 1000; 409 `INVALID_APPLICATION_TRANSITION`, version conflict |
| POST `/applications/{id}/withdraw` | `{version:integer}` | 200 CandidateApplication | C owner | 409 `INVALID_APPLICATION_TRANSITION`, version conflict |
| GET `/applications/{id}/notes` | Page; sort `createdAt` (default desc), `updatedAt` | 200 Page<NoteView> | R only | 403 candidate/PA role; 404 cross-company |
| POST `/applications/{id}/notes` | `{content:string}` | 201 NoteView; Location `/applications/{id}/notes/{noteId}` | R | 400 nonblank/length |
| GET `/applications/{id}/notes/{noteId}` | — | 200 NoteView | R | 404 wrong parent/company |
| PUT `/applications/{id}/notes/{noteId}` | `{content:string,version:integer}` | 200 NoteView | Note author in R, or CA | 400 content; 403 not author/admin; 409 version conflict |

Status transitions:

| Current | Recruiter may set via status route | Candidate |
|---|---|---|
| SUBMITTED | UNDER_REVIEW, REJECTED | Withdraw |
| UNDER_REVIEW | SHORTLISTED, REJECTED | Withdraw |
| SHORTLISTED | ACCEPTED, REJECTED; INTERVIEW only via scheduling | Withdraw |
| INTERVIEW | ACCEPTED, REJECTED | Withdraw |
| ACCEPTED, REJECTED, WITHDRAWN | None | None |

Application creation stores the exact owned, available CV; AI completion is not required. Initial history has null fromStatus. Active and ACCEPTED submissions block duplicates; REJECTED/WITHDRAWN permit a new application if job/company/deadline remain eligible. On uncertain submission response, query the candidate list with jobId before retrying. Status/history/required notifications commit together. Recruiter notes remain private even if history is downloaded or dashboard data is assembled. Verification loss prevents new submissions/discovery but not access to existing applications by active company members.

## 11. Interviews and invitations

```text
InterviewInput = {scheduledAt:Instant,timeZone:string,mode:InterviewMode,
  locationOrUrl:string,instructions:string|null}
InterviewView = InterviewInput + {id:UUID,version:integer,applicationId:UUID,
  job:{id:UUID,title:string},company:{id:UUID,name:string},
  candidate:{id:UUID,displayName:string},candidateResponse:CandidateResponse,
  createdAt:Instant,updatedAt:Instant,canRespond:boolean,canEdit:boolean}
```

| Method / endpoint | Request/query | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| POST `/applications/{id}/interviews` | InterviewInput + `{applicationVersion:integer}` | 201 InterviewView; Location `/interviews/{id}` | R | 400 schedule validation; 409 `APPLICATION_NOT_SCHEDULABLE`, version conflict |
| GET `/interviews` | Page; `applicationId`, `jobId`, repeated `response`, `from`, `to`; sort `scheduledAt` (default asc), `createdAt` | 200 Page<InterviewView> | C own invitations; R own company | 400 filters; no arbitrary candidate/company ID accepted |
| GET `/interviews/{id}` | — | 200 InterviewView | C owner or R | 404 inaccessible |
| PUT `/interviews/{id}` | InterviewInput + `{version:integer}` | 200 InterviewView | R | 400 schedule; 409 `APPLICATION_TERMINAL`, `INTERVIEW_STARTED`, version conflict |
| PATCH `/interviews/{id}/response` | `{response:"ACCEPTED"\|"DECLINED",version:integer}` | 200 InterviewView | C owner | 400 enum; 409 `RESPONSE_ALREADY_RECORDED`, `INTERVIEW_STARTED`, `APPLICATION_TERMINAL`, version conflict |

Scheduling accepts SHORTLISTED/INTERVIEW applications; first schedule transitions SHORTLISTED to INTERVIEW atomically. Multiple interview records are permitted; no cancellation/deletion workflow is introduced. `scheduledAt` must be future at creation and edit. It must contain an explicit UTC offset; `timeZone` must be a valid IANA identifier consistent with that offset at the instant. Reject nonexistent local times/offset mismatches; ambiguous daylight-saving times must be resolved by the explicit offset. Responses return scheduledAt in UTC plus original timeZone for rendering; editing should construct the local zoned time again.

ONSITE requires a nonblank address, VIDEO a safe HTTP(S) meeting URL, PHONE a nonblank dial-in number or call instructions in locationOrUrl. Address/phone instructions at most 500; URLs use common URL limit. A change of time, zone, mode, or location/link resets response to PENDING; instruction-only changes preserve response. Both notify the candidate. Scheduling/responding is forbidden after a terminal application state. Pending response changes once to ACCEPTED/DECLINED before start. A same-response retry returns 200 without duplicate events when its version is current, or when the last mutation was that exact response from the supplied version (current version is then supplied version + 1). Any intervening edit prevents this exception. Recheck application/time eligibility even on retries. A version mismatch after rescheduling returns 409 even if response text matches, so an old acceptance cannot accept a new slot. Decline does not reject/withdraw the application. Historical interviews remain readable.

## 12. Notifications and shared navigation

`NotificationView = {id:UUID,type:NotificationType,title:string,message:string,relatedEntityType:"APPLICATION"|"INTERVIEW"|"JOB",relatedEntityId:UUID,read:boolean,createdAt:Instant}`.

| Method / endpoint | Request/query | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| GET `/notifications` | Page; `read`, repeated `type`; sort `createdAt` (default desc) | 200 Page<NotificationView> + `{unreadCount:integer}` | Session recipient only | 400 filters |
| PATCH `/notifications/{id}/read` | `{read:boolean}` | 200 NotificationView | Session recipient only | 404 inaccessible; setter is idempotent |
| PATCH `/notifications/read-all` | `{read:true,through:Instant}` | 200 `{updatedCount:integer,unreadCount:integer}` | Session recipient only | 400 read must be true, through cannot be future |

`unreadCount` is recipient-wide, independent of list filters. For read-all, use the latest loaded notification's createdAt; all recipient notifications at/before that instant become read, including unloaded pages. Later notifications remain unread. With an empty list there is nothing to mark. Target type/ID determines role-appropriate frontend navigation, not an arbitrary server-provided URL. Opening a notification does not implicitly mark it read; send the PATCH. A removed/inaccessible target produces safe 404 without disclosing data. No separate notification settings or delivery APIs are needed.

## 13. Dashboards

All counts are integers computed within the caller's scope. Dashboard previews have an explicit fixed maximum of five records, newest first except interviews (soonest first) and recommendations (highest score first); they are bounded summaries, not pageable collections. Full lists use their respective endpoints. `asOf` is the aggregation timestamp; separate module reads may finish moments apart and the DTO is not a historical reporting snapshot.

```text
CandidateDashboard = {asOf:Instant,
  profile:{version:integer,missingSections:("BASICS"|"PROFESSIONAL"|"PREFERENCES")[]},
  cvs:{total:integer,primaryCvId:UUID|null,pending:integer,processing:integer,
    completed:integer,failed:integer,latest:CvView|null},
  recommendations:{readiness:ReadinessView,scoredCount:integer,top:Recommendation[]},
  applications:{total:integer,byStatus:map<ApplicationStatus,integer>,recent:ApplicationCard[]},
  interviews:{upcomingCount:integer,upcoming:InterviewView[]},unreadNotificationCount:integer}
CompanyDashboard = {asOf:Instant,company:{id:UUID,name:string,verificationStatus:Verification},
  jobs:{total:integer,byStatus:map<JobStatus,integer>,recent:ManagedJob[]},
  applications:{total:integer,newCount:integer,byStatus:map<ApplicationStatus,integer>,
    recent:RecruiterApplicationCard[]},
  interviews:{upcomingCount:integer,upcoming:InterviewView[]},unreadNotificationCount:integer}
AdminDashboard = {asOf:Instant,users:{total:integer,enabled:integer,disabled:integer,
    byRole:map<Role,integer>},companies:{total:integer,byVerification:map<Verification,integer>},
  jobs:{total:integer,byStatus:map<JobStatus,integer>},
  applications:{total:integer,byStatus:map<ApplicationStatus,integer>},
  unreadNotificationCount:integer}
```

Maps include every enum key with zero when absent. Candidate profile missingSections is a readiness hint: BASICS lacks country/city; PROFESSIONAL lacks headline or any skill/experience; PREFERENCES has no preferred title/mode/contract. It never becomes a hidden application prerequisite. CV status counts use each active document's latest attempt. New company applications means current SUBMITTED, not a per-recruiter unread state. Upcoming interviews start after asOf, have nonterminal applications, and are not declined. Counts reflect these predicates consistently.

| Method / endpoint | Request | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| GET `/candidates/me/dashboard` | — | 200 CandidateDashboard | C | Common errors; AI outage appears as readiness, not whole-page 503 |
| GET `/companies/{id}/dashboard` | — | 200 CompanyDashboard | R | 404 wrong company; setup user uses auth/me and Create company |
| GET `/admin/dashboard` | — | 200 AdminDashboard | PA | Common errors |

## 14. Platform administration

```text
AdminUser = UserIdentity + {createdAt:Instant,updatedAt:Instant,
  membership:{id:UUID,companyId:UUID,companyName:string,active:boolean}|null,
  canChangeEnabled:boolean}
AdminCompany = PublicCompany + {version:integer,verificationStatus:Verification,
  verificationReason:string|null,verifiedAt:Instant|null,createdAt:Instant,updatedAt:Instant,
  memberCount:integer,jobCount:integer,allowedDecisions:("VERIFIED"|"REJECTED")[]}
AdminJob = JobDetail + {version:integer,createdAt:Instant,updatedAt:Instant,
  companyVerification:Verification,
  moderation:{lastAction:"CLOSE"|"ARCHIVE"|null,reason:string|null,actedAt:Instant|null},
  allowedActions:("CLOSE"|"ARCHIVE")[]}
```

For AdminJob, candidate-only favorite/currentApplication are null and canApply false. Admin projections exclude credentials, session hashes, recovery secrets, private notes, raw analyses, and candidate files. Company verification reasons are visible to company admins; job moderation reasons stay in administrative views in this MVP.

| Method / endpoint | Request/query | Success | Access | Specific validation/errors |
|---|---|---|---|---|
| GET `/admin/users` | Page; `q` name/email, repeated `role`, `enabled`; sort `createdAt` (default desc), `lastName`, `email` | 200 Page<AdminUser> | PA | 400 filters |
| GET `/admin/users/{id}` | — | 200 AdminUser | PA | 404 missing |
| PATCH `/admin/users/{id}/enabled` | `{enabled:boolean,reason:string,version:integer}` | 200 AdminUser | PA | 400 reason 1–1000; 409 `SELF_DISABLE_FORBIDDEN`, `LAST_PLATFORM_ADMIN`, `LAST_COMPANY_ADMIN`, version conflict |
| GET `/admin/companies` | Page; `q` name/industry, repeated `verificationStatus`; sort `createdAt` (default desc), `name` | 200 Page<AdminCompany> | PA | 400 filters |
| GET `/admin/companies/{id}` | — | 200 AdminCompany | PA | 404 missing |
| PATCH `/admin/companies/{id}/verification` | `{status:"VERIFIED"\|"REJECTED",reason:string\|null,version:integer}` | 200 AdminCompany | PA | 400 reason required on rejection, max 1000; 409 version conflict |
| GET `/admin/jobs` | Page; `q` title/company, repeated `status`, `companyId`, repeated `verificationStatus`; sort `createdAt` (default desc), `title`, `status` | 200 Page<AdminJob> | PA | 400 filters |
| GET `/admin/jobs/{id}` | — | 200 AdminJob | PA | 404 missing |
| POST `/admin/jobs/{id}/close` | `{reason:string,version:integer}` | 200 AdminJob | PA | 400 reason 1–1000; 409 `INVALID_JOB_TRANSITION`, version conflict |
| POST `/admin/jobs/{id}/archive` | `{reason:string,version:integer}` | 200 AdminJob | PA | 400 reason 1–1000; 409 `INVALID_JOB_TRANSITION`, version conflict |

Verification decisions may change PENDING/REJECTED to VERIFIED and PENDING/VERIFIED to REJECTED; repeat same value with current version returns unchanged 200. No API resets to PENDING. Rejection immediately removes company jobs from discovery/new applications without deleting existing records. Admin close requires PUBLISHED; archive accepts DRAFT/PUBLISHED/CLOSED. No hard-delete, role editing, account creation, or impersonation route is introduced. Disable revokes sessions; re-enable does not restore old sessions. Protect self/last-admin lockout and audit decisions, moderation, and file access.

## 15. Screen-to-contract coverage

Every inventory screen is mapped below. Child controls (dialogs, retries, empty/loading/error states) use these same contracts. Company admins reuse recruiter APIs subject to CA-only mutations; responsive layout and keyboard behavior need no separate API.

| Inventory screen | Contract operations |
|---|---|
| Sign in | GET auth/config, auth/csrf; POST auth/login; GET auth/me |
| Register | GET auth/config; POST auth/register or auth/accept-invitation |
| Account verification | POST auth/verify-email, auth/resend-verification |
| Forgot password | POST auth/forgot-password |
| Reset password | POST auth/reset-password |
| Notifications | GET notifications; PATCH notification read/read-all; authorized target GET |
| Account settings | GET auth/me; POST auth/change-password, auth/logout |
| Candidate dashboard | GET candidates/me/dashboard |
| Candidate profile | GET candidates/me |
| Edit candidate profile | GET/PUT candidates/me |
| CVs | GET cvs; PATCH primary; DELETE CV |
| Upload CV | GET cvs/upload-policy; POST cvs |
| CV detail | GET CV/analysis; GET download; PATCH primary; POST reanalyze; DELETE CV |
| CV analysis review | GET/PUT CV analysis; POST reanalyze; GET candidates/me for merge/version |
| Job search | GET jobs; POST/DELETE favorite |
| Recommended jobs | GET candidates/me/recommendations; POST/DELETE favorite |
| Job detail and match explanation | GET job, candidates/me/matches/{jobId}; GET company; POST/DELETE favorite |
| Favorites | GET favorites; DELETE favorite |
| Submit application | GET job, cvs; POST job applications |
| Applications | GET candidates/me/applications |
| Candidate application detail | GET application/history; GET interviews by applicationId; GET CV download; POST withdraw |
| Interview invitations | GET interviews |
| Candidate interview detail | GET interview; PATCH response |
| Recruiter dashboard | GET company dashboard; GET auth/me for setup gate |
| Company profile | GET company |
| Create company | POST companies |
| Edit company profile | GET/PUT company |
| Jobs | GET company jobs |
| Create job | POST jobs; POST publish after creation |
| Recruiter job detail | GET job; POST publish/close; DELETE job archive |
| Edit job | GET/PUT job |
| Candidate matches | GET job candidate-matches |
| Candidate match detail | GET candidate-match detail; conditional GET submitted CV download |
| Application pipeline | GET company applications |
| Recruiter application detail | GET application/history/notes; PATCH status; POST/PUT notes; GET submitted CV download; GET interviews |
| Schedule interview | POST application interviews |
| Interviews | GET interviews |
| Recruiter interview detail | GET/PUT interview |
| Recruiter management | GET company members/invitations; PATCH member |
| Invite recruiter | POST company members |
| Recruiter membership detail | GET/PATCH member |
| Admin dashboard | GET admin/dashboard |
| User management | GET admin/users; PATCH enabled |
| Admin user detail | GET admin user; PATCH enabled |
| Company verification | GET admin/companies |
| Admin company detail | GET admin company; PATCH verification |
| Job moderation | GET admin/jobs; POST close/archive |
| Admin job detail | GET admin job; POST close/archive |

Implementation acceptance should check each route/schema against this contract, including all role projections, cross-company substitution, CSRF/refresh expiry, field errors, version conflicts, file retention, analysis retries, stale rankings, pagination/count consistency, and lifecycle transitions. Future OpenAPI should describe these exact DTOs and security rules. This document itself adds no backend, database, real authentication, or business-logic implementation.
