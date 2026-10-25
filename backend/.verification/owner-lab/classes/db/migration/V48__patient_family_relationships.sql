CREATE TABLE patient_family_relationships (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    patient_id UUID NOT NULL REFERENCES patients(id),
    related_patient_id UUID NOT NULL REFERENCES patients(id),
    relationship_type VARCHAR(30) NOT NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED',
    created_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_patient_family_not_self CHECK (patient_id <> related_patient_id),
    CONSTRAINT uq_patient_family_relationship UNIQUE (organization_id, patient_id, related_patient_id, relationship_type)
);

CREATE INDEX idx_patient_family_relationship_patient ON patient_family_relationships(organization_id, patient_id);
CREATE INDEX idx_patient_family_relationship_related ON patient_family_relationships(organization_id, related_patient_id);
