ALTER TABLE password_reset_tokens
    ADD COLUMN otp_hash VARCHAR(100),
    ADD COLUMN otp_expires_at TIMESTAMPTZ,
    ADD COLUMN last_sent_at TIMESTAMPTZ,
    ADD COLUMN verified_at TIMESTAMPTZ,
    ADD COLUMN otp_attempts INTEGER NOT NULL DEFAULT 0;

INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    '6954b683-11a3-47d1-a51c-ef72a8c252ad', NULL, 'HOSPITAL_PASSWORD_RESET_OTP', 'EMAIL',
    'Hospital password reset code',
    'Hi {{firstName}}, your hospital password reset code is {{otp}}. It expires in {{expiresInMinutes}} minutes. If you did not request this, ignore this email.',
    'en', 'ACTIVE', now(), now()
);
