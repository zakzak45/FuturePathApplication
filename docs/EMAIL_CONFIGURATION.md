# Email and business email configuration

All system mail goes through `EmailService`. Sender identity is separate from templates and comes from configuration. The backend uses Spring Mail (`JavaMailSender`) over SMTP.

## Backend environment variables

| Variable | Purpose | Default |
| --- | --- | --- |
| `MAIL_HOST` | SMTP host | empty (email disabled) |
| `MAIL_PORT` | SMTP port | `587` |
| `MAIL_USERNAME` | SMTP login | empty |
| `MAIL_PASSWORD` | SMTP password or app password | empty |
| `MAIL_SMTP_AUTH` | SMTP authentication | `true` |
| `MAIL_SMTP_STARTTLS` | Enable STARTTLS | `true` |
| `MAIL_SMTP_STARTTLS_REQUIRED` | Require STARTTLS (true in `prod`) | `false` |
| `MAIL_SMTP_SSL` | Use SMTPS | `false` |
| `MAIL_CONNECTION_TIMEOUT_MS` | SMTP connect timeout | `10000` |
| `MAIL_TIMEOUT_MS` | SMTP read timeout | `10000` |
| `MAIL_WRITE_TIMEOUT_MS` | SMTP write timeout | `10000` |
| `MAIL_FROM` | Sender email address | `no-reply@futurepath.co.za` |
| `MAIL_FROM_NAME` | Sender display name | `FuturePath Applications` |
| `EMAIL_VERIFICATION_TTL_HOURS` | Verification token lifetime | `24` |
| `FRONTEND_URL` | Public frontend base URL used in verification and reset links | `http://localhost:3000` locally; required in production |
| `SPRING_PROFILES_ACTIVE` | Use `prod` in production | unset |

No SMTP credentials or API keys are stored in source code or `application.yml`.

In production, set `FRONTEND_URL` on the **backend deployment** to the deployed frontend's public HTTPS origin (copy the URL shown for the frontend static site, without a route such as `/verify-email`). The `prod` profile rejects a missing, non-HTTPS, or localhost frontend URL during startup so it cannot issue verification or password-reset links to `localhost:3000`.

For the Heroku backend deployment, set the config variable with the actual frontend origin:

```bash
heroku config:set FRONTEND_URL=https://<your-public-frontend-domain> --app <your-heroku-app-name>
```

Then restart/redeploy the backend and request a new verification email. Existing emails contain the old link and must be resent after changing this setting.

## Business email readiness

The proposed domain addresses (for example `no-reply@futurepathapplication.com`, `support@futurepathapplication.com`) are **not created by this code**. They only work after the domain, mailbox and DNS records are set up with a provider.

Recommended steps for a provider such as Zoho Mail:

1. Create the business mailbox (for example `no-reply@futurepathapplication.com`).
2. Add the provider's DNS records for the domain (MX, SPF, DKIM and DMARC as given by the provider).
3. Enable SMTP access for the mailbox (or create an app-specific password).
4. Set the Heroku config vars:
   - `MAIL_HOST=smtp.zoho.com`
   - `MAIL_PORT=587`
   - `MAIL_USERNAME=no-reply@futurepathapplication.com`
   - `MAIL_PASSWORD=<mailbox or app password>`
   - `MAIL_FROM=no-reply@futurepathapplication.com`
   - `MAIL_FROM_NAME=FuturePath Applications`
   - `MAIL_SMTP_AUTH=true`
   - `MAIL_SMTP_STARTTLS=true`
   - `MAIL_SMTP_STARTTLS_REQUIRED=true`
   - `SPRING_PROFILES_ACTIVE=prod`
5. Restart the backend and confirm the startup log says the email service is configured.

No code change is needed to switch providers or sender addresses; change the environment variables only.

## Templates

All user email uses HTML and plain-text templates in `src/main/resources/email/`:

- `verification.html/.txt` – new account verification.
- `verification-resend.html/.txt` – new verification link.
- `verification-expired.html/.txt` – expired link notice.
- `password-reset.html/.txt` – password reset link (expires in 30 minutes, single use).

Links use `FRONTEND_URL`: `/verify-email?token=...` and `/reset-password?token=...`. Raw tokens are never logged.

## Reliability

- Verification emails are sent asynchronously on a small bounded thread pool (`emailTaskExecutor`).
- Password reset emails are sent on the request thread so a real SMTP failure is reported instead of hidden. The token is created before sending and revoked again if delivery fails. Sending happens outside the database transaction so a slow mail server cannot hold a database connection.
- Failed password reset mail returns HTTP 502 (`EMAIL_SEND_FAILED`) with a clear message. Missing mail configuration in production returns HTTP 503 (`EMAIL_NOT_CONFIGURED`). Neither is reported as HTTP 500.
- Each email is retried once before giving up.
- Password reset has a 60-second per-account cooldown to limit mail flooding; repeat requests still return the generic response.
- Development mode without `MAIL_HOST` logs a warning but never logs tokens or links.
- Production mode without `MAIL_HOST` returns a clear configuration error for password reset requests; verification mail is skipped and logged.
- SMTP failures never break authentication: sign-in, verification and password reset remain available independently of email delivery.
