INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
)
SELECT
    'a1d2c3b4-5e6f-4a7b-8c9d-0e1f2a3b4c5d',
    NULL,
    'HOSPITAL_OWNER_INVITATION',
    'EMAIL',
    'Set Up Your Hospital Owner Account',
    'Hello,\n\nWelcome to {{organizationName}}. Your Main Branch, {{mainBranchName}}, is ready for owner account setup.\n\nHospital URL: {{hospitalUrl}}\nAccount Role: HOSPITAL_OWNER\n\nUse the secure invitation button to create your password. This single-use invitation expires after {{expiresInDays}} days.\n\n{{inviteUrl}}\n\nIf you were not expecting this invitation, you can safely ignore this email.\n\nThank you,\nHMS SaaS',
    'en',
    'ACTIVE',
    now(),
    now()
WHERE NOT EXISTS (
    SELECT 1
    FROM notification_templates
    WHERE organization_id IS NULL
      AND code = 'HOSPITAL_OWNER_INVITATION'
      AND channel = 'EMAIL'
);

