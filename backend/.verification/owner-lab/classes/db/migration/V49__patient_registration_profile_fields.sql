ALTER TABLE patients
    ALTER COLUMN last_name DROP NOT NULL,
    ADD COLUMN branch_id UUID,
    ADD COLUMN registered_by UUID,
    ADD COLUMN estimated_age_years INTEGER,
    ADD COLUMN address_line VARCHAR(300),
    ADD COLUMN city VARCHAR(120),
    ADD COLUMN state VARCHAR(120),
    ADD COLUMN pin_code VARCHAR(20),
    ADD COLUMN emergency_contact_name VARCHAR(150),
    ADD COLUMN emergency_contact_number VARCHAR(30),
    ADD COLUMN emergency_contact_relationship VARCHAR(50),
    ADD COLUMN guardian_name VARCHAR(150),
    ADD COLUMN registration_path VARCHAR(30) NOT NULL DEFAULT 'NON_ABHA';

ALTER TABLE patients ADD CONSTRAINT chk_patient_estimated_age CHECK (estimated_age_years IS NULL OR estimated_age_years BETWEEN 0 AND 130);
CREATE INDEX idx_patients_organization_branch ON patients(organization_id, branch_id);
