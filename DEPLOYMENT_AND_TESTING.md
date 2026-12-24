# FuturePath: Run, Test, and Deploy

This project uses:

- **Render** for the React frontend (static site)
- **Heroku** for the Spring Boot backend (Java 21)
- **Supabase** for the PostgreSQL database

Do not commit secrets. Set secrets only in Heroku, Render, or your local shell.

## 1. Local run and test

### Backend (local)

```bash
cd backend
mvn spring-boot:run
```

The backend uses in-memory H2 when `DATABASE_URL` is not set. The API starts on
`http://localhost:8080`.

Optional local admin account:

```bash
export FUTUREPATH_DEMO_ADMIN_EMAIL=admin@example.com
export FUTUREPATH_DEMO_ADMIN_PASSWORD='YourStrongPass123'
```

Without mail settings, forgot-password links are written to the backend console
in development mode. In production (`SPRING_PROFILES_ACTIVE=prod`) the link is
never logged.

### Frontend (local)

```bash
cd frontend
npm ci
npm run dev
```

The frontend runs on `http://localhost:3000` and calls
`http://localhost:8080/api` by default. To change it locally:

```bash
export VITE_API_BASE_URL=http://localhost:8080/api
```

### Automated checks

```bash
cd backend && mvn test
cd frontend && npm test && npm run lint && npm run build
```

Current expected result: 46 backend tests pass, 9 frontend tests pass, and the
Vite production build succeeds.

## 2. Set up Supabase database

1. Create a Supabase project.
2. Open **Project Settings -> Database**.
3. Copy the connection string. Example format:

```text
postgresql://postgres.<project-ref>:<password>@aws-0-<region>.pooler.supabase.com:6543/postgres?sslmode=require
```

4. Use this URL as `DATABASE_URL` on Heroku. The backend automatically converts
   `postgres://` and `postgresql://` to a JDBC URL and adds `sslmode=require` when
   it is missing.
5. Keep `SPRING_JPA_HIBERNATE_DDL_AUTO=update` for the first deploy so Hibernate
   creates the tables. You can switch to `validate` after the schema exists.

## 3. Deploy backend on Heroku

The Heroku app `futurepath-api` is deployed from the `backend` folder, not the
repository root. Use `git subtree` so the root of the Heroku repository is the
backend folder.

### One-time Heroku setup

```bash
heroku login
heroku buildpacks:set heroku/java -a futurepath-api
```

The repository already contains `backend/Procfile` and `backend/system.properties`
(Java 21). Heroku builds `backend/pom.xml` and runs
`web: java -jar target/futurepath-backend-1.0.0.jar`.

### Required Heroku config vars

Set these with `heroku config:set KEY=value -a futurepath-api`:

| Variable | Value |
| --- | --- |
| `DATABASE_URL` | Supabase PostgreSQL connection string |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | `update` (then `validate`) |
| `CORS_ALLOWED_ORIGINS` | `https://<your-render-site>.onrender.com` |
| `FRONTEND_URL` | `https://<your-render-site>.onrender.com` |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `MAIL_HOST` | SMTP host, for example `smtp-relay.brevo.com` |
| `MAIL_PORT` | `587` |
| `MAIL_USERNAME` | SMTP username |
| `MAIL_PASSWORD` | SMTP password or API key |
| `MAIL_FROM` | Verified sender email |
| `FUTUREPATH_DEMO_ADMIN_EMAIL` | First admin email |
| `FUTUREPATH_DEMO_ADMIN_PASSWORD` | Strong admin password |
| `STRIPE_SECRET_KEY` | Stripe secret key |
| `STRIPE_WEBHOOK_SECRET` | Stripe webhook signing secret |
| `SMS_PROVIDER` | `twilio` (optional) |
| `TWILIO_ACCOUNT_SID` | Twilio Account SID (optional) |
| `TWILIO_AUTH_TOKEN` | Twilio Auth Token (optional) |
| `TWILIO_FROM_NUMBER` | Twilio sender number (optional) |

Heroku sets `PORT` automatically. The first admin is created at startup only
when both `FUTUREPATH_DEMO_ADMIN_EMAIL` and `FUTUREPATH_DEMO_ADMIN_PASSWORD`
are set.

### Deploy backend changes

From the repository root:

```bash
git push origin main
git subtree push --prefix backend heroku main
```

Check health:

```bash
curl https://futurepath-api-50fdafcedc78.herokuapp.com/api/institutions/type/UNIVERSITY
```

### Stripe webhook

In Stripe Dashboard, set the webhook endpoint to:

```text
https://futurepath-api-50fdafcedc78.herokuapp.com/api/payments/webhook
```

Subscribe to `checkout.session.completed` and copy its signing secret to
`STRIPE_WEBHOOK_SECRET`.

## 4. Deploy frontend on Render

Option A: use the included `render.yaml` blueprint in Render.

Option B: create a Static Site manually:

