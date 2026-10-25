-- Hospital-owner branch submissions are reviewed by a Super Admin before activation.
ALTER TABLE branch_onboarding
    ADD COLUMN IF NOT EXISTS reviewed_by UUID NULL,
    ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(500) NULL;

CREATE INDEX IF NOT EXISTS ix_branch_onboarding_pending_approval
    ON branch_onboarding (status, created_at DESC)
    WHERE status = 'PENDING_APPROVAL';
