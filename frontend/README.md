# RecruitAI visual prototype

React + TypeScript + Vite implementation of the supplied PRD, design system, and screen inventory. This is for visual and UX validation only.

## Run locally

Requires Node.js 22.12+ (validated with Node 24).

```powershell
cd frontend
npm ci
npm run dev
```

Open http://127.0.0.1:5173. The entry point is sign-in. Use the prefilled sample password `demo-password-123` and any valid sample email, select **Explore as**, and enter the workspace. **Preview role** in the header explicitly changes the mocked session among all four roles.

```powershell
npm test
npm run build
npm run preview
```

## Demo boundaries

- Data and changes exist only in React memory and reset on refresh.
- Forms, navigation, filters, favorites, confirmations, timelines, notes, and interview responses demonstrate UI behavior only.
- There are no backend APIs, database, real accounts, tokens, AI calls, email delivery, or matching/business-rule implementations. Auth forms simulate a 300 ms response and keep credentials only in transient form state.
- Uploads inspect only local filename and size for UI feedback. File contents are never read, uploaded, or persisted. CV review and document preview use fixed sample content; original-file download is not implemented.
- Match scores and dashboard summaries are illustrative fixtures, not live analytics. Mock route guards demonstrate signed-out, expired, unverified, disabled, and wrong-role handling; they are not backend authorization enforcement.
- The footer provides loading, empty, error, and ready screen previews. CV detail separately previews Pending, Processing, Completed, and Failed analysis.
- Production hosting would need SPA fallback to `index.html` for deep links.

## Page hierarchy

`/` redirects to sign-in without a mock session, or to the current role dashboard with one. Protected deep links resume after same-role sign-in. Sessions expire after ten minutes and reset on refresh; logout/password change/password reset clear the session. Paths below are relative to the stated role prefix. Company administrators reuse recruiter pages; company creation/editing and membership routes are company-admin-only.

## Authentication previews (AUTH-FE-01–06)

- Public registration offers Candidate and Company administrator only, with separate first/last names, email, password confirmation, and terms acknowledgement. Recruiter invitations remain a separate future company workflow; no public recruiter/platform-admin registration is added.
- New passwords use the contract's minimum 12 characters and maximum 72 UTF-8 bytes, without trimming. The sign-in/current-password fixture remains `demo-password-123`; registration/reset/change never save or replace credentials.
- Registration normally returns to sign-in. Company registration carries a setup hint to the existing Create company screen after sign-in. No company is created by authentication.
- Verification defaults to disabled. `/register?verification=enabled` previews the conditional next step. `/verify?verification=enabled` previews awaiting-email/resend; add `&token=demo-verify` to confirm. Other token values show invalid/expired/used-link feedback. `/sign-in?preview=verification-required` previews a verified-credentials verification gate.
- `/forgot-password` gives the same acknowledgement for every valid email. Its explicitly labelled preview link opens `/reset-password?token=demo-reset`. Missing or other token values (including `expired` and `used`) show recovery feedback. Tokens are static UI fixtures, not real issued or single-use secrets.
- Add `preview=error` to sign-in, registration, forgot-password, valid reset/verification, or account settings to fail the first submission and allow retry. `/register?preview=email-in-use` previews duplicate-email feedback once. An incorrect sample sign-in/current password produces credential feedback.
- Account settings retain the existing layout and password/sign-out actions. Password change checks confirmation and a different new password, then returns to sign-in. Leaving the workspace clears the mock session, including when returning through browser history.
- `App` accepts an optional `initialSession` fixture for tests (role, enabled, emailVerified, expiresAt). Normal browser entry always starts signed out. Nothing is written to localStorage/sessionStorage and no API calls are introduced.

