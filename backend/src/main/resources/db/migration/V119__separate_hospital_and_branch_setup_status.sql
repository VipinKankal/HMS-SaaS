-- Keep setup completion independent from organization/branch activation and approval.
ALTER TABLE organizations
    ADD COLUMN IF NOT EXISTS registration_status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED',
    ADD COLUMN IF NOT EXISTS hospital_setup_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_SETUP';

UPDATE organizations o
SET hospital_setup_status = 'COMPLETED'
WHERE EXISTS (
    SELECT 1
    FROM branches b
    WHERE b.organization_id = o.id
      AND b.is_main_branch = TRUE
);

ALTER TABLE branches
    ADD COLUMN IF NOT EXISTS setup_status VARCHAR(30) NOT NULL DEFAULT 'SETUP_COMPLETED';

CREATE INDEX IF NOT EXISTS ix_organizations_hospital_setup_status
    ON organizations(hospital_setup_status);

CREATE INDEX IF NOT EXISTS ix_branches_setup_status
    ON branches(setup_status);
