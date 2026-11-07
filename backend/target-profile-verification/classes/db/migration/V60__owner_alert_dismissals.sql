CREATE TABLE owner_alert_dismissals (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    owner_user_id UUID NOT NULL,
    alert_key VARCHAR(512) NOT NULL,
    dismissed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_owner_alert_dismissal UNIQUE (organization_id, owner_user_id, alert_key)
);

CREATE INDEX idx_owner_alert_dismissals_scope
    ON owner_alert_dismissals (organization_id, owner_user_id);
