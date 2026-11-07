ALTER TABLE hospital_owner_invitations
    ADD COLUMN IF NOT EXISTS branch_id UUID;

CREATE INDEX IF NOT EXISTS ix_hospital_owner_invitations_branch_role_status
    ON hospital_owner_invitations (branch_id, role_code, status);
