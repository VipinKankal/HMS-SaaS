ALTER TABLE hospital_owner_invitations
    ADD COLUMN branch_id UUID;

CREATE INDEX ix_hospital_owner_invitations_branch_role_status
    ON hospital_owner_invitations (branch_id, role_code, status);
