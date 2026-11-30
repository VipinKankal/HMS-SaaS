CREATE TABLE discharge_clearances (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    admission_id UUID NOT NULL,
    clearance_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    cleared_by UUID,
    cleared_at TIMESTAMPTZ,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_discharge_clearance_org FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT fk_discharge_clearance_admission FOREIGN KEY (admission_id) REFERENCES admissions(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uq_discharge_clearance_type ON discharge_clearances(admission_id, clearance_type);
CREATE INDEX idx_discharge_clearance_org ON discharge_clearances(organization_id, branch_id);
