ALTER TABLE lab_test_categories
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

ALTER TABLE sample_types
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

ALTER TABLE radiology_modalities
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

ALTER TABLE radiology_procedure_categories
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

ALTER TABLE clinical_equipment
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS ix_lab_test_categories_org_deleted
    ON lab_test_categories (organization_id, deleted_at);

CREATE INDEX IF NOT EXISTS ix_sample_types_org_deleted
    ON sample_types (organization_id, deleted_at);

CREATE INDEX IF NOT EXISTS ix_radiology_modalities_branch_deleted
    ON radiology_modalities (branch_id, deleted_at);

CREATE INDEX IF NOT EXISTS ix_radiology_categories_org_deleted
    ON radiology_procedure_categories (organization_id, deleted_at);

CREATE INDEX IF NOT EXISTS ix_clinical_equipment_branch_deleted
    ON clinical_equipment (branch_id, discipline, deleted_at);
