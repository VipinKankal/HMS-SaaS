ALTER TABLE patients ADD COLUMN updated_by UUID REFERENCES users(id);

CREATE TABLE patient_identity_reconciliation_audit (
    id UUID PRIMARY KEY,
    patient_id UUID NOT NULL REFERENCES patients(id),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID REFERENCES branches(id),
    updated_by UUID NOT NULL REFERENCES users(id),
    updated_at TIMESTAMPTZ NOT NULL,
    previous_values JSONB NOT NULL,
    new_values JSONB NOT NULL
);

CREATE INDEX ix_patient_identity_reconciliation_patient_time
    ON patient_identity_reconciliation_audit (patient_id, updated_at DESC);
