CREATE SEQUENCE IF NOT EXISTS lab_test_category_code_seq START WITH 1;
CREATE SEQUENCE IF NOT EXISTS sample_type_code_seq START WITH 1;
CREATE SEQUENCE IF NOT EXISTS radiology_modality_code_seq START WITH 1;
CREATE SEQUENCE IF NOT EXISTS radiology_procedure_category_code_seq START WITH 1;
CREATE SEQUENCE IF NOT EXISTS clinical_equipment_code_seq START WITH 1;

SELECT setval('sample_type_code_seq',
              coalesce((SELECT max(substring(code FROM 3)::integer)
                        FROM sample_types WHERE code ~ '^LS[0-9]+$'), 0) + 1,
              false);
SELECT setval('radiology_modality_code_seq',
              coalesce((SELECT max(substring(code FROM 3)::integer)
                        FROM radiology_modalities WHERE code ~ '^RM[0-9]+$'), 0) + 1,
              false);
SELECT setval('radiology_procedure_category_code_seq',
              coalesce((SELECT max(substring(code FROM 3)::integer)
                        FROM radiology_procedure_categories WHERE code ~ '^RC[0-9]+$'), 0) + 1,
              false);

ALTER TABLE lab_test_categories
    ADD COLUMN IF NOT EXISTS code VARCHAR(50),
    ADD COLUMN IF NOT EXISTS description VARCHAR(500),
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT now();

WITH numbered_categories AS (
    SELECT id, row_number() OVER (ORDER BY organization_id, name) AS row_number
    FROM lab_test_categories
    WHERE code IS NULL
)
UPDATE lab_test_categories category
SET code = 'LC' || lpad(numbered_categories.row_number::text, 3, '0')
FROM numbered_categories
WHERE category.id = numbered_categories.id;

SELECT setval('lab_test_category_code_seq',
              coalesce((SELECT max(substring(code FROM 3)::integer)
                        FROM lab_test_categories WHERE code ~ '^LC[0-9]+$'), 0) + 1,
              false);

ALTER TABLE lab_test_categories
    ALTER COLUMN code SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_lab_test_category_org_code
    ON lab_test_categories(organization_id, code);

ALTER TABLE sample_types
    ADD COLUMN IF NOT EXISTS description VARCHAR(500);

ALTER TABLE radiology_modalities
    ADD COLUMN IF NOT EXISTS description VARCHAR(500);

ALTER TABLE lab_test_masters
    ADD COLUMN IF NOT EXISTS priority VARCHAR(30);

CREATE TABLE clinical_equipment (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    discipline VARCHAR(20) NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(200) NOT NULL,
    equipment_type VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_clinical_equipment_org_code UNIQUE (organization_id, code),
    CONSTRAINT chk_clinical_equipment_discipline CHECK (discipline IN ('LABORATORY', 'RADIOLOGY')),
    CONSTRAINT chk_clinical_equipment_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);
CREATE INDEX ix_clinical_equipment_branch_discipline
    ON clinical_equipment(branch_id, discipline, status);

CREATE TABLE user_profile_settings (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID REFERENCES branches(id),
    gender VARCHAR(30),
    date_of_birth DATE,
    alternate_mobile VARCHAR(30),
    alternate_email VARCHAR(255),
    residential_address VARCHAR(1000),
    emergency_contact VARCHAR(500),
    designation VARCHAR(100),
    employment_type VARCHAR(30),
    joining_date DATE,
    preferred_language VARCHAR(50),
    time_zone VARCHAR(100),
    date_format VARCHAR(30),
    profile_photo_storage_key VARCHAR(500),
    profile_photo_mime_type VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
