-- FLOW-03: Hospital Owner branch onboarding, visit metering, and usage alerts.
-- Additive-only migration (no data reset, no destructive changes).
--
-- 1. branch_onboarding: tracks the FLOW-03 atomic branch creation workflow with an
--    immutable admin invitation email persisted server-side. The email is written
--    once at creation and never mutated by checkout, payment, or invitation endpoints.
-- 2. visit_usage_records: idempotent per-consultation visit metering with a unique
--    metering_key to prevent double-counting on retries, webhook replays, or restarts.
-- 3. owner_usage_alerts: threshold and lifecycle alerts with a dedup key for
--    idempotent alert generation across scheduled checks.
-- 4. consultations.previous_consultation_id: links amendment corrections to the
--    original completed consultation so reopening the same encounter does not
--    double-count against the visit allowance.
-- 5. Subscription PENDING status: allows a subscription to exist in a pending
--    state before payment verification activates it.
-- 6. Notification templates for owner alerts.

-- ------------------------------------------------- (1) branch_onboarding ----
CREATE TABLE branch_onboarding (
    id UUID NOT NULL,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    plan_id UUID NOT NULL,
    subscription_id UUID,
    invoice_id UUID,
    payment_id UUID,
    admin_email VARCHAR(255) NOT NULL,
    status VARCHAR(30) NOT NULL,
    branch_name_snapshot VARCHAR(200) NOT NULL,
    plan_name_snapshot VARCHAR(100),
    amount_due NUMERIC(19,4),
    currency_code CHAR(3),
    payment_reference VARCHAR(255),
    invitation_id UUID,
    activated_at TIMESTAMPTZ,
    invited_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    created_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_branch_onboarding PRIMARY KEY (id),
    CONSTRAINT fk_branch_onboarding_organization FOREIGN KEY (organization_id)
        REFERENCES organizations (id) ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_branch_onboarding_branch FOREIGN KEY (branch_id)
        REFERENCES branches (id) ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_branch_onboarding_plan FOREIGN KEY (plan_id)
        REFERENCES plans (id) ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_branch_onboarding_subscription FOREIGN KEY (subscription_id)
        REFERENCES subscriptions (id) ON DELETE SET NULL ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_branch_onboarding_invitation FOREIGN KEY (invitation_id)
        REFERENCES hospital_owner_invitations (id) ON DELETE SET NULL ON UPDATE RESTRICT NOT DEFERRABLE
);

CREATE INDEX ix_branch_onboarding_org_status
    ON branch_onboarding (organization_id, status);
CREATE INDEX ix_branch_onboarding_branch
    ON branch_onboarding (branch_id);
-- One active onboarding per branch (prevents duplicate onboarding for the same branch).
CREATE UNIQUE INDEX uq_branch_onboarding_branch_active
    ON branch_onboarding (branch_id)
    WHERE status NOT IN ('CANCELLED');

-- ------------------------------------------------- (2) visit_usage_records ----
CREATE TABLE visit_usage_records (
    id UUID NOT NULL,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    subscription_id UUID NOT NULL,
    encounter_id UUID NOT NULL,
    metering_key VARCHAR(200) NOT NULL,
    billing_period_start TIMESTAMPTZ,
    billing_period_end TIMESTAMPTZ,
    visit_count INTEGER NOT NULL DEFAULT 1,
    reversal_of UUID,
    metered_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_visit_usage_records PRIMARY KEY (id),
    CONSTRAINT fk_visit_usage_org FOREIGN KEY (organization_id)
        REFERENCES organizations (id) ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_visit_usage_branch FOREIGN KEY (branch_id)
        REFERENCES branches (id) ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_visit_usage_subscription FOREIGN KEY (subscription_id)
        REFERENCES subscriptions (id) ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT uq_visit_usage_metering_key UNIQUE (metering_key),
    CONSTRAINT fk_visit_usage_reversal FOREIGN KEY (reversal_of)
        REFERENCES visit_usage_records (id) ON DELETE SET NULL ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT chk_visit_usage_count CHECK (visit_count >= 0)
);

-- Idempotency: one usage record per encounter per branch (prevents double-counting).
CREATE UNIQUE INDEX uq_visit_usage_encounter_branch
    ON visit_usage_records (encounter_id, branch_id)
    WHERE reversal_of IS NULL;

CREATE INDEX ix_visit_usage_org_branch_metered
    ON visit_usage_records (organization_id, branch_id, metered_at);
CREATE INDEX ix_visit_usage_subscription
    ON visit_usage_records (subscription_id);

-- ------------------------------------------------- (3) owner_usage_alerts ----
CREATE TABLE owner_usage_alerts (
    id UUID NOT NULL,
    organization_id UUID NOT NULL,
    branch_id UUID,
    subscription_id UUID,
    alert_type VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
    title VARCHAR(255) NOT NULL,
    message TEXT NOT NULL,
    threshold_percent INTEGER,
    current_usage_percent INTEGER,
    dedup_key VARCHAR(300) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_owner_usage_alerts PRIMARY KEY (id),
    CONSTRAINT fk_owner_alerts_org FOREIGN KEY (organization_id)
        REFERENCES organizations (id) ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_owner_alerts_branch FOREIGN KEY (branch_id)
        REFERENCES branches (id) ON DELETE SET NULL ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT fk_owner_alerts_subscription FOREIGN KEY (subscription_id)
        REFERENCES subscriptions (id) ON DELETE SET NULL ON UPDATE RESTRICT NOT DEFERRABLE,
    CONSTRAINT uq_owner_usage_alerts_dedup UNIQUE (dedup_key)
);

