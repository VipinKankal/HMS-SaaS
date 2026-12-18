ALTER TABLE hospital_settings
    ADD COLUMN IF NOT EXISTS ipd_partial_grace_minutes INTEGER NOT NULL DEFAULT 120;

ALTER TABLE hospital_settings
    ADD CONSTRAINT ck_hospital_settings_ipd_partial_grace_minutes
    CHECK (ipd_partial_grace_minutes >= 0);

ALTER TABLE admissions
    ADD COLUMN IF NOT EXISTS ipd_partial_grace_minutes INTEGER;
