ALTER TABLE institutions
    DROP CONSTRAINT IF EXISTS institutions_type_check;

ALTER TABLE institutions
    ADD CONSTRAINT institutions_type_check
    CHECK (type IN (
        'UNIVERSITY',
        'UNIVERSITY_OF_TECHNOLOGY',
        'TVET_COLLEGE',
        'PUBLIC_TVET_COLLEGE',
        'PRIVATE_HIGHER_EDUCATION_INSTITUTION',
        'PRIVATE_COLLEGE',
        'CAO'
    ));
