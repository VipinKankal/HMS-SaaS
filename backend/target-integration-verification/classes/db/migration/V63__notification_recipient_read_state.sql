-- Broadcast notification rows can be visible to multiple recipients. Keep read state private
-- to the authenticated recipient instead of mutating the shared notification row.
CREATE TABLE notification_user_read_state (
    notification_id UUID NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    read_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_notification_user_read_state PRIMARY KEY (notification_id, user_id)
);

CREATE INDEX ix_notification_user_read_state_recipient
    ON notification_user_read_state (organization_id, user_id, read_at DESC);
