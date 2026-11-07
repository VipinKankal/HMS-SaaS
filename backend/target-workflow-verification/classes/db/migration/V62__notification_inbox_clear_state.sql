-- A per-user, per-branch inbox cursor lets users clear historical notifications
-- without deleting another user's records or interfering with delivery retries.
CREATE TABLE notification_inbox_state (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    scope_key VARCHAR(64) NOT NULL,
    cleared_before TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_notification_inbox_state_scope UNIQUE (organization_id, user_id, scope_key)
);

CREATE INDEX ix_notification_inbox_state_lookup
    ON notification_inbox_state (organization_id, user_id, scope_key);
