-- Phase 2: Email outbox system for delivery tracking and retries
-- Separate from notification_templates; tracks individual send attempts

CREATE TABLE email_outbox (
    id UUID PRIMARY KEY,
    recipient_email VARCHAR(255) NOT NULL,
    recipient_name VARCHAR(255),
    template_code VARCHAR(100) NOT NULL,
    subject VARCHAR(500),
    body TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED',
    scheduled_at TIMESTAMPTZ NOT NULL,
    sent_at TIMESTAMPTZ,
    correlation_id UUID,
    correlation_type VARCHAR(50),
    organization_id UUID,
    branch_id UUID,
    actor_id UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_email_outbox_status
    ON email_outbox(status);

CREATE INDEX IF NOT EXISTS ix_email_outbox_scheduled_at
    ON email_outbox(scheduled_at);

CREATE INDEX IF NOT EXISTS ix_email_outbox_correlation
    ON email_outbox(correlation_id, correlation_type);

CREATE TABLE email_delivery_attempts (
    id UUID PRIMARY KEY,
    email_outbox_id UUID NOT NULL REFERENCES email_outbox(id) ON DELETE CASCADE,
    attempt_number INTEGER NOT NULL,
    provider_message_id VARCHAR(255),
    provider_response TEXT,
    status VARCHAR(20) NOT NULL,
    error_code VARCHAR(100),
    error_message TEXT,
    attempted_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_email_delivery_attempts_outbox
    ON email_delivery_attempts(email_outbox_id);
