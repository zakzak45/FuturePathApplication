ALTER TABLE application_request_courses
    ADD COLUMN IF NOT EXISTS preference_order INTEGER;

UPDATE application_request_courses current_preference
SET preference_order = (
    SELECT COUNT(*)
    FROM application_request_courses earlier_preference
    WHERE earlier_preference.request_id = current_preference.request_id
      AND earlier_preference.course_id < current_preference.course_id
)
WHERE current_preference.preference_order IS NULL;
