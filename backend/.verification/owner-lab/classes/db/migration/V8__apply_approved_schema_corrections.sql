-- Forward fix: preserve V4/V5 checksums for databases that may already have applied them.
-- Existing rows with a NULL legal_name must be resolved before this migration can complete.
ALTER TABLE hospital_settings
    ALTER COLUMN legal_name SET NOT NULL;

-- D-05 leaves the "usually one profile per user" rule unresolved; remove the unsupported constraint.
ALTER TABLE doctor_profiles
    DROP CONSTRAINT uq_doctor_profiles_user_id;
