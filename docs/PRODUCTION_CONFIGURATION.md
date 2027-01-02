# Production configuration and manual actions

This page separates what the code already does from what an operator must do during deployment. No production migrations or environment changes were run as part of the implementation.

## Implemented in code

- Spring Mail (`JavaMailSender`) over SMTP using environment variables (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_FROM_NAME`, timeouts and TLS flags). See `docs/EMAIL_CONFIGURATION.md`.
- Responsive HTML + plain-text templates for verification, resend, expiry and password reset.
- Password reset: cryptographically secure single-use token, SHA-256 hash stored, 30-minute expiry, per-account email cooldown, session revocation, existing reset tokens invalidated, no tokens or passwords in logs, generic responses to prevent account enumeration.
- `SPRING_PROFILES_ACTIVE=prod` enables Flyway and sets `ddl-auto=validate` (see `application-prod.yml`).
- Flyway migrations `V1` through `V8` are versioned. `V6__decommission_legacy_features.sql` drops legacy tables and columns and normalizes `PAYMENT_PENDING` requests to `PENDING`; this permanently removes rows and values in the targeted objects. `V7` adds/backfills course preference order (legacy links are ordered by course ID because no order was stored). `V8` changes the type only for six known institution code/name pairs.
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
   - Check the live `flyway_schema_history`; do not assume V6 is pending or applied. With the `prod` profile, Flyway runs pending migrations automatically at application startup.
   - Before applying V6, inventory row counts in every table it drops and non-null values in every column it drops. Review retention requirements, archive data that must be retained, verify a restorable production backup, test the restore, and record explicit approval. Do not start the production deployment before these gates pass.
   - Test the exact pending migration sequence on a restored staging copy first. V7 and V8 follow V6 and must be included when validating the new request schema and institution classifications.
   - The new backend requires course preference IDs for application requests when courses are listed. Deploy the frontend and backend as a coordinated release; an older frontend does not send those IDs. Stage the experience or schedule a maintenance window to avoid exposing a mismatched client/server pair.
   - After approved migrations, confirm Hibernate validates without altering the schema (`ddl-auto=validate`). No production database migration was executed or validated during this work.
3. **Frontend links**
   - Set `FRONTEND_URL` on the backend host to the actual public HTTPS frontend origin (for Render, copy the Static Site's public URL). The production profile refuses to start if this is missing, insecure, or localhost.
   - For Heroku, use `heroku config:set FRONTEND_URL=https://<your-public-frontend-domain> --app <your-heroku-app-name>`. Restart the backend and resend verification links after changing it.
   - Set `CORS_ALLOWED_ORIGINS` to the exact frontend origin.
   - `render.yaml` defines the frontend build but does not choose the production Git branch; verify the branch in the Render service settings. The existing CI workflow validates builds and tests but does not deploy.
