-- Phase 5: Notification events table for action-required and completed notifications
-- Tracks owner/admin notifications across registration, branch setup, approval and subscription flows

CREATE TABLE notification_events (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    actor_id UUID,
    actor_role VARCHAR(50),
    notification_type VARCHAR(50) NOT NULL,
    template_code VARCHAR(100),
    recipient_email VARCHAR(255),
    recipient_name VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    action_required BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMPTZ,
    correlation_id UUID,
    metadata JSONB,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_notification_events_org
    ON notification_events(organization_id, created_at DESC);

CREATE INDEX IF NOT EXISTS ix_notification_events_branch
    ON notification_events(branch_id, created_at DESC);

CREATE INDEX IF NOT EXISTS ix_notification_events_status
    ON notification_events(status);

CREATE INDEX IF NOT EXISTS ix_notification_events_action_required
    ON notification_events(action_required, created_at DESC)
    WHERE action_required = TRUE;

CREATE INDEX IF NOT EXISTS ix_notification_events_correlation
    ON notification_events(correlation_id);
