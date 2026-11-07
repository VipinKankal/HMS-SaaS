ALTER TABLE hospital_owner_invitations
    ADD COLUMN resend_count INTEGER NOT NULL DEFAULT 0;