- Repository: this GitHub repository
- Root directory: `frontend`
- Build command: `npm ci && npm run build`
- Publish directory: `dist`
- Environment variable: `VITE_API_BASE_URL=https://futurepath-api-50fdafcedc78.herokuapp.com/api`
- Redirect/rewrite rule: `/*` -> `/index.html` with status 200

`VITE_API_BASE_URL` is read at build time. After changing it, trigger a new
Render deploy. It must include `/api` at the end.

Set `CORS_ALLOWED_ORIGINS` on Heroku to the exact Render URL, for example
`https://futurepathapplication-web.onrender.com`. If you have more than one
allowed site, separate them with commas.

## 5. Final manual test checklist

Run these checks on the deployed URLs.

1. Open the Render frontend.
2. Register a new student. A duplicate email shows "An account already exists
   with this email address. Sign in instead."
3. Try login with an unknown email. Expected error:
   "No account exists with this email address. Check the spelling or create an account."
4. Try login with the right email and wrong password. Expected error:
   "The password is incorrect. Try again or use Forgot password."
5. Click **Forgot password**, enter the registered email, and check the inbox.
   Open the reset link, set a new password, then sign in with it.
   The reset link is single-use, expires in 30 minutes, and all old sessions are revoked.
6. Check that a forgot-password request for an unknown email shows
   "No account exists with this email address."
7. Sign in as the admin using `FUTUREPATH_DEMO_ADMIN_EMAIL` and
   `FUTUREPATH_DEMO_ADMIN_PASSWORD`.
8. Open the student dashboard, edit the profile, upload a PDF/PNG/JPEG under
   10 MB, and create an application request.
9. Check the login session in browser DevTools:
   - The token is in `sessionStorage` under `authToken` and disappears when the tab closes.
   - The stored user has `expiresAt` (8 hours).
   - After logout or expiry the app returns to `/login`.
   - Editing `localStorage` to an invalid value does not crash the app.
10. Pay a request with Stripe test mode. Stripe returns to
    `/student?payment=success&request=...` and then opens the student dashboard.
    The webhook marks the request paid only when the amount and currency match.

## 6. Error format in the API

All API errors now return JSON like:

```json
{
  "status": 401,
  "code": "INVALID_PASSWORD",
  "message": "The password is incorrect. Try again or use Forgot password.",
  "errors": null,
  "timestamp": "2026-12-24T12:00:00"
}
```

Common auth codes:

- `USER_NOT_FOUND`: no account with that email
- `INVALID_PASSWORD`: email exists, password is wrong
- `TWO_FACTOR_REQUIRED`: ask for the 6-digit code
- `INVALID_TWO_FACTOR_CODE`: wrong or expired code
- `EMAIL_ALREADY_EXISTS` and `ID_NUMBER_ALREADY_EXISTS`: registration conflict
- `ACCOUNT_NOT_FOUND` and `ACCOUNT_INACTIVE`: forgot-password cases
- `INVALID_RESET_TOKEN`: reset link is invalid, used, or expired
- `EMAIL_NOT_CONFIGURED` and `EMAIL_SEND_FAILED`: mail settings problem
- `ADMIN_ACCESS_REQUIRED`: student account tried to use admin login
- `RATE_LIMITED`: too many attempts in one minute

## 7. Troubleshooting

- **CORS error in browser:** Set `CORS_ALLOWED_ORIGINS` on Heroku to the exact
  Render URL (include `https://`, no trailing slash), then restart the Heroku dyno.
- **Frontend calls localhost:** `VITE_API_BASE_URL` was missing at build time.
  Set it in Render and redeploy.
- **Forgot password returns `EMAIL_NOT_CONFIGURED`:** set `MAIL_HOST`,
  `MAIL_USERNAME`, `MAIL_PASSWORD`, and `MAIL_FROM` in Heroku. If your SMTP
  provider blocks Heroku outbound SMTP, use a provider that supports SMTP on
  port 587 or an SMTP add-on.
- **Forgot-password email links to localhost:** set `FRONTEND_URL` on Heroku to
  the Render URL.
- **Admin login says account is not found:** confirm both admin environment
  variables are set, then restart the dyno.
- **Database connection fails:** confirm `DATABASE_URL` has the Supabase password
  and `sslmode=require` or that the backend can append it. Test the same URL
  locally with `SPRING_DATASOURCE_URL`.
- **Tables are missing:** set `SPRING_JPA_HIBERNATE_DDL_AUTO=update`, restart,
  then change it back to `validate`.

## 8. Safe push checklist

- `.env`, `.env.local`, `.pem`, `.key`, `target/`, `dist/`, and `node_modules/`
  are ignored by `.gitignore`.
- Never put real passwords, database URLs, Stripe keys, or Twilio tokens in code
  or in this document.
- Before pushing, run `git status` and confirm only intended source/config files
  are staged.
- Push order: commit on `main`, `git push origin main`, then
  `git subtree push --prefix backend heroku main`.
