# FuturePath Applications

FuturePath helps Grade 12 learners and prospective students with university, TVET, NSFAS and CAO application support. This repository contains the React frontend and Spring Boot backend.

## Architecture

| Part | Stack | Location |
| --- | --- | --- |
| Frontend | React 18, Vite 5, Tailwind CSS 3, React Router 6, Axios | `frontend/` |
| Backend | Java 21, Spring Boot 3.2, Spring Security, Spring Data JPA, Resilience4j, Stripe, Sentry | `backend/` |
| Database | H2 in memory by default, PostgreSQL via `DATABASE_URL` | Hibernate in dev, Flyway migrations in `prod` |

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for modules, request flows and data model.
See [docs/SECURITY.md](docs/SECURITY.md) for security controls and known gaps.
See [docs/EMAIL_VERIFICATION.md](docs/EMAIL_VERIFICATION.md) for registration and verification.
See [docs/EMAIL_CONFIGURATION.md](docs/EMAIL_CONFIGURATION.md) for SMTP and business email setup.
See [docs/UNIVERSITY_AVAILABILITY.md](docs/UNIVERSITY_AVAILABILITY.md) for application dates and ranking.
See [docs/CI_CD_PREPARATION.md](docs/CI_CD_PREPARATION.md) for the proposed pipeline (not active).

## Local setup

Requirements: Java 21, Maven 3.9+, Node.js 18+.

```bash
# Backend (http://localhost:8080)
cd backend
mvn spring-boot:run

# Frontend (http://localhost:3000, proxies /api to :8080)
cd frontend
npm ci
npm run dev
```

The backend starts with an in-memory H2 database and seeds institutions and WITS courses. An admin account is only created when both `FUTUREPATH_DEMO_ADMIN_EMAIL` and `FUTUREPATH_DEMO_ADMIN_PASSWORD` are set. New student registrations must verify their email address before signing in.

## Environment variables

Backend variables are documented in `backend/.env.local.example`. Key ones:

- `DATABASE_URL` – JDBC or provider `postgres://` URL. Auto-normalised to JDBC with SSL for remote hosts.
- `CORS_ALLOWED_ORIGINS` – comma-separated list of exact allowed frontend origins.
- `FRONTEND_URL` – base URL used in password reset and Stripe redirect links.
- `MAIL_*` – SMTP and sender identity for verification, reset and update emails.
- `EMAIL_VERIFICATION_TTL_HOURS` – verification token lifetime in hours (default 24).
- `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` – payments.
- `SENTRY_DSN`, `SENTRY_ENVIRONMENT`, `SENTRY_TRACES_SAMPLE_RATE`, `SENTRY_PROFILE_SAMPLE_RATE` – monitoring. Sentry is off when the DSN is empty.
- `FUTUREPATH_DEMO_ADMIN_EMAIL`, `FUTUREPATH_DEMO_ADMIN_PASSWORD` – optional initial admin.

Frontend variables (see `frontend/.env.example`):

- `VITE_API_BASE_URL` – public backend API base URL. Never put secrets in `VITE_*` variables.

Never commit `.env`, `.env.local` or real credentials.

## Testing

```bash
# Backend unit and integration tests
cd backend && mvn test

# Frontend tests, lint and production build
cd frontend && npm test && npm run lint && npm run build
```

## CI/CD

- `.github/workflows/ci.yml` – backend compile and tests, OWASP Dependency-Check, frontend lint/tests/audit/build.
- `.github/workflows/codeql.yml` – CodeQL static analysis for Java and JavaScript.
- `.github/dependabot.yaml` – weekly dependency updates for Maven, npm and GitHub Actions.
- `render.yaml` and `backend/Dockerfile`/`Procfile` – existing deployment targets are preserved.

## Database

Development and tests use Hibernate (`SPRING_JPA_HIBERNATE_DDL_AUTO=update`) on H2. The `prod` profile enables Flyway (`FLYWAY_ENABLED=true`) with `baseline-on-migrate` and `baseline-version=0`; migration `V1__email_verification_and_application_availability.sql` adds verification tables/columns and availability columns using `IF NOT EXISTS`, so existing production data is preserved. Set `SPRING_JPA_HIBERNATE_DDL_AUTO=validate` in production.

## Tests

Backend: `cd backend && mvn test` (60 tests). Frontend: `cd frontend && npm run lint && npm test && npm run build` (17 tests).
