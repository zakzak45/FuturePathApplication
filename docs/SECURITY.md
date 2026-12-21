# FuturePath Security

## Authentication

- Email and password login.
- Optional two-factor authentication using TOTP (authenticator apps).
- Admins can use `/api/auth/admin/login`.

## Password Reset

- A reset request creates a random, single-use token that expires after 30 minutes. Only a SHA-256 hash of the token is stored.
- Reset links are sent by email when SMTP is configured (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `FRONTEND_URL`).
- If SMTP is not configured, the reset link is written to the backend log for development.
- A successful reset revokes all active sessions for that account.
- The forgot-password response is always the same, so it does not reveal whether an email is registered.

## Input Validation

- South African ID numbers must be 13 digits with a valid date of birth, citizenship digit, and Luhn checksum.
- Passport numbers must be 6 to 20 letters or numbers.
- Phone numbers must be valid South African numbers and are stored in local format (0XXXXXXXXX).
- Passwords must be at least 8 characters.

## Authorization

- Roles: STUDENT, ADMIN.
- Students can only access their own profiles and documents.
- Admins can review all requests and documents.

## Data Protection

- Passwords hashed with BCrypt.
- Session tokens hashed and time-limited.
- Sensitive learner data is not exposed to unauthorized users.

## Two-Factor Authentication

1. Call `POST /api/auth/2fa/setup` while authenticated.
2. Scan the returned `otpAuthUri` with an authenticator app.
3. Call `POST /api/auth/2fa/verify` with the 6-digit code to enable.
4. On later logins, provide `twoFactorCode` in the login request.
5. Call `POST /api/auth/2fa/disable` with a valid code to disable.
