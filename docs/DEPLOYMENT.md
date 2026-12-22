# Deployment Guide

This guide deploys FuturePath with the included Render configuration.

## 1. Prerequisites
- A Git repository with this project.
- A Render account.
- Java 21 and Node 18+ for local builds (the Dockerfile uses Java 17; update it to Java 21 before deploying).

## 2. Backend (Spring Boot)
1. Create a PostgreSQL database (Render: `futurepathapplication-db`).
2. Set environment variables:
   - `DATABASE_URL` (Render provides it; format `jdbc:postgresql://...`).
   - `SPRING_JPA_HIBERNATE_DDL_AUTO=update`
   - `CORS_ALLOWED_ORIGINS` (your frontend URL).
   - `FRONTEND_URL` (your frontend URL).
   - `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` (for real email).
   - `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` (for payments).
   - `SMS_PROVIDER`, `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER` (optional SMS).
   - `FUTUREPATH_DEMO_ADMIN_EMAIL`, `FUTUREPATH_DEMO_ADMIN_PASSWORD`, `FUTUREPATH_DEMO_STUDENT_EMAIL`, `FUTUREPATH_DEMO_STUDENT_PASSWORD` (optional demo accounts).
3. Build: `cd backend && mvn -B package`.
4. Run: `java -jar target/futurepath-backend-1.0.0.jar`.
5. Health check: `GET /api/institutions/type/UNIVERSITY`.

## 3. Frontend (Vite/React)
1. Set `VITE_API_BASE_URL` to your backend API URL (e.g. `https://.../api`).
2. Build: `cd frontend && npm ci && npm run build`.
3. Publish the `dist` folder to a static host.
4. Add a rewrite rule so all routes serve `index.html` (client-side routing).

## 4. Render (one-click via render.yaml)
1. Push the repo to GitHub/GitLab.
2. In Render, choose "New Blueprint Instance" and select this repo.
3. Render reads `render.yaml` and creates the database, backend, and frontend.
4. Fill in the secret environment variables in the Render dashboard.
5. Configure the Stripe webhook endpoint to `https://<backend>/api/payments/webhook`.

## 5. Post-deploy checks
- Open the frontend URL and register a student.
- Log in as admin and verify the admin dashboard.
- Test password reset (email must be configured).
- Test a payment in Stripe test mode.

## 6. Supabase (database) + Heroku (backend) + Render (frontend)

### Supabase database
1. Open your Supabase project and go to **Project Settings > Database**.
2. Copy the connection string. Use the **Session pooler** URI or the direct URI. It starts with `postgresql://` and includes `?sslmode=require`.
3. Set it as `DATABASE_URL` on Heroku. The backend converts `postgres://` and `postgresql://` to `jdbc:postgresql://` and adds `sslmode=require` for remote hosts automatically.
4. Keep `SPRING_JPA_HIBERNATE_DDL_AUTO=update` so Spring creates or updates the tables.

### Heroku backend
1. Create the app: `heroku create <your-backend-name>`.
2. Deploy the `backend` folder, either with a separate Git repo or `git subtree push --prefix backend heroku main`. The Java buildpack reads `pom.xml`, `system.properties` (Java 21), and `Procfile`.
3. Set config vars:
   - `DATABASE_URL` = your Supabase connection string.
   - `CORS_ALLOWED_ORIGINS` = your Render frontend URL, for example `https://futurepathapplication-web.onrender.com`.
   - `FRONTEND_URL` = the same Render frontend URL.
   - `FUTUREPATH_DEMO_ADMIN_EMAIL` and `FUTUREPATH_DEMO_ADMIN_PASSWORD` = your admin login. Set both values or set neither.
   - Optional: `MAIL_*`, `STRIPE_*`, `SMS_*` values.
4. Restart the dyno after you change config vars: `heroku restart`.
5. Health check: `GET https://<your-backend-name>.herokuapp.com/api/institutions/type/UNIVERSITY`.

### Render frontend
1. Create a **Static Site** in Render from the repo, root directory `frontend`.
2. Build command: `npm ci && npm run build`. Publish directory: `dist`.
3. Add the rewrite rule `/*` to `/index.html`.
4. Set `VITE_API_BASE_URL` to `https://<your-backend-name>.herokuapp.com/api`.
5. Deploy and open the Render URL.

### Create and use the admin login
1. Set both `FUTUREPATH_DEMO_ADMIN_EMAIL` and `FUTUREPATH_DEMO_ADMIN_PASSWORD` on Heroku, then restart the dyno.
2. On startup, the backend creates the admin account if it is missing. If a user with that email already exists, the backend leaves that user unchanged. Admin and student accounts stay separate.
3. Open `https://<your-frontend>/login`, enter the admin email and password. The app opens `/admin/dashboard` for `ADMIN` accounts.
4. To change the admin password, use a different admin email. The backend does not overwrite the password of an existing account.
5. Use a long, unique password. Enable two-factor authentication from the API if needed (`POST /api/auth/2fa/setup`).

## Notes
- The backend uses an in-memory H2 database by default. In production, always set `DATABASE_URL` to PostgreSQL.
- Secrets must not be committed. See `docs/SECRETS.md`.
- The Dockerfile currently targets Java 17. Update it to Java 21 to match the project.
- To deploy the backend on Oracle Cloud instead of Render, see `docs/ORACLE_CLOUD.md`.