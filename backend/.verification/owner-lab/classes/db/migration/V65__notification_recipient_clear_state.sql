-- Individual clears are recipient-specific, including notifications shared with multiple users.
CREATE TABLE notification_user_clear_state (
    notification_id UUID NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    organization_id UUID REFERENCES organizations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    cleared_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_notification_user_clear_state PRIMARY KEY (notification_id, user_id)
);

CREATE INDEX ix_notification_user_clear_state_recipient
    ON notification_user_clear_state (organization_id, user_id, cleared_at DESC);
