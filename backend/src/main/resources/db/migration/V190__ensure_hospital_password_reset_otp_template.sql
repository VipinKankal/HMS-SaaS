INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
)
SELECT
    '6954b683-11a3-47d1-a51c-ef72a8c252ad',
    NULL,
    'HOSPITAL_PASSWORD_RESET_OTP',
    'EMAIL',
    'Hospital password reset code',
    'Hi {{firstName}}, your hospital password reset code is {{otp}}. It expires in {{expiresInMinutes}} minutes. If you did not request this, ignore this email.',
    'en',
    'ACTIVE',
    now(),
    now()
WHERE NOT EXISTS (
    SELECT 1
    FROM notification_templates
    WHERE organization_id IS NULL
      AND code = 'HOSPITAL_PASSWORD_RESET_OTP'
      AND channel = 'EMAIL'
);
