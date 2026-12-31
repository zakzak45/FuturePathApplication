# Production configuration and manual actions

This page separates what the code already does from what an operator must do during deployment. No production migrations or environment changes were run as part of the implementation.

## Implemented in code

- Spring Mail (`JavaMailSender`) over SMTP using environment variables (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_FROM_NAME`, timeouts and TLS flags). See `docs/EMAIL_CONFIGURATION.md`.
- Responsive HTML + plain-text templates for verification, resend, expiry and password reset.
- Password reset: cryptographically secure single-use token, SHA-256 hash stored, 30-minute expiry, per-account email cooldown, session revocation, existing reset tokens invalidated, no tokens or passwords in logs, generic responses to prevent account enumeration. Works without Stripe.
- `SPRING_PROFILES_ACTIVE=prod` enables Flyway and sets `ddl-auto=validate` (see `application-prod.yml`).
- Flyway migrations `V1` and `V2` are additive and non-destructive. V2 adds `password_reset_tokens` (`CREATE TABLE IF NOT EXISTS`), date verification columns and the `application_date_sources` history table.
- Existing production users keep `email_verified = TRUE` (default in V1); new registrations start with `email_verified = FALSE`. Phone verification is fully removed.
- Automated application-date discovery from official university pages with robots.txt checks, timeouts, request spacing, source history and safe overwrite rules. See `docs/UNIVERSITY_AVAILABILITY.md`.
- Admin dashboard shows discovered opportunities, verification status, sources, failures and history, with a manual re-check button. Admins can still override dates.
- No cookies are used; sessions use Bearer tokens. See `docs/COOKIES_AND_SESSIONS.md`.

## Manual deployment actions

1. **Business email and DNS**
   - Create the mailbox (for example `no-reply@futurepathapplication.com`) with an SMTP provider.
   - Add the provider's MX, SPF, DKIM and DMARC DNS records.
   - Set `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_FROM_NAME` on the host.
   - For `prod`, keep `MAIL_SMTP_AUTH=true` and `MAIL_SMTP_STARTTLS_REQUIRED=true` where the provider supports STARTTLS.
2. **Production database**
   - Set `DATABASE_URL`, `SPRING_PROFILES_ACTIVE=prod`, `FLYWAY_ENABLED=true`.
   - Back up the database, then start the app so Flyway applies V1 and V2. Both migrations are additive; existing rows keep their data and `email_verified` defaults to true.
   - Confirm Hibernate validates without altering the schema (`ddl-auto=validate`).
3. **Frontend links**
   - Set `FRONTEND_URL` to the public HTTPS frontend origin so verification and reset links point to production pages (`/verify-email`, `/reset-password`).
   - Set `CORS_ALLOWED_ORIGINS` to the exact frontend origin.
4. **Stripe**
   - Authentication, verification and password reset do not read Stripe configuration. Keep existing `STRIPE_SECRET_KEY` and `STRIPE_WEBHOOK_SECRET` unchanged for payments.
5. **Discovery tuning (optional)**
   - `app.admissions.discovery.enabled` (default `true`), `interval-ms` (default 24h), `initial-delay-ms`, `min-request-gap-ms` (default 1000). Adjust only if needed.
