INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
)
SELECT
    'c1d2e3f4-5a6b-7c8d-9e0f-1a2b3c4d5e6f',
    NULL,
    'HOSPITAL_REGISTRATION_SUCCESS',
    'EMAIL',
    'Hospital Registration Successful – Owner Account',
    'Hello {{ownerName}},\n\nHospital registration has been completed successfully.\n\nHospital Name: {{hospitalName}}\nHospital Code: {{hospitalCode}}\nHospital ID: {{hospitalId}}\nAccount Role: HOSPITAL_OWNER\nRegistration Status: COMPLETED\n\nA separate password setup invitation will arrive after Main Branch Setup is complete. This confirmation does not contain a password setup link.\n\nThank you,\nHMS SaaS',
    'en',
    'ACTIVE',
    now(),
    now()
WHERE NOT EXISTS (
    SELECT 1
    FROM notification_templates
    WHERE organization_id IS NULL
      AND code = 'HOSPITAL_REGISTRATION_SUCCESS'
      AND channel = 'EMAIL'
);
