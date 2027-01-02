DROP INDEX IF EXISTS uk_institution_cycle_active_scope;

CREATE UNIQUE INDEX uk_institution_cycle_active_scope
    ON institution_application_cycles (
        owner_key,
        application_year,
        intake_year,
        cycle_type,
        lower(cycle_name)
    )
    WHERE archived = FALSE;

INSERT INTO institution_application_cycle_history (
    cycle_id,
    changed_by_user_id,
    change_type,
    previous_values,
    new_values,
    changed_at
)
SELECT id,
       NULL,
       'SYSTEM_CORRECTION',
       json_build_object('applicationYear', application_year)::text,
       json_build_object(
           'applicationYear',
           CASE cycle_name
               WHEN '2026 funding applications' THEN 2025
               WHEN '2027 funding applications' THEN 2026
           END
       )::text,
       CURRENT_TIMESTAMP
FROM institution_application_cycles
WHERE owner_type = 'NSFAS'
  AND cycle_type = 'NSFAS'
  AND (
      (
          application_year = 2026
          AND intake_year = 2026
          AND cycle_name = '2026 funding applications'
          AND opening_date = DATE '2025-09-16'
          AND closing_date = DATE '2025-11-15'
      )
      OR (
          application_year = 2027
          AND intake_year = 2027
          AND cycle_name = '2027 funding applications'
          AND opening_date = DATE '2026-09-18'
          AND closing_date = DATE '2026-10-31'
      )
  );

UPDATE institution_application_cycles
SET application_year = CASE cycle_name
        WHEN '2026 funding applications' THEN 2025
        WHEN '2027 funding applications' THEN 2026
    END,
    updated_at = CURRENT_TIMESTAMP
WHERE owner_type = 'NSFAS'
  AND cycle_type = 'NSFAS'
  AND (
      (
          application_year = 2026
          AND intake_year = 2026
          AND cycle_name = '2026 funding applications'
          AND opening_date = DATE '2025-09-16'
          AND closing_date = DATE '2025-11-15'
      )
      OR (
          application_year = 2027
          AND intake_year = 2027
          AND cycle_name = '2027 funding applications'
          AND opening_date = DATE '2026-09-18'
          AND closing_date = DATE '2026-10-31'
      )
  );

UPDATE institutions
SET city = COALESCE(city, 'Johannesburg'),
    province = COALESCE(province, 'Gauteng'),
    website_url = COALESCE(website_url, 'https://www.wits.ac.za/'),
    application_url = COALESCE(application_url, 'https://www.wits.ac.za/applications/'),
    application_portal_name = COALESCE(application_portal_name, 'Wits online application'),
    official_admissions_url = COALESCE(
        official_admissions_url,
        'https://www.wits.ac.za/undergraduate/apply-to-wits/'
    )
WHERE code = 'WITS'
  AND name = 'University of the Witwatersrand';
