# Security Notes

This document describes the controls implemented in the codebase and the remaining gaps to address before large-scale production use.

## Implemented controls

### Authentication and accounts
- Passwords are hashed with BCrypt (`BCryptPasswordEncoder`). Legacy plaintext rows are rejected.
- Password length is validated to 8–128 characters; reset rejects password reuse.
- Login failures return one generic `INVALID_CREDENTIALS` message and perform a dummy hash check for unknown emails to reduce account enumeration and timing leaks.
- Forgot-password requests return a generic success response and do not reveal whether an email exists. Email reset links use random tokens stored only as SHA-256 hashes, expire in 30 minutes and are single-use.
- New registrations must verify their email address. Verification tokens use SecureRandom, are stored only as SHA-256 hashes, are single-use, expire after a configurable period (default 24 hours) and earlier tokens are revoked on resend. Unverified accounts cannot sign in and existing sessions stop working.
- Registration and resend-verification return generic responses so email addresses cannot be enumerated. Verification and resend endpoints are rate limited.
- Phone verification and SMS reset codes were removed. Email is the only account verification channel.
- Sessions are random 256-bit tokens stored hashed, expire after 8 hours, are revoked on logout and on password reset, and are purged by a scheduled job.
- Optional TOTP two-factor authentication is available for accounts.
- Roles (`STUDENT`, `ADMIN`) are enforced server-side in `SecurityConfig`, and record ownership is checked in `AccessControlService`.

### API
- Stateless API using Bearer tokens; no auth cookies are used, so CSRF is not applicable. CORS allows only exact configured origins.
- Security headers: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, HSTS, strict referrer policy, restrictive CSP and permissions policy.
- Per-IP rate limits on login (10/min), register (5/min), password reset (5/min), resend verification (5/min), verify email (20/min), 2FA (10/min) and application/payment submission (30/min). `server.forward-headers-strategy` lets proxy deployments use the real client address.
- Request bodies are validated with Jakarta Bean Validation and service checks. Uploaded documents are limited to 10 MB and PDF/PNG/JPEG signatures are verified. Downloads use `Content-Disposition: attachment` and `nosniff`.
- Error responses do not expose stack traces or internal messages; unexpected errors return a reference code only.
- Global exception handler returns consistent JSON error bodies.

### Secrets and configuration
- No credentials are hardcoded in source. The Sentry DSN moved to `SENTRY_DSN`; Sentry PII collection is disabled (`send-default-pii: false`) and sampling lowered to 10%.
- `.env`, `.env.local`, keys and certificates are ignored by Git. Example files contain no secrets.
- `.env.local.example` documents all backend environment variables.
- The unauthenticated Sentry test endpoint was removed.

### Privacy and consent
- Cookie consent: no consent banner is shown because only strictly necessary storage is used (no cookies, no tracking). The preferences dialog and cookie policy page stay available from the footer. Set `OPTIONAL_STORAGE_IN_USE` to true only if optional storage is added later. See `docs/COOKIES_AND_SESSIONS.md`.
- Consent can be changed from the footer at any time.
- Dedicated privacy and cookie policies describe the actual storage used (session token, display profile, consent record; no analytics or marketing tracking today).
- Private pages set `noindex, nofollow`; `robots.txt` blocks dashboard routes.

### Database
- Foreign keys, unique constraints and indexes on lookup columns (application request student/status/payment, session user/expiry, reset token user/expiry, document student, student phone).
- Critical multi-step operations are transactional.

## Monitoring and logging
- Sentry captures unhandled backend exceptions when `SENTRY_DSN` is set.
- Passwords, tokens, verification links, reset links and credentials are not logged. Unconfigured email logs only a masked recipient.

## Known gaps / next steps
- Frontend sign-in tokens live in `sessionStorage`, not `HttpOnly` cookies. Moving to `HttpOnly` cookies requires a same-site deployment or `SameSite=None; Secure` with CSRF tokens; the current frontend and backend deploy on separate origins, so this was not changed without deployment changes.
- Flyway migrations are enabled only in the `prod` profile. On a brand-new database with no tables, run once with `SPRING_JPA_HIBERNATE_DDL_AUTO=update` or create the base tables before enabling `validate`, because `V1` alters existing tables with `IF NOT EXISTS`. Existing production data is preserved.
- University application dates are discovered from official sources, stored with a source URL and verification status, and recorded in `application_date_sources`. Until verified dates exist, opportunities show as `UNVERIFIED` and are never ranked as open. Admins can override dates; overrides are recorded in history.
- Tests do not yet cover every controller or end-to-end user journey (no Playwright suite).
- Rate limiting counters are in-memory per backend instance; use a shared store (for example Redis) if running multiple instances.
- Supabase Row Level Security policies were not reviewed because the backend uses JDBC with a single database user; ensure the database role has least privilege and never expose the Supabase service key to the frontend.
