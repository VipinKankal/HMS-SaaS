ALTER TABLE branch_onboarding
    ADD COLUMN rejection_source VARCHAR(30),
    ADD COLUMN rejected_at TIMESTAMPTZ;
