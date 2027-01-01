# Production configuration and manual actions

This page separates what the code already does from what an operator must do during deployment. No production migrations or environment changes were run as part of the implementation.

## Implemented in code

- Spring Mail (`JavaMailSender`) over SMTP using environment variables (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_FROM_NAME`, timeouts and TLS flags). See `docs/EMAIL_CONFIGURATION.md`.
- Responsive HTML + plain-text templates for verification, resend, expiry and password reset.
- Password reset: cryptographically secure single-use token, SHA-256 hash stored, 30-minute expiry, per-account email cooldown, session revocation, existing reset tokens invalidated, no tokens or passwords in logs, generic responses to prevent account enumeration.
- `SPRING_PROFILES_ACTIVE=prod` enables Flyway and sets `ddl-auto=validate` (see `application-prod.yml`).
- Flyway migrations `V1` through `V6` are versioned. `V6__decommission_legacy_features.sql` drops legacy APS, bursary, payment, admissions-date and notification structures and normalizes `PAYMENT_PENDING` requests to `PENDING`; institution/course rows, general institution details and application links are retained.
- Existing production users keep `email_verified = TRUE` (default in V1); new registrations start with `email_verified = FALSE`. Phone verification is fully removed.
- Institution and course endpoints are read-only choices for application requests. The Admin dashboard manages requests, students and documents.
- No cookies are used; sessions use Bearer tokens. See `docs/COOKIES_AND_SESSIONS.md`.

## Manual deployment actions

1. **Business email and DNS**
   - Create the mailbox (for example `no-reply@futurepathapplication.com`) with an SMTP provider.
   - Add the provider's MX, SPF, DKIM and DMARC DNS records.
   - Set `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_FROM_NAME` on the host.
   - For `prod`, keep `MAIL_SMTP_AUTH=true` and `MAIL_SMTP_STARTTLS_REQUIRED=true` where the provider supports STARTTLS.
2. **Production database**
   - Set `DATABASE_URL`, `SPRING_PROFILES_ACTIVE=prod`, `FLYWAY_ENABLED=true`.
   - V6 is destructive and Flyway will apply it automatically on application startup if it is pending. Do not start a production deployment containing V6 until a restorable backup has been verified, its DDL and data effects have been reviewed against the live schema, and production approval is recorded.
   - No production database was available during this cleanup; the migration has not been executed or validated against production data.
   - After approved migrations, confirm Hibernate validates without altering the schema (`ddl-auto=validate`).
3. **Frontend links**
   - Set `FRONTEND_URL` on the backend host to the actual public HTTPS frontend origin (for Render, copy the Static Site's public URL). The production profile refuses to start if this is missing, insecure, or localhost.
   - For Heroku, use `heroku config:set FRONTEND_URL=https://<your-public-frontend-domain> --app <your-heroku-app-name>`. Restart the backend and resend verification links after changing it.
   - Set `CORS_ALLOWED_ORIGINS` to the exact frontend origin.
