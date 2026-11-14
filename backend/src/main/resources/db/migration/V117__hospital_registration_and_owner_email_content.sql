UPDATE notification_templates
SET subject_template = 'Hospital Registration Successful – Owner Account',
    body_template = 'Hello {{ownerName}},\n\nHospital registration has been completed successfully.\n\nHospital Name: {{hospitalName}}\nHospital Code: {{hospitalCode}}\nHospital ID: {{hospitalId}}\nAccount Role: HOSPITAL_OWNER\nRegistration Status: COMPLETED\n\nA separate password setup invitation will arrive after Main Branch Setup is complete. This confirmation does not contain a password setup link.\n\nThank you,\nHMS SaaS',
    updated_at = now()
WHERE organization_id IS NULL AND code = 'HOSPITAL_REGISTRATION_SUCCESS' AND channel = 'EMAIL';

UPDATE notification_templates
SET subject_template = 'Set Up Your Hospital Owner Account',
    body_template = 'Hello,\n\nWelcome to {{organizationName}}. Your Main Branch, {{mainBranchName}}, is ready for owner account setup.\n\nHospital URL: {{hospitalUrl}}\nAccount Role: HOSPITAL_OWNER\n\nUse the secure invitation button to create your password. This single-use invitation expires after {{expiresInDays}} days.\n\n{{inviteUrl}}\n\nIf you were not expecting this invitation, you can safely ignore this email.\n\nThank you,\nHMS SaaS',
    updated_at = now()
WHERE organization_id IS NULL AND code = 'HOSPITAL_OWNER_INVITATION' AND channel = 'EMAIL';