CREATE INDEX ix_owner_usage_alerts_org_status
    ON owner_usage_alerts (organization_id, status, created_at);
CREATE INDEX ix_owner_usage_alerts_branch
    ON owner_usage_alerts (branch_id);

-- --------------------------------- (4) consultation amendment linkage ----
ALTER TABLE consultations
    ADD COLUMN IF NOT EXISTS previous_consultation_id UUID;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_consultations_previous'
    ) THEN
        ALTER TABLE consultations
            ADD CONSTRAINT fk_consultations_previous
            FOREIGN KEY (previous_consultation_id) REFERENCES consultations (id)
            ON DELETE SET NULL ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS ix_consultations_previous
    ON consultations (previous_consultation_id)
    WHERE previous_consultation_id IS NOT NULL;

-- ------------------------- (5) subscription PENDING status support ----
-- Existing states: TRIAL, ACTIVE, PAUSED, EXPIRED, CANCELLED.
-- PENDING: subscription created as part of branch onboarding, awaiting payment verification.
-- Add PENDING to the partial unique indexes so a pending subscription does not
-- block an existing active subscription, while still preventing duplicate pending ones.

DROP INDEX IF EXISTS uq_subscriptions_organization_branch_active;
CREATE UNIQUE INDEX IF NOT EXISTS uq_subscriptions_organization_branch_active
    ON subscriptions (organization_id, branch_id)
    WHERE branch_id IS NOT NULL AND status IN ('TRIAL', 'ACTIVE');

DROP INDEX IF EXISTS uq_subscriptions_organization_scope_active;
CREATE UNIQUE INDEX IF NOT EXISTS uq_subscriptions_organization_scope_active
    ON subscriptions (organization_id)
    WHERE branch_id IS NULL AND status IN ('TRIAL', 'ACTIVE');

-- Separate unique index: one PENDING subscription per branch max.
CREATE UNIQUE INDEX IF NOT EXISTS uq_subscriptions_branch_pending
    ON subscriptions (organization_id, branch_id)
    WHERE branch_id IS NOT NULL AND status = 'PENDING';

CREATE UNIQUE INDEX IF NOT EXISTS uq_subscriptions_organization_pending
    ON subscriptions (organization_id)
    WHERE branch_id IS NULL AND status = 'PENDING';

-- Lookup index for onboarding.
CREATE INDEX IF NOT EXISTS ix_subscriptions_pending_lookup
    ON subscriptions (organization_id, branch_id, status)
    WHERE status = 'PENDING';

-- -------------------------------------------- (6) notification templates ----
-- Visit usage threshold alerts.
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'c3f4e5d6-7a8b-4c9d-0e1f-2a3b4c5d6e7f', NULL, 'VISIT_USAGE_THRESHOLD', 'EMAIL',
    'Visit usage alert for {{organizationName}} - {{thresholdPercent}}% reached',
    'Visit usage for {{branchName}} has reached {{thresholdPercent}}% of the allowed visits ({{consumed}} of {{allowance}}). Please review your subscription.',
    'en', 'ACTIVE', now(), now()
) ON CONFLICT (id) DO NOTHING;

-- Subscription renewal alerts.
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'd4a5f6e7-8b9c-4d0e-1f2a-3b4c5d6e7f8a', NULL, 'SUBSCRIPTION_RENEWAL_REMINDER', 'EMAIL',
    'Subscription renewal reminder for {{organizationName}}',
    'The subscription for {{branchName}} expires on {{expiryDate}}. Please renew to avoid service interruption.',
    'en', 'ACTIVE', now(), now()
) ON CONFLICT (id) DO NOTHING;

-- Payment failure alerts.
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'e5b6a7f8-9c0d-4e1f-2a3b-4c5d6e7f8a9b', NULL, 'PAYMENT_FAILURE_ALERT', 'EMAIL',
    'Payment failure for {{organizationName}}',
    'A payment of {{amount}} for {{branchName}} has failed. Please retry the payment to activate your subscription.',
    'en', 'ACTIVE', now(), now()
) ON CONFLICT (id) DO NOTHING;

-- Pending invitation alerts.
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'f6c7b8a9-0d1e-4f2a-3b4c-5d6e7f8a9b0c', NULL, 'INVITATION_PENDING_REMINDER', 'EMAIL',
    'Pending invitation for {{organizationName}}',
    'An invitation for {{adminEmail}} to join {{branchName}} is still pending acceptance.',
    'en', 'ACTIVE', now(), now()
) ON CONFLICT (id) DO NOTHING;

-- Invitation acceptance notification.
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'a7d8c9b0-1e2f-4a3b-4c5d-6e7f8a9b0c1d', NULL, 'INVITATION_ACCEPTED_ALERT', 'EMAIL',
    'Invitation accepted for {{organizationName}}',
    'The invitation for {{adminEmail}} has been accepted. {{adminName}} now has access to {{branchName}}.',
    'en', 'ACTIVE', now(), now()
) ON CONFLICT (id) DO NOTHING;
