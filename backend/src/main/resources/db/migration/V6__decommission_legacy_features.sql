-- DESTRUCTIVE: take and verify a restorable production backup before deployment.
-- Institution/course rows, general details, application links, and request relationships are retained.
-- Registry management/import, opportunity browsing, admissions dates/cycles, APS, bursaries, follows and payments are removed.

UPDATE application_requests
SET status = 'PENDING'
WHERE status = 'PAYMENT_PENDING';

DROP INDEX IF EXISTS idx_application_requests_payment;

DROP TABLE IF EXISTS application_request_bursaries;
DROP TABLE IF EXISTS application_request_subject_marks;
DROP TABLE IF EXISTS bursaries;

DROP TABLE IF EXISTS application_notifications;
DROP TABLE IF EXISTS institution_follows;
DROP TABLE IF EXISTS application_verification_log;
DROP TABLE IF EXISTS application_date_history;
DROP TABLE IF EXISTS institution_application_cycles;
DROP TABLE IF EXISTS application_date_sources;
DROP TABLE IF EXISTS course_subject_requirements;
DROP TABLE IF EXISTS institution_aps_bands;

ALTER TABLE application_requests
    DROP COLUMN IF EXISTS other_bursaries,
    DROP COLUMN IF EXISTS assistance_fee,
    DROP COLUMN IF EXISTS payment_received,
    DROP COLUMN IF EXISTS stripe_session_id;

ALTER TABLE institutions
    DROP COLUMN IF EXISTS aps_rules_verified,
    DROP COLUMN IF EXISTS admissions_source_checked_at,
    DROP COLUMN IF EXISTS admissions_source_status,
    DROP COLUMN IF EXISTS admissions_source_message,
    DROP COLUMN IF EXISTS aps_subjects_to_count,
    DROP COLUMN IF EXISTS life_orientation_counts,
    DROP COLUMN IF EXISTS application_opening_date,
    DROP COLUMN IF EXISTS application_closing_date,
    DROP COLUMN IF EXISTS application_closing_time,
    DROP COLUMN IF EXISTS academic_year,
    DROP COLUMN IF EXISTS application_dates_updated_at,
    DROP COLUMN IF EXISTS application_dates_verified,
    DROP COLUMN IF EXISTS application_dates_source_url,
    DROP COLUMN IF EXISTS application_dates_verified_at;

ALTER TABLE institution_courses
    DROP COLUMN IF EXISTS minimum_aps,
    DROP COLUMN IF EXISTS official_source_url,
    DROP COLUMN IF EXISTS requirements_verified,
    DROP COLUMN IF EXISTS requirements_source_checked_at,
    DROP COLUMN IF EXISTS application_opening_date,
    DROP COLUMN IF EXISTS application_closing_date,
    DROP COLUMN IF EXISTS application_closing_time,
    DROP COLUMN IF EXISTS application_dates_verified,
    DROP COLUMN IF EXISTS application_dates_source_url,
    DROP COLUMN IF EXISTS application_dates_verified_at;
