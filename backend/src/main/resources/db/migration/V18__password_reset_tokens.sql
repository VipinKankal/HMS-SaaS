-- SEC-020: self-service password reset.
-- A one-time bearer token is issued for the account's email, stored SHA-256 hashed.
-- Raw tokens are never persisted (spec 38). Rendering happens in the PASSWORD_RESET
-- email template; only the reset link (carrying the raw token) is delivered to the
-- recipient through the notification pipeline.

CREATE TABLE password_reset_tokens (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_password_reset_tokens PRIMARY KEY (id),
    CONSTRAINT uq_password_reset_tokens_hash UNIQUE (token_hash)
);

CREATE INDEX ix_password_reset_tokens_user_expires
    ON password_reset_tokens (user_id, expires_at);

ALTER TABLE password_reset_tokens
    ADD CONSTRAINT fk_password_reset_tokens_user
    FOREIGN KEY (user_id) REFERENCES users (id);

-- Global (organization-agnostic) email template used by the reset flow.
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'f4c9e7a2-3b1d-4a0e-9c5a-6d2e7f8a9b01', NULL, 'PASSWORD_RESET', 'EMAIL',
    'Password reset requested',
    'Hi {{firstName}}, a password reset was requested for your account. Use the link below within the next {{expiresInMinutes}} minutes to choose a new password. If you did not request this, you can safely ignore this email. {{resetUrl}}',
    'en', 'ACTIVE', now(), now()
);