-- Additive workflow metadata for branch verification, manual payment review and interest decisions.
ALTER TABLE branch_onboarding
    ADD COLUMN IF NOT EXISTS visit_required BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS assigned_verification_person VARCHAR(200),
    ADD COLUMN IF NOT EXISTS verified_capacity INTEGER,
    ADD COLUMN IF NOT EXISTS verification_report TEXT,
    ADD COLUMN IF NOT EXISTS recommended_plan_id UUID,
    ADD COLUMN IF NOT EXISTS payment_receipt_reference VARCHAR(500),
    ADD COLUMN IF NOT EXISTS payment_submitted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS payment_verified_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS payment_verified_by UUID,
    ADD COLUMN IF NOT EXISTS payment_verification_notes VARCHAR(2000),
    ADD COLUMN IF NOT EXISTS client_interest_status VARCHAR(30) NOT NULL DEFAULT 'INTERESTED',
    ADD COLUMN IF NOT EXISTS client_interest_reason VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS onboarding_status VARCHAR(30) NOT NULL DEFAULT 'IN_PROGRESS';

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_branch_onboarding_recommended_plan') THEN
        ALTER TABLE branch_onboarding ADD CONSTRAINT fk_branch_onboarding_recommended_plan
            FOREIGN KEY (recommended_plan_id) REFERENCES plans(id) ON DELETE SET NULL;
    END IF;
END $$;

-- Start dates are intentionally blank until a branch-scoped Hospital Admin's first successful login.
ALTER TABLE subscriptions ALTER COLUMN start_at DROP NOT NULL;

ALTER TABLE saas_payments
    ADD COLUMN IF NOT EXISTS receipt_reference VARCHAR(500),
    ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS verified_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS verified_by UUID,
    ADD COLUMN IF NOT EXISTS verification_notes VARCHAR(2000);

CREATE INDEX IF NOT EXISTS ix_branch_onboarding_visit_required
    ON branch_onboarding (visit_required, visit_status, created_at);
