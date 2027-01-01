# University application availability and ranking

## Data model

`institutions` (and optionally `institution_courses`) store:
- `application_opening_date` (date)
- `application_closing_date` (date)
- `application_closing_time` (time, optional)
- `application_url`
- `academic_year`
- `application_dates_updated_at`, `application_dates_verified`, `application_dates_verified_at`, `application_dates_source_url`

Course-level dates and URL override the institution values when set. Missing fields inherit from the institution. Programme-level dates are respected wherever the source provides them (for example closing-date columns in official course tables).

`application_date_sources` keeps a history of every automated check and admin override: source URL, source type, verification status, discovered dates, message, whether it was applied, and the check time.

## Automated discovery

`ApplicationDateDiscoveryService` runs on a Spring schedule (daily by default) and can be triggered by an admin. It:

1. Reads only HTTPS pages on the institution's official domain.
2. Checks `robots.txt` first and never bypasses access restrictions or HTTP 401/403 responses.
3. Uses short connect/read timeouts, a 2 MB response cap, one request at a time with a minimum gap, and a clear User-Agent.
4. Extracts dates only when a date appears in the same sentence as an explicit opening or closing keyword. It never invents or estimates dates.
5. Treats multiple conflicting dates, unlabelled dates or missing closing dates as `UNVERIFIED` and does not overwrite existing verified data.
6. Records the source URL, check time and result in `application_date_sources`.
7. Keeps existing data and records a failure when a site is unavailable.

`OfficialAdmissionsCatalogSyncService` also imports course listings and any programme-level opening/closing dates shown in official tables.

Discovery is **student-portal only**. The Admin dashboard has no university or institution management section and administrators do not enter application dates. Students see verified open and upcoming opportunities, with dates, status, application information and a direct link to the official application page, in their student portal (`StudentDashboard`).

The discovery runs automatically on its schedule. Administrators can still view discovered opportunities and history through the API endpoints listed below, but there is no management interface in the Admin dashboard.

Configuration: `app.admissions.discovery.enabled` (default `true`), `interval-ms` (default `86400000`), `initial-delay-ms`, `min-request-gap-ms` (default `1000`).

## Availability calculation

Implemented in `ApplicationAvailabilityService` with the `Africa/Johannesburg` clock. Frontend components do not compare dates.

- **OPEN** – verified opening date reached and the verified closing deadline has not passed.
- **DUE_TODAY** – a refinement of `OPEN` where the verified closing date is today and the deadline has not passed.
- **UPCOMING** – the verified opening date is in the future.
- **CLOSED** – the verified closing deadline has passed:
  - with a closing time: closing date at that time, South African time.
  - date only: the end of the closing day (next day 00:00 SAST).
- **UNVERIFIED** – dates are missing, not verified, or the opening date is unknown. Never shown as open.

## Ranking and filtering

Public endpoints:
- `GET /api/institutions/available?studentId=` – ranked `OPEN` and `DUE_TODAY` opportunities only (universities, universities of technology, TVET colleges and the CAO).
- `GET /api/institutions/upcoming?studentId=` – `UPCOMING` opportunities only.

Only open opportunities with verified dates and a valid `http`/`https` application link are displayed. Closed and unverified opportunities are excluded from the open list. A university with some programmes open and others closed keeps only the open programmes.

Ranking order: `DUE_TODAY` first, then earliest closing date, then name.

When `studentId` is provided (owner or admin only), the student's latest request subject marks are used:
- APS is calculated using the institution's verified mark bands, number of subjects to count and Life Orientation rule.
- Courses with verified requirements are hidden when the student does not meet the minimum APS or a subject minimum mark.
- Courses without verified requirements are shown with `eligible: null` ("check requirements") rather than claiming eligibility.
- If verified filtering removes every course for an institution, the institution is omitted from that student's ranked list.

Application links use the course URL, then institution application URL, then official admissions URL.

## Admin endpoints

- `GET /api/admin/admissions/opportunities` – discovered opportunities with status, verification and source details.
- `GET /api/admin/admissions/history?institutionId=` – recent checks, failures and overrides.
- `POST /api/admin/admissions/sync` – run a discovery check now.
- `PUT /api/institutions/{id}` – API-level date override, recorded in history. Not exposed in the Admin dashboard.
