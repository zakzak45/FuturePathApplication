# University application availability and ranking

## Data model

`institutions` (and optionally `institution_courses`) store:
- `application_opening_date` (date)
- `application_closing_date` (date)
- `application_closing_time` (time, optional)
- `application_url`
- `academic_year`
- `application_dates_updated_at`

Course-level dates and URL override the institution values when set. Missing fields inherit from the institution. Missing dates are never assumed to be open.

Admins maintain these values in **Admin dashboard → University application dates**. The backend validates that a closing date is not before an opening date.

## Availability calculation

Implemented in `ApplicationAvailabilityService` with the `Africa/Johannesburg` clock. Frontend components do not compare dates.

- **NOT_YET_OPEN** – today is before the opening date.
- **CLOSED** – the deadline has passed:
  - with a closing time: closing date at that time, South African time.
  - date only: the end of the closing day (next day 00:00 SAST). It is never marked closed at midnight at the start of the closing day.
- **DUE_TODAY** – closing date is today and the deadline has not passed.
- **OPEN** – opening date reached and closing date is still in the future.
- **UNKNOWN** – opening or closing date is missing. Not shown as open.

## Ranking and filtering

Public endpoints:
- `GET /api/institutions/available?studentId=` – ranked `OPEN` and `DUE_TODAY` universities only.
- `GET /api/institutions/upcoming?studentId=` – `NOT_YET_OPEN` universities only.

Ranking order: `DUE_TODAY` first, then earliest closing date, then name. Closed and not-yet-open universities are excluded from the current list.

When `studentId` is provided (owner or admin only), the student's latest request subject marks are used:
- APS is calculated using the institution's verified mark bands, number of subjects to count and Life Orientation rule.
- Courses with verified requirements are hidden when the student does not meet the minimum APS or a subject minimum mark.
- Courses without verified requirements are shown with `eligible: null` ("check requirements") rather than claiming eligibility.
- If verified filtering removes every course for an institution, the institution is omitted from that student's ranked list.

Application links use the course URL, then institution application URL, then official admissions URL.