```text
Entry
├── /sign-in
├── /register
│   └── /verify                         Account verification
└── /forgot-password
    └── /reset-password

Candidate (/candidate)
├── /dashboard
├── /profile
│   └── /profile/edit
├── /cvs
│   ├── /cvs/upload
│   └── /cvs/:id                        CV detail and analysis states
│       └── /cvs/:id/analysis            Extracted-data review and correction
├── /jobs                               Job search
├── /recommended                        Ranked recommendations
├── /favorites                          Saved jobs
│   └── /jobs/:id                       Shared job and match detail
│       └── /jobs/:id/apply              Submit application
├── /applications
│   └── /applications/:id               Detail, timeline, withdrawal
├── /interviews
│   └── /interviews/:id                  Invitation and response
├── /notifications
└── /settings

Recruiter and company administrator (/recruiter or /company-admin)
├── /dashboard
├── /company
│   ├── /company/new
│   └── /company/edit
├── /jobs
│   ├── /jobs/new
│   └── /jobs/:id
│       ├── /jobs/:id/edit
│       └── /jobs/:id/matches
│           └── /jobs/:id/matches/:candidateId
├── /applications                       Application pipeline
│   └── /applications/:id               Detail, timeline, private notes
│       └── /applications/:id/schedule
├── /interviews
│   └── /interviews/:id
│       └── /interviews/:id/edit
├── /notifications
└── /settings

Company administrator only (/company-admin)
└── /members
    ├── /members/invite
    └── /members/:id

Platform administrator (/admin)
├── /dashboard
├── /users
│   └── /users/:id
├── /companies
│   └── /companies/:id                   Verification review
├── /jobs
│   └── /jobs/:id                        Moderation review
├── /notifications
└── /settings

Fallbacks
├── Unknown URL                         Page not found
└── Missing record / unavailable route  Recovery link or empty state
```

## Reusable components

`src/ui.tsx` contains buttons, navigation actions, status badges, cards, headings, notices, empty states, scores, skill chips, native modal dialogs, schema-validated forms, search fields, and pagination. `src/App.tsx` composes role navigation, a native mobile navigation dialog, breadcrumbs, role switching, and screen-state previews. Semantic CSS tokens and responsive rules live in `src/styles.css`.

For component review: job discovery demonstrates cards, score variants, filters and pagination; job detail demonstrates score breakdowns; CV detail demonstrates feedback states; profile editing demonstrates fields and validation; application withdrawal demonstrates modal confirmation. Dialogs use native focus containment and Escape behavior; route headings receive focus; navigation has active state and a skip link.

## Validation

- 120 automated tests: 82 existing screen/journey checks adapted to explicit mock sessions and 38 auth checks. The two formerly unrestricted recruiter company-write routes now have denial coverage in the auth suite.
- TypeScript and Vite production build.
- Dependency audit: no known vulnerabilities at validation time.
- Auth browser review: desktop (1440px), tablet (768px), and mobile (390px); form focus/validation, responsive overflow, and keyboard/mobile navigation. Existing shared styles remain unchanged. Local screenshots are under `output/playwright/` (ignored).
- No backend or database tests apply. This does not constitute a full accessibility audit or production readiness review.

## Files added

- Root: `.gitignore`.
- Setup: `frontend/package.json`, `frontend/package-lock.json`, `frontend/tsconfig.json`, `frontend/vite.config.ts`, `frontend/index.html`, `frontend/public/favicon.svg`, `frontend/README.md`.
- Application: `frontend/src/main.tsx`, `frontend/src/App.tsx`, `frontend/src/styles.css`.
- Shared: `frontend/src/data.ts`, `frontend/src/store.tsx`, `frontend/src/ui.tsx`.
- Screens: `frontend/src/candidate.tsx`, `frontend/src/jobs.tsx`, `frontend/src/workflows.tsx`, `frontend/src/workspace.tsx`, `frontend/src/shared.tsx`.
- Tests: `frontend/tests/setup.ts`, `frontend/tests/prototype.test.tsx`.

Auth additions: `src/auth.ts`, `src/auth-session.tsx`, and `tests/auth.test.tsx`; existing auth screens, shared form behavior, app routing, and prototype test fixtures were updated. `docs/TASKS.md` tracks only the six completed AUTH-FE tasks. Generated build output, dependencies, and local browser screenshots/logs are ignored.
