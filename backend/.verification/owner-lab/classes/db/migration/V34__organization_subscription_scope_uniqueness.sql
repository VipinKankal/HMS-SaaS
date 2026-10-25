-- One active or trial organization-level subscription is permitted per organization.
-- Branch-scoped uniqueness is enforced separately by V33.
CREATE UNIQUE INDEX IF NOT EXISTS uq_subscriptions_organization_scope_active
    ON subscriptions (organization_id)
    WHERE branch_id IS NULL AND status IN ('TRIAL', 'ACTIVE');
