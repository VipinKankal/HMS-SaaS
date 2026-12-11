CREATE TABLE email_change_requests (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    organization_id UUID NULL,
    branch_id UUID NULL,
    current_email VARCHAR(255) NOT NULL,
    requested_email VARCHAR(255) NOT NULL,
    verification_token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(30) NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    resend_count INTEGER NOT NULL DEFAULT 0,
    last_sent_at TIMESTAMPTZ NULL,
    request_source VARCHAR(30) NOT NULL,
    initiating_admin_id UUID NULL,
    created_at TIMESTAMPTZ NOT NULL,
    verified_at TIMESTAMPTZ NULL,
    completed_at TIMESTAMPTZ NULL,
    cancelled_at TIMESTAMPTZ NULL,
    CONSTRAINT pk_email_change_requests PRIMARY KEY (id),
    CONSTRAINT uq_email_change_requests_token UNIQUE (verification_token_hash),
    CONSTRAINT fk_email_change_requests_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_email_change_requests_admin FOREIGN KEY (initiating_admin_id) REFERENCES users (id)
);

CREATE UNIQUE INDEX uq_email_change_requests_active_user
    ON email_change_requests (user_id)
    WHERE status IN ('PENDING', 'SENT');

CREATE INDEX ix_email_change_requests_user_created
    ON email_change_requests (user_id, created_at DESC);

CREATE INDEX ix_email_change_requests_requested_email
    ON email_change_requests (lower(requested_email), status);

INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES
(
    'd3f6a1e2-4b7c-4d98-a123-58f21c7e1001', NULL,
    'EMAIL_CHANGE_VERIFY', 'EMAIL',
    'Verify your new HMS SaaS email',
    'Hi {{firstName}}, verify {{newEmail}} for your HMS SaaS account by using this secure link within 15 minutes: {{verificationUrl}}. If you did not request this change, ignore this email.',
    'en', 'ACTIVE', now(), now()
),
(
    'd3f6a1e2-4b7c-4d98-a123-58f21c7e1002', NULL,
    'EMAIL_CHANGE_COMPLETED', 'EMAIL',
    'Your HMS SaaS email has changed',
    'Hi {{firstName}}, your HMS SaaS login email has been changed to {{newEmail}}. If you did not make this change, contact your hospital administrator or platform support immediately.',
    'en', 'ACTIVE', now(), now()
),
(
    'd3f6a1e2-4b7c-4d98-a123-58f21c7e1003', NULL,
    'EMAIL_CHANGE_OLD_NOTICE', 'EMAIL',
    'HMS SaaS email change completed',
    'Hi {{firstName}}, the login email for your HMS SaaS account was changed from {{oldEmail}} to {{newEmail}}. If you did not authorize this change, contact support immediately.',
    'en', 'ACTIVE', now(), now()
),
(
    'd3f6a1e2-4b7c-4d98-a123-58f21c7e1004', NULL,
    'STAFF_EMAIL_CHANGE_NOTICE', 'EMAIL',
    'Email change requested for your HMS SaaS account',
    'Hi {{firstName}}, {{initiatorName}} requested verification of a new login email: {{newEmail}}. Use the verification link within 15 minutes. {{verificationUrl}}',
    'en', 'ACTIVE', now(), now()
);
