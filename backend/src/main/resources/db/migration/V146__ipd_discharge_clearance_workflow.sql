ALTER TABLE discharges
    ADD COLUMN effective_discharge_at TIMESTAMPTZ;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM discharges
        WHERE admission_id IS NOT NULL
          AND status IN ('DRAFT', 'FINALIZED')
        GROUP BY admission_id
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Duplicate active/finalized IPD discharge workflows require explicit remediation';
    END IF;
END $$;

CREATE UNIQUE INDEX uq_ipd_effective_discharge_admission
    ON discharges(admission_id)
    WHERE admission_id IS NOT NULL AND status IN ('DRAFT', 'FINALIZED');

CREATE TABLE discharge_clearance_history (
    id UUID PRIMARY KEY,
    clearance_id UUID NOT NULL REFERENCES discharge_clearances(id),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    admission_id UUID NOT NULL REFERENCES admissions(id),
    clearance_type VARCHAR(50) NOT NULL
        CHECK (clearance_type IN ('MEDICAL', 'BILLING')),
    status VARCHAR(30) NOT NULL
        CHECK (status IN ('PENDING', 'CLEARED', 'REJECTED')),
    actor_id UUID,
    reason TEXT,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_discharge_clearance_history_admission
    ON discharge_clearance_history(organization_id, branch_id, admission_id, clearance_type, recorded_at);

CREATE TRIGGER immutable_discharge_clearance_history
    BEFORE UPDATE OR DELETE ON discharge_clearance_history
    FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();

INSERT INTO discharge_clearance_history (
    id, clearance_id, organization_id, branch_id, admission_id, clearance_type,
    status, actor_id, reason, recorded_at
)
SELECT gen_random_uuid(), id, organization_id, branch_id, admission_id, clearance_type,
       status, cleared_by, notes, COALESCE(cleared_at, updated_at, created_at, NOW())
FROM discharge_clearances;

INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), 'IPD_MEDICAL_CLEARANCE_APPROVE', 'Approve IPD Medical Clearance',
       'IPD', 'APPROVE', 'ACTIVE', NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM permissions WHERE code = 'IPD_MEDICAL_CLEARANCE_APPROVE'
);
