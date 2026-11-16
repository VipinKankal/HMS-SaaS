-- Phase 3: Subscription activation on first authorized Admin login
-- Records activation date once; subsequent logins do not reset it

CREATE TABLE subscription_activations (
    id UUID PRIMARY KEY,
    subscription_id UUID NOT NULL REFERENCES subscriptions(id) ON DELETE CASCADE,
    organization_id UUID NOT NULL,
    branch_id UUID,
    activated_by_user_id UUID NOT NULL,
    activated_at TIMESTAMPTZ NOT NULL,
    first_login_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_subscription_activations_subscription
    ON subscription_activations(subscription_id);

CREATE INDEX IF NOT EXISTS ix_subscription_activations_org
    ON subscription_activations(organization_id);
