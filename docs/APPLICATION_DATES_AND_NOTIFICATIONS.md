# Institution application dates and admissions tracking

## Data model

New tables (migration `V4__application_cycles_and_notifications.sql`):

- `institution_application_cycles` – one row per opportunity: institution, academic year, intake (`MAIN`, `MIDYEAR`, `LATE`, `POSTGRADUATE`), optional programme/faculty/campus, opening/closing date and time, timezone (`Africa/Johannesburg`), source URL, application URL, date classification (`VERIFIED`, `EXPECTED`, `HISTORICAL`, `UNVERIFIED`), verification status (`VERIFIED`, `UNVERIFIED`, `PENDING`), source publication date, last checked/updated. A unique `scope_key` blocks duplicate opportunities. Rows are never deleted.
- `application_date_history` – every change with old values, new values, admin user, reason and time.
- `application_verification_log` – one row per automated verification attempt.
- `institution_follows` – user follows an institution, consent time, notification preferences, random unsubscribe token.
- `application_notifications` – notification history; unique `event_key` prevents duplicates.
- `institutions` gains `province`, `website_url`, `registration_source_url`, `registration_verified`. Legacy flat date columns stay as read fallbacks.

Existing institution/course dates are copied into cycles once at startup by `ApplicationCycleService.backfillLegacy()`. Existing IDs and relationships are unchanged.

## Status rules (`ApplicationStatusService`)

Calculated on the server in `Africa/Johannesburg`:

| Status | Meaning |
|---|---|
| `OPEN` | Verified, started, deadline more than 14 days away |
| `CLOSING_SOON` | Verified and 14 days or fewer to deadline |
| `OPENING_SOON` | Verified and opening date 14 days or fewer away |
| `UPCOMING` | Verified and opens later than 14 days |
| `EXPECTED` | Estimated dates from past cycles; never open, never notifies |
| `UNVERIFIED` | Missing, unconfirmed or pending dates |
| `CLOSED` | Deadline passed; stays in history |

A closing date with no time stays open until 23:59:59 SAST on closing day. A closing time is respected exactly. An `EXPECTED` cycle can never return `OPEN`, `CLOSING_SOON`, `OPENING_SOON` or send notifications.

## Endpoints

Public:
- `GET /api/institutions/{id}/applications` – cycles grouped as current, upcoming verified, expected, unannounced, historical.
- `GET /api/institutions/opportunities?type=&province=&academicYear=&intake=&status=&programme=&q=&page=&size=` – active search, closed cycles excluded.
- `GET /api/institutions/available` and `/upcoming` – kept for backward compatibility; now cycle-aware.
- `GET|POST /api/notifications/unsubscribe` – token-only unsubscribe (GET previews, POST confirms).

Student:
- `GET|POST /api/me/follows`, `PUT|DELETE /api/me/follows/{institutionId}`, `GET /api/me/notifications`.

Admin:
- `GET /api/admin/institutions`, `POST /api/admin/institutions/import-registry`.
- `GET /api/admin/admissions/cycles?institutionId=`, `POST /api/admin/admissions/institutions/{id}/cycles`, `PUT /api/admin/admissions/cycles/{id}`.
- `POST /api/admin/admissions/cycles/{id}/verify|correct|unverify`, `GET /api/admin/admissions/cycles/{id}/history`.
- `GET /api/admin/admissions/verification-log`, `POST /api/admin/admissions/sync` (existing).

## Notifications

- Daily job `ApplicationNotificationService.scheduledRun()` (default `0 15 6 * * *`, Africa/Johannesburg).
- Events only for verified cycles: opened, 14-day, 7-day and 1-day reminders, and official deadline change.
- Unique event key = event + cycle + official deadline + user. A deadline change cancels pending reminders for the old deadline and queues one change notice.
- Email includes institution, scope, academic year, intake, closing date/time SAST, official link and unsubscribe link. Templates: `application-opened`, `application-closing`, `application-deadline-changed`.

## Institution registry import

Phases: public TVET colleges (50, from the DHET TVET college list), then registered private higher education institutions (69 entries from the DHET register listing). The import:
- Never overwrites existing IDs or admin-corrected fields.
- Detects duplicates by code and normalised name.
- Validates every link as http/https.
- Leaves websites empty when the official site could not be confirmed.
- Marks private institutions as pending registration review (`registrationVerified = false`).
- Does not reclassify existing universities of technology; that remains an admin task.

Run summary is logged at startup and returned by `POST /api/admin/institutions/import-registry` and shown in the admin panel.

## Configuration

No new required variables. Optional:
- `app.notifications.enabled` (default `true`), `app.notifications.cron` (default `0 15 6 * * *`).
- Existing `app.admissions.discovery.enabled`, `MIN_REQUEST_GAP_MS`-style discovery settings.

## Costs

No new paid services. Email volume now includes application reminders to followers only. Daily verification makes one request per institution with a throttle gap.
