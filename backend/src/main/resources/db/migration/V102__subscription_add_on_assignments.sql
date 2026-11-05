CREATE TABLE subscription_add_on_assignments (
    id UUID PRIMARY KEY,
    subscription_id UUID NOT NULL REFERENCES subscriptions(id) ON DELETE RESTRICT,
    add_on_id UUID NOT NULL REFERENCES add_on_plans(id) ON DELETE RESTRICT,
    status VARCHAR(30) NOT NULL,
    price_snapshot NUMERIC(19,4) NOT NULL CHECK (price_snapshot >= 0),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_subscription_add_on_assignment UNIQUE (subscription_id, add_on_id)
);
CREATE INDEX ix_subscription_add_on_addon ON subscription_add_on_assignments(add_on_id);
CREATE INDEX ix_subscription_add_on_active ON subscription_add_on_assignments(add_on_id, status);
