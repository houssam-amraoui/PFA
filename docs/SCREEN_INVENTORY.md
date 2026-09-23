# RecruitAI Screen Inventory

This inventory defines the MVP screen hierarchy from `docs/PRD.md`. It describes information architecture and navigation only; it does not prescribe visual layouts or implementation.

## Hierarchy key

- **L0 — Entry:** unauthenticated entry point.
- **L1 — Primary:** top-level destination in role navigation.
- **L2 — Secondary:** list, detail, or editor reached from a primary destination.
- **L3 — Task:** focused child flow reached from a secondary screen.
- **Conditional:** shown only when the related feature or account state applies.

## Shared and unauthenticated

### Authentication module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L0 | Sign in | Authenticate an existing user and route them to the workspace for their role. | None | Enter credentials; sign in; start password recovery | Role dashboard; Register; Forgot password |
| L0 | Register | Create a candidate or company-user account using the supported registration path. | Sign in | Enter account details; accept required terms; submit registration | Sign in; account verification when enabled; appropriate profile/company setup |
| L0, Conditional | Account verification | Confirm a newly registered account when email verification is enabled. | Register | Confirm account; resend verification | Sign in |
| L0 | Forgot password | Request a password-reset instruction for an account. | Sign in | Enter email; submit request | Sign in; Reset password through issued link |
| L0 | Reset password | Set a new password using a valid reset token. | Forgot password | Enter and confirm password; save | Sign in |

### Account and notifications module

These authenticated screens are shared structurally across roles, while content and authorized navigation targets vary by role.

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Notifications | Review in-app events such as application changes, submissions, and interview invitations. | Role dashboard | Open notification; mark one or all as read | Related application; related interview; related job; role dashboard |
| L2 | Account settings | Manage the signed-in user's account and security details. | Account menu | Change password; sign out | Role dashboard; Sign in after logout |

## Candidate

### Dashboard module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Candidate dashboard | Summarize profile readiness, CV analysis, recommendations, applications, interviews, and notifications. | Sign in | Continue profile; upload CV; explore recommendations; review application updates | Profile; CVs; Recommended jobs; Applications; Interviews; Notifications |

### Candidate profile module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Candidate profile | Review personal details, professional data, preferences, and profile visibility. | Candidate dashboard | Review profile; begin editing | Edit candidate profile; Candidate dashboard |
| L2 | Edit candidate profile | Create or update personal information, skills, experience, education, certifications, languages, and job preferences. | Candidate profile | Add, edit, or remove professional entries; save changes; cancel | Candidate profile; Recommended jobs after saved changes |

### CV and AI analysis module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | CVs | List uploaded CV versions with primary designation and analysis status. | Candidate dashboard | Upload CV; open CV; set primary; delete eligible CV | Upload CV; CV detail; Candidate dashboard |
| L2 | Upload CV | Validate and upload a PDF or DOCX file for asynchronous analysis. | CVs | Select file; upload; cancel | CV detail/analysis progress; CVs |
| L2 | CV detail | Show file metadata, primary status, analysis status, and authorized file actions. | CVs | Download; set as primary; reanalyze; delete when allowed | CV analysis review; CVs |
| L3 | CV analysis review | Present extracted professional data for candidate review and correction, including processing or failure states. | CV detail | Review extraction; correct data; save corrections; retry failed analysis | Candidate profile; CV detail; Recommended jobs after completion |

### Job discovery and matching module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Job search | Browse active jobs with search, filtering, sorting, and pagination. | Candidate dashboard | Search; filter; sort; clear filters; open job; favorite/unfavorite | Job detail; Favorites; Candidate dashboard |
| L1 | Recommended jobs | Show eligible jobs ranked by stored match score. | Candidate dashboard | Filter or sort results; open match; favorite/unfavorite | Job detail and match explanation; Favorites; Candidate dashboard |
| L2 | Job detail and match explanation | Explain job requirements, component scores, matched skills, missing skills, and total score when a match exists. | Job search or Recommended jobs | Favorite/unfavorite; start application; return to results | Submit application; Company detail if exposed; Job search; Recommended jobs |
| L1 | Favorites | List jobs saved by the candidate. | Candidate dashboard | Open job; remove favorite; start application | Job detail and match explanation; Submit application; Candidate dashboard |

