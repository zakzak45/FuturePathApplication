# Architecture

## Backend (`backend/`)

Spring Boot 3.2 application under `com.futurepath`.

- `config/` – security filter chain, CORS, rate limit config, initial data seeding, database URL normalisation.
- `controller/` – thin HTTP layer. Current endpoints:
  - `/api/auth/*` login, admin login, register, logout, email password reset, email verification/resend, 2FA setup/verify/disable.
  - `/api/students/{id}` profile read/update; `/api/admin/students` list/delete (ADMIN).
  - `/api/application-requests/*` create (student), list/update/manage (ADMIN), list own (student/admin).
  - `/api/students/{id}/documents`, `/api/student-documents/*` upload, list, download with ownership checks.
  - `/api/institutions/directory`, `/api/institutions/nsfas` provide authenticated student directory data, filtered and paginated server-side.
  - `/api/admin/institutions/*` and `/api/admin/application-cycles/*` manage institution details and application cycles (ADMIN only).
  - `/api/institutions/*` and `/api/courses/*` also provide read-only choices for application requests.
  - `/actuator/health`, `/actuator/info` health endpoints.
- `service/` – business logic, transactions, validation, password reset, email verification, sessions and application-request notifications.
- `security/` – `BearerTokenAuthenticationFilter` resolves the session token hash to an active user; `RateLimitFilter` applies per-IP limits to sensitive routes.
- `entity/`/`repository/` – JPA entities and Spring Data repositories. `User` (role STUDENT/ADMIN, `emailVerified`), `Student`, `ApplicationRequest`, `StudentDocument`, institution/course records, independently managed institution/NSFAS application cycles and their audit history, `AuthSession`, `PasswordResetToken` and `EmailVerificationToken`.
- `validation/` – South African phone and ID validation, password rules.

Request flow: JSON request → rate limit filter → Spring Security → bearer filter (session lookup) → controller → service (transaction) → DTO response. Errors return a consistent `{status, code, message, errors, timestamp}` shape from `GlobalExceptionHandler`.

Authentication is stateless: random 256-bit tokens are stored only as SHA-256 hashes in `auth_sessions` and expire after 8 hours. Accounts without an active session are rejected.

Student application requests are ownership-checked against the authenticated student. University requests accept only `UNIVERSITY` and `UNIVERSITY_OF_TECHNOLOGY`; TVET requests accept only explicitly classified `PUBLIC_TVET_COLLEGE` records. Ambiguous `TVET_COLLEGE` records are not inferred to be public. Course preference IDs are validated against the selected institution and persisted in submitted order through `application_request_courses.preference_order`. NSFAS requests are FuturePath guidance requests and do not represent a direct NSFAS submission.

## Frontend (`frontend/`)

- React Router routes are lazy-loaded. Public routes: `/`, `/login`, `/register`, `/verify-email`, `/forgot-password`, `/reset-password`, `/privacy`, `/cookies`. Role-gated routes: `/student/dashboard`, `/student/institutions`, `/admin/dashboard`, `/admin/institutions`. The directory route requires only an authenticated student session; it does not load or depend on a student profile. Unknown URLs render a 404 page.
- Email templates live in `backend/src/main/resources/email/`. Database migrations live in `backend/src/main/resources/db/migration/`.
- `services/api.js` centralises Axios calls, attaches the bearer token and clears the session on 401.
- `utils/auth.js` keeps the token and display profile in `sessionStorage` (cleared when the tab closes; cleared on sign-out). Server-side checks remain authoritative.
- `utils/cookieConsent.js` and `components/CookieConsent.jsx` implement consent storage with policy version and timestamp. No analytics or marketing scripts are loaded.
- `components/ConfirmDialog.jsx` provides an accessible confirmation dialog for destructive actions.
- Styling uses Tailwind with shared component classes in `index.css` (`.card`, `.btn-primary`, `.input-field`, `.skeleton`), visible focus rings and reduced-motion support.
- New frontend code may use TypeScript (`.ts`/`.tsx`) alongside existing JSX; stable JSX pages are not being rewritten.

## Data integrity notes

Hibernate creates/updates the schema in development; production schema changes are versioned with Flyway. `V6` decommissions legacy opportunity, bursary, APS and payment structures while retaining institutions, courses, general institution details, application links and application-request associations. It is destructive and must not be deployed until the production backup is verified and the migration is approved. `V7` adds/backfills explicit course-preference ordering without deleting existing request associations; legacy associations had no stored order and receive a stable course-ID-based order. `V8` corrects seeded technology-university classifications only when both the known institution code and name match. `V9` adds institution locations/portal labels, multiple sourced institution and NSFAS cycles, audit history, and follow/reminder preference storage. Expected dates are projected in service responses from unchanged official dates and are never written back to the source cycle. Automatic notifications are not enabled. Unique constraints exist on user email, student email, student ID/passport number, institution name/code, auth session token hash, reset token hash and verification token hash. Deleting a student removes their documents, requests, sessions and reset tokens in one transaction.
