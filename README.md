# FuturePath Applications

FuturePath helps Grade 12 learners and prospective students with university, TVET, NSFAS and CAO application support. This repository contains the React frontend and Spring Boot backend.

## Architecture

| Part | Stack | Location |
| --- | --- | --- |
| Frontend | React 18, Vite 5, Tailwind CSS 3, React Router 6, Axios | `frontend/` |
| Backend | Java 21, Spring Boot 3.2, Spring Security, Spring Data JPA, Sentry | `backend/` |
| Database | H2 in memory by default, PostgreSQL via `DATABASE_URL` | Hibernate in dev, Flyway migrations in `prod` |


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

The backend starts with an in-memory H2 database and seeds the public university and DHET-listed public TVET directory, verified official website links, a sourced University of Johannesburg application cycle, NSFAS cycles and WITS courses. Institution dates that are not backed by a verified official source remain unannounced. New student registrations must verify their email address before signing in.

Frontend variables (see `frontend/.env.example`):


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

Development and tests use Hibernate (`SPRING_JPA_HIBERNATE_DDL_AUTO=update`) on H2. Production enables Flyway and validates the schema. V6 drops legacy APS, bursary, payment, admissions-date and notification data; it is destructive and must not run until its effect on the production database is reviewed and a restorable backup is verified. V7 adds ordered course preferences; V8 corrects known technology-university classifications; V9 adds the institution/NSFAS application-cycle model and audit/follow foundation. Check the production Flyway history before release: if V6 is pending, production startup applies it before V7, V8 and V9. See [Production configuration](./docs/PRODUCTION_CONFIGURATION.md).

## Tests

Latest request-workflow validation: backend `cd backend && mvn clean package` (74 tests); frontend `cd frontend && npm test && npm run lint && npm run build` (19 tests).
