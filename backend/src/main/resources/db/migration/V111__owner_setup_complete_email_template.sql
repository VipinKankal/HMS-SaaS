-- Owner account setup is delivered after Main Branch setup approval.
UPDATE notification_templates
SET subject_template = 'Hospital Setup Complete - Create Your Owner Password for {{organizationName}}',
    body_template = 'Hello,\n\nThe Main Branch setup for {{organizationName}} is complete.\n\nPlease use the secure link below to create your Hospital Owner password and activate your account. This invitation expires after {{expiresInDays}} days.\n\n{{inviteUrl}}\n\nIf you were not expecting this invitation, you can safely ignore this email.\n\nThank you,\nHMS SaaS',
    updated_at = now()
WHERE organization_id IS NULL
  AND code = 'HOSPITAL_OWNER_INVITATION'
  AND channel = 'EMAIL';
