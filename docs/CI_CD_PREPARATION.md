# CI/CD preparation (not activated)

No new pipeline, deployment automation or workflow changes were made. Existing files (`.github/workflows/ci.yml`, `.github/workflows/codeql.yml`, `.github/dependabot.yaml`, `render.yaml`, `backend/Procfile`, `backend/Dockerfile`) were left as they were. This document prepares a future pipeline.

## Build and test commands

Backend (`backend/`):
- Compile: `mvn -B clean compile`
- Tests: `mvn -B test`
- Package: `mvn -B -DskipTests package` (produces `target/futurepath-backend-1.0.0.jar`)

Frontend (`frontend/`):
- Install: `npm ci`
- Lint: `npm run lint`
- Tests: `npm test`
- Build: `npm run build` (output `dist/`)

Both builds read configuration from environment variables only. `frontend/.env.example` documents `VITE_API_BASE_URL`.

## Proposed workflow stages

1. Checkout.
2. Set up Java 21 (Temurin) and Node 20 with dependency caches.
3. Install dependencies (`npm ci`; Maven resolves during compile).
4. Backend tests (`mvn -B test`).
5. Backend package (`mvn -B -DskipTests package`).
6. Frontend lint and tests (`npm run lint`, `npm test`).
7. Frontend production build (`npm run build`).
8. Security checks (`mvn org.owasp:dependency-check-maven:check`, `npm audit --audit-level=high --omit=dev`, CodeQL).
9. Deployment stage in a separate job, only on `main` after stages 1–8 pass, requiring manual environment approval.

Keep deployment separate from validation so failed builds never deploy.

## Required GitHub secrets (for the future deployment stage)

- `HEROKU_API_KEY`, `HEROKU_APP_NAME` (backend deploy)
- `RENDER_DEPLOY_HOOK_URL` (frontend static deploy)
- Optional: `SENTRY_AUTH_TOKEN` if release source maps are uploaded later

## Required runtime environment variables

Backend (Heroku):
- `DATABASE_URL`
- `SPRING_PROFILES_ACTIVE=prod`
- `CORS_ALLOWED_ORIGINS`, `FRONTEND_URL` (the deployed frontend's public HTTPS origin; required by the `prod` profile)
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_FROM_NAME`, `MAIL_SMTP_*`, `EMAIL_VERIFICATION_TTL_HOURS`
- `SENTRY_DSN`, `SENTRY_ENVIRONMENT`, `SENTRY_TRACES_SAMPLE_RATE`, `SENTRY_PROFILE_SAMPLE_RATE`
- `FUTUREPATH_DEMO_ADMIN_EMAIL`, `FUTUREPATH_DEMO_ADMIN_PASSWORD` (optional initial admin)
- `FLYWAY_ENABLED=true` (default in prod profile)

Frontend (Render):
- `VITE_API_BASE_URL`

## Branching and activation

Recommended: feature branches → pull request (CI validation only) → `main` (validation then manual production deploy).

To activate later:
1. Confirm the existing workflows match the stages above and that secrets are added.
2. Add a separate deploy job with `needs: [backend, frontend]` and a protected environment.
3. Connect Heroku and Render credentials.
4. Before deploying pending Flyway V6, verify a restorable production backup and obtain explicit approval for its destructive schema/data changes.
5. Check the live Flyway history and validate the full pending sequence through V8 on a restored staging copy. Deploy the course-preference frontend and backend together; the new backend rejects university/TVET requests that omit course IDs when courses are listed.