### Applications module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L3 | Submit application | Apply to a job using a selected CV and optional cover letter. | Job detail and match explanation | Select CV; enter cover letter; submit; cancel | Candidate application detail after submission; Job detail and match explanation |
| L1 | Applications | Track all candidate applications and their current statuses. | Candidate dashboard | Filter; sort; open application | Candidate application detail; Candidate dashboard |
| L2 | Candidate application detail | Show job, selected CV, current status, and status history; permit withdrawal only when valid. | Applications | View status history; open job; download owned CV; withdraw when allowed | Job detail and match explanation; CV detail; Interview detail; Applications |

### Interviews module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Interview invitations | List scheduled interviews and candidate response states. | Candidate dashboard | Open invitation; filter by response or date | Candidate interview detail; Candidate dashboard |
| L2 | Candidate interview detail | Show interview date/time, time zone, mode, location or link, instructions, and related application. | Interview invitations or notification | Accept; decline; open related application | Candidate application detail; Interview invitations |

## Recruiter

Recruiter access is limited to the user's company and authorized resources. Company-management actions appear only when the recruiter's membership permits them.

### Dashboard module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Recruiter dashboard | Summarize company jobs, new applications, pipeline activity, interviews, and notifications. | Sign in | Create job; review applications; open jobs; review notifications | Jobs; Create job; Application pipeline; Interviews; Notifications; Company profile |

### Company module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Company profile | Review the recruiter's company information and verification state. | Recruiter dashboard | Review details; edit when authorized | Edit company profile; Recruiter dashboard |
| L2, Conditional | Create company | Create the company record required for recruiter operations when none exists. | Recruiter dashboard or registration completion | Enter company details; submit | Company profile; Recruiter dashboard |
| L2, Conditional | Edit company profile | Update company information when the user is authorized. | Company profile | Edit details; save; cancel | Company profile |

### Job management and matching module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Jobs | List company jobs across draft, published, closed, and archived states. | Recruiter dashboard | Search; filter; sort; create job; open job | Create job; Recruiter job detail; Recruiter dashboard |
| L2 | Create job | Create a job draft with requirements, skills, location, work mode, contract, languages, and deadline. | Jobs | Enter details; save draft; publish when valid; cancel | Recruiter job detail; Jobs |
| L2 | Recruiter job detail | Review a company job, its status, requirements, activity, and available management actions. | Jobs | Edit; publish; close; archive; view matches; view applications | Edit job; Candidate matches; Application pipeline filtered to job; Jobs |
| L3 | Edit job | Update an authorized company job while preserving status rules. | Recruiter job detail | Edit details; save; cancel | Recruiter job detail |
| L2 | Candidate matches | Show candidates ranked for a published job with score and eligibility filters. | Recruiter job detail | Filter by score, location, experience, education, or application status; open candidate match | Candidate match detail; Recruiter job detail |
| L3 | Candidate match detail | Explain a candidate's structured profile, total and component scores, matched and missing requirements, and authorized CV access. | Candidate matches | Review match; view/download authorized CV; open associated application | Recruiter application detail when present; Candidate matches; Recruiter job detail |

### Application pipeline module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Application pipeline | Review and filter applications to the company's jobs by job and status. | Recruiter dashboard | Search; filter; sort; open application | Recruiter application detail; Recruiter job detail; Recruiter dashboard |
| L2 | Recruiter application detail | Review the candidate, selected CV, status history, and private recruiter notes for an authorized application. | Application pipeline | View/download CV; update valid status; add/edit private notes; schedule interview | Candidate match detail; Schedule interview; Recruiter interview detail; Recruiter job detail; Application pipeline |
| L3 | Schedule interview | Create an interview for an eligible application with time, time zone, mode, location/link, and instructions. | Recruiter application detail | Enter interview details; schedule; cancel | Recruiter interview detail; Recruiter application detail |

