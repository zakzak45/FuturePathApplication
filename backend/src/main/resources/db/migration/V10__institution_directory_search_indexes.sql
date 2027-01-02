CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_institutions_name_trgm
    ON institutions USING GIN (lower(name) gin_trgm_ops);
CREATE INDEX idx_institutions_code_trgm
    ON institutions USING GIN (lower(code) gin_trgm_ops);
CREATE INDEX idx_institutions_city_trgm
    ON institutions USING GIN (lower(city) gin_trgm_ops);
CREATE INDEX idx_institutions_province_trgm
    ON institutions USING GIN (lower(province) gin_trgm_ops);
