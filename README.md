# FuturePath Applications

FuturePath helps Grade 12 learners and prospective students with university, TVET, NSFAS and CAO application support. This repository contains the React frontend and Spring Boot backend.

## Architecture

| Part | Stack | Location |
| --- | --- | --- |
| Frontend | React 18, Vite 5, Tailwind CSS 3, React Router 6, Axios | `frontend/` |
| Backend | Java 21, Spring Boot 3.2, Spring Security, Spring Data JPA, Resilience4j, Stripe, Sentry | `backend/` |
| Database | H2 in memory by default, PostgreSQL via `DATABASE_URL` | Hibernate-managed schema |

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for modules, request flows and data model.
See [docs/SECURITY.md](docs/SECURITY.md) for security controls and known gaps.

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

The backend starts with an in-memory H2 database and seeds institutions and WITS courses. An admin account is only created when both `FUTUREPATH_DEMO_ADMIN_EMAIL` and `FUTUREPATH_DEMO_ADMIN_PASSWORD` are set.

## Environment variables

Backend variables are documented in `backend/.env.local.example`. Key ones:

- `DATABASE_URL` – JDBC or provider `postgres://` URL. Auto-normalised to JDBC with SSL for remote hosts.
- `CORS_ALLOWED_ORIGINS` – comma-separated list of exact allowed frontend origins.
- `FRONTEND_URL` – base URL used in password reset and Stripe redirect links.
- `MAIL_*`, `SMS_PROVIDER`/`TWILIO_*` – email and SMS delivery for resets and updates.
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

Hibernate manages the schema with `SPRING_JPA_HIBERNATE_DDL_AUTO` (default `update`). Indexes were added on key lookup columns. For production, set `SPRING_JPA_HIBERNATE_DDL_AUTO=validate` and use a managed migration process before schema changes; Flyway/Liquibase migration history is not yet set up.