### Interviews module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Interviews | List company interviews, schedules, and candidate responses. | Recruiter dashboard | Filter by job, date, or response; open interview | Recruiter interview detail; Recruiter dashboard |
| L2 | Recruiter interview detail | Show interview logistics, candidate response, related application, and authorized management actions. | Interviews or Recruiter application detail | Review response; update interview details when permitted; open application | Recruiter application detail; Interviews |

## Company administrator

Company administrators inherit all recruiter screens and actions for their company, plus membership management below.

### Company membership module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Recruiter management | List recruiters belonging to the company and show membership status. | Company profile or Recruiter dashboard | Search members; invite recruiter; open membership; activate/deactivate | Invite recruiter; Recruiter membership detail; Company profile |
| L2 | Invite recruiter | Invite a recruiter to join the company. | Recruiter management | Enter invitee details; send invitation; cancel | Recruiter management |
| L2 | Recruiter membership detail | Review a company membership and manage its active state. | Recruiter management | Activate or deactivate membership; return to list | Recruiter management |

## Platform administrator

### Dashboard module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Admin dashboard | Show basic platform counts for users, companies, jobs, and applications. | Sign in | Open management areas; review notifications | User management; Company verification; Job moderation; Notifications |

### User administration module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | User management | Search, filter, and review platform users and account state. | Admin dashboard | Search; filter; open user; enable/disable account | Admin user detail; Admin dashboard |
| L2 | Admin user detail | Review a user's identity, role, status, and relevant administrative context. | User management | Enable or disable account; return to list | User management; related company detail when applicable |

### Company administration module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Company verification | Search and filter companies by verification state. | Admin dashboard | Open company; filter by status | Admin company detail; Admin dashboard |
| L2 | Admin company detail | Review company data and decide its verification state. | Company verification | Verify; reject; return to list | Company verification; related jobs in Job moderation |

### Job administration module

| Hierarchy | Screen name | Purpose | Parent screen | Main actions | Navigation targets |
|---|---|---|---|---|---|
| L1 | Job moderation | Search and review jobs requiring platform oversight. | Admin dashboard | Search; filter; open job; moderate authorized content | Admin job detail; Admin dashboard |
| L2 | Admin job detail | Review job content, company context, and moderation state. | Job moderation | Apply permitted moderation action; open company; return to list | Admin company detail; Job moderation |

## Cross-role hierarchy summary

```text
Unauthenticated
├── Sign in
│   └── Forgot password
│       └── Reset password
└── Register
    └── Account verification (conditional)

Candidate
├── Dashboard
├── Profile
│   └── Edit profile
├── CVs
│   ├── Upload CV
│   └── CV detail
│       └── Analysis review
├── Job search / Recommended jobs / Favorites
│   └── Job detail and match explanation
│       └── Submit application
├── Applications
│   └── Application detail
├── Interview invitations
│   └── Interview detail
└── Notifications / Account settings

Recruiter and Company Administrator
├── Dashboard
├── Company profile
│   ├── Create or edit company
│   └── Recruiter management (company admin)
│       ├── Invite recruiter
│       └── Membership detail
├── Jobs
│   ├── Create job
│   └── Job detail
│       ├── Edit job
│       └── Candidate matches
│           └── Candidate match detail
├── Application pipeline
│   └── Application detail
│       └── Schedule interview
├── Interviews
│   └── Interview detail
└── Notifications / Account settings

Platform Administrator
├── Dashboard
├── User management
│   └── User detail
├── Company verification
│   └── Company detail
├── Job moderation
│   └── Job detail
└── Notifications / Account settings
```

## Scope notes

- Company administrators reuse recruiter screens instead of receiving duplicate versions.
- Notifications deep-link to the authorized related record; unavailable or unauthorized records must fail safely.
- CV processing states belong to CV detail and analysis review, not separate blocking screens.
- Match explanations belong to job/candidate match detail screens rather than a standalone destination.
- Private recruiter notes exist only inside authorized recruiter application detail and are never navigable by candidates.
- Confirmation dialogs, menus, drawers, banners, loading states, empty states, and error states are component states, not separate screens in this inventory.
