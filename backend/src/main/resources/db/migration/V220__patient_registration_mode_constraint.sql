ALTER TABLE patients
    ADD CONSTRAINT ck_patients_registration_mode
    CHECK (registration_mode IN ('STANDARD', 'EMERGENCY'));
