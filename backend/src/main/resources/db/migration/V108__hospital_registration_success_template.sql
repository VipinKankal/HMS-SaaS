-- Phase 1: Hospital registration success confirmation email template.
-- Global (organization-agnostic) template used when a hospital is registered.
-- The email states registration success only; it is not an account activation email.
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'c1d2e3f4-5a6b-7c8d-9e0f-1a2b3c4d5e6f', NULL, 'HOSPITAL_REGISTRATION_SUCCESS', 'EMAIL',
    'Hospital Registration Successful - {{hospitalName}}',
    'Hello {{ownerName}},\n\nYour hospital "{{hospitalName}}" (Hospital Code: {{hospitalCode}}) has been registered successfully.\n\nRegistration status: REGISTERED\nSetup status: SETUP_PENDING\n\nPlease proceed to register your Main Branch and invite a Hospital Admin to complete branch setup.\n\nThis email confirms your hospital registration only; no account activation is required at this stage.\n\nThank you,\nHMS SaaS',
    'en', 'ACTIVE', now(), now()
);
