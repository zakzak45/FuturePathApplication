# Cookies, browser storage and sessions

## What FuturePath uses today

FuturePath sets **no HTTP cookies**. Authentication uses stateless Bearer session tokens (`Authorization: Bearer <token>`).

The only browser storage is strictly necessary:

| Name | Storage | Purpose | Retention |
| --- | --- | --- | --- |
| `authToken` | `sessionStorage` | Sign-in token for API calls | Cleared when the tab closes or on sign-out |
| `user` | `sessionStorage` | Display name and role | Cleared when the tab closes or on sign-out |
| `futurepath_cookie_consent` | `localStorage` | Optional privacy choice, if saved | Until cleared by the user |

No analytics, marketing or tracking storage is used.

## Why not cookies?

The frontend and backend are deployed on different origins. An `HttpOnly` cookie would need `Secure; SameSite=None`, which browsers reject without HTTPS and which still needs a separate CSRF token. The current Bearer design works across origins and avoids cookie-based CSRF. Session tokens are also revoked on the server at sign-out (`POST /api/auth/logout`) and all sessions end after a password reset.

Because authentication is header-based and no cookies are sent, Spring Security keeps CSRF protection disabled and uses `SessionCreationPolicy.STATELESS`. CORS allows only exact configured origins (`CORS_ALLOWED_ORIGINS`).

If the deployment later moves the frontend and backend to one site and cookies are introduced, each cookie must be:

- `HttpOnly` for session or refresh tokens.
- `Secure` in production (HTTPS only).
- `SameSite=Lax` or `Strict` with CSRF tokens enabled.
- Scoped to the smallest cookie path and domain.
- Given the shortest practical expiry.
- Revoked or rotated on logout and password change.

## Consent banner

The banner is hidden because only essential storage is used. `OPTIONAL_STORAGE_IN_USE` in `frontend/src/utils/cookieConsent.js` controls this. Set it to `true` only when a non-essential category is actually added. The cookie preferences dialog and `/cookies` policy page remain available from the footer.

## Email tokens

Verification and password-reset tokens are never stored in cookies or browser storage. They travel in email links and are validated by the backend. Only SHA-256 hashes are stored in the database.
