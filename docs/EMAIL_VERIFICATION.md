# Email verification

## Registration and verification flow

1. `POST /api/auth/register` validates name, email, password and identity details.
2. If the email is new, the student profile and a `users` row are created with `email_verified = false`.
3. A 256-bit token is generated with `SecureRandom` and only its SHA-256 hash is stored in `email_verification_tokens`.
4. The raw token is placed in a link to `<FRONTEND_URL>/verify-email?token=...` and sent by email asynchronously.
5. The endpoint returns `201` with `verificationRequired: true` and no access token. No session is created.
6. The user opens the link and the frontend calls `POST /api/auth/verify-email` with the token.
7. The backend locks the token row, checks it is unused and not expired, marks it used, sets `email_verified = true`, and removes the user's other tokens.
8. The user can now sign in. Login returns `403 EMAIL_NOT_VERIFIED` for unverified accounts.

In production, configure `FRONTEND_URL` on the backend deployment with the public HTTPS origin of the deployed frontend. The `prod` profile fails startup if this setting is missing, is not HTTPS, or points to localhost. After correcting the deployment setting, restart the backend and resend verification; links already delivered are not rewritten.

## Local development without SMTP

For local development only, set `EMAIL_VERIFICATION_DEV_LINK_ENABLED=true` when email delivery is unavailable. Registration and resend responses then include a `developmentVerificationUrl`, which the login page displays as an activation link. The link is returned only when SMTP is not configured and the `prod`/`production` profile is not active; it is never logged. Keep this option disabled outside local development.

## Token rules

- Tokens are 32 random bytes (Base64 URL, 43 characters). Only the SHA-256 hash is stored.
- Tokens are single use. Reuse returns `INVALID_VERIFICATION_TOKEN`.
- Tokens expire after `EMAIL_VERIFICATION_TTL_HOURS` (default 24). Expired tokens return `VERIFICATION_TOKEN_EXPIRED` and an expiration notice email is sent to the account owner.
- Requesting a new verification email deletes earlier tokens for that user, so only the newest link works.
- Expired and used tokens are purged hourly by a scheduled job.
- Verification URLs and tokens are never written to application logs.

## Resend and enumeration protection

- `POST /api/auth/resend-verification` always returns the same generic message, whether the email is unknown, already verified or unverified. Only active unverified accounts receive an email.
- Registration also returns the same generic response for new and duplicate emails. A duplicate unverified email gets a fresh verification link; a verified duplicate is not emailed.
- Both endpoints are rate limited by IP in `RateLimitFilter` (resend 5/min, verify 20/min).

## Access restrictions

- A user without `email_verified = true` cannot log in and cannot authenticate with any existing bearer session.
- Existing accounts are marked verified by the migration (`email_verified DEFAULT TRUE`); only new registrations start unverified.
- Frontend pages: `/verify-email` handles success, expired links and resend. Login and registration screens explain the pending verification state.

## Email templates

Templates are in `backend/src/main/resources/email/`:
- `verification.html/.txt` – account verification with a button and fallback link.
- `verification-resend.html/.txt` – resending verification instructions.
- `verification-expired.html/.txt` – expired link recovery.

Templates use FuturePath colours and plain-text fallbacks. HTML values are escaped before insertion.
