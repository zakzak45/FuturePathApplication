# University application availability and ranking

## Data model

`institution_application_cycles` is the primary store for year-specific application opportunities:
- Academic year, intake, optional programme/faculty/campus scope
- Opening/closing dates, official source and application URLs
- Date classification, verification status, check time and update time

`institutions` (and optionally `institution_courses`) retain legacy fields:
- `application_opening_date` (date)
- `application_closing_date` (date)
- `application_closing_time` (time, optional)
- `application_url`
- `academic_year`
- `application_dates_updated_at`, `application_dates_verified`, `application_dates_verified_at`, `application_dates_source_url`

Course-level dates and URL override the institution values when set. Missing fields inherit from the institution. Programme-level dates are respected wherever the source provides them (for example closing-date columns in official course tables).

`application_date_sources` keeps automated-check outcomes. `application_date_history` keeps before/after cycle values for imports and admin changes.

## Automated discovery

`ApplicationDateDiscoveryService` runs on a Spring schedule (daily by default) and can be triggered by an admin for a chosen academic year. It:

1. Reads only HTTPS pages on the institution's official domain.
2. Checks `robots.txt` first and never bypasses access restrictions or HTTP 401/403 responses.
3. Uses short connect/read timeouts, a 2 MB response cap, one request at a time with a minimum gap, and a clear User-Agent.
4. Extracts dates only when a date appears in the same sentence as an explicit opening or closing keyword. Year-specific checks also require the official page to identify the requested academic year; the date itself may be in the preceding calendar year.
5. Treats multiple conflicting dates, unlabelled dates or missing closing dates as `UNVERIFIED` and does not overwrite existing verified data.
6. Records the source URL, check time and result in `application_date_sources`. A successful year-specific check creates or updates the matching `MAIN` cycle and records cycle history.
7. Keeps existing data and records a failure when a site is unavailable.

`OfficialAdmissionsCatalogSyncService` also imports course listings and any programme-level opening/closing dates shown in official tables.

The Admin dashboard includes an institutions/admissions panel. “Import institutions + 2027 baseline” imports the curated institution registry and the local 2027 calendar dataset (2027 academic cycle, with dates that were published/opened during 2026). These imported cycle dates are `UNVERIFIED` and never count as officially verified. The baseline includes 26 universities and 50 public TVET colleges; TVET opening dates that only specify a month remain unset, while the stated 30 September 2026 deadline is retained.

“Verify [year] from official sites” scrapes configured HTTPS institution pages in real time. Only a clear announcement for the selected academic year updates that cycle; conflicting, missing or different-year information leaves cycle dates unchanged. Administrators can also create, correct, verify and unverify individual cycles, with audit history.

The scheduled discovery continues to update legacy institution-level fields. Use the year-specific admin action to update academic-year cycles.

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
- `POST /api/admin/admissions/sync?academicYear=2027` – run a year-specific official-source check and update matching cycles only when the page explicitly identifies that year. Omitting the year retains the legacy discovery behavior.
- `POST /api/admin/admissions/calendar/2027/import` – import the local 2027 baseline as expected/unverified data; officially verified cycles are preserved.
- `GET/POST/PUT /api/admin/admissions/cycles...` – list and manage year-specific cycles; changes are audited.
- `POST /api/admin/institutions/import-registry` – import the curated school directory. This is separate from scraping admissions dates.
