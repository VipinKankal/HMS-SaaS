-- Restore the curated Hospital Admin and Receptionist permission catalogs for existing tenants.
INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES
    (gen_random_uuid(), 'ORGANIZATION_VIEW', 'View Organization', 'ORGANIZATION', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'BRANCH_VIEW', 'View Branch', 'BRANCH', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'USER_VIEW', 'View User', 'USER', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'USER_CREATE', 'Create User', 'USER', 'CREATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'USER_UPDATE', 'Update User', 'USER', 'UPDATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'USER_DISABLE', 'Disable User', 'USER', 'DISABLE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'REPORT_QUERY', 'Query Report', 'REPORT', 'QUERY', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'HOSPITAL_ADMIN_DASHBOARD', 'View Hospital Admin Dashboard', 'STAFF', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'STAFF_AUDIT_VIEW', 'View Staff Audit History', 'STAFF', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'DOCUMENT_VIEW', 'View Document', 'DOCUMENT', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'DOCUMENT_UPLOAD', 'Upload Document', 'DOCUMENT', 'UPLOAD', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'DOCUMENT_DOWNLOAD', 'Download Document', 'DOCUMENT', 'DOWNLOAD', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'DOCUMENT_DELETE', 'Delete Document', 'DOCUMENT', 'DELETE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_IDENTIFIER_VIEW', 'View Patient Identifier', 'PATIENT', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_IDENTIFIER_CREATE', 'Create Patient Identifier', 'PATIENT', 'CREATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_IDENTIFIER_UPDATE', 'Update Patient Identifier', 'PATIENT', 'UPDATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'APPOINTMENT_VIEW', 'View Appointment', 'APPOINTMENT', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'APPOINTMENT_CREATE', 'Create Appointment', 'APPOINTMENT', 'CREATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'APPOINTMENT_UPDATE', 'Update Appointment', 'APPOINTMENT', 'UPDATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'APPOINTMENT_CANCEL', 'Cancel Appointment', 'APPOINTMENT', 'CANCEL', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'APPOINTMENT_CHECK_IN', 'Check In Appointment', 'APPOINTMENT', 'CHECK_IN', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'RECEP_ADMISSION_VIEW', 'View Receptionist Admission', 'RECEPTIONIST', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'RECEP_BED_VIEW', 'View Receptionist Bed', 'RECEPTIONIST', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'IPD_ADMISSION_CREATE', 'Create IPD Admission', 'IPD', 'CREATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'IPD_BED_ASSIGN', 'Assign IPD Bed', 'IPD', 'ASSIGN', 'ACTIVE', NOW())
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON (
    (r.code = 'HOSPITAL_ADMIN' AND p.code IN (
        'ORGANIZATION_VIEW', 'BRANCH_VIEW', 'USER_VIEW', 'USER_CREATE', 'USER_UPDATE',
        'USER_DISABLE', 'REPORT_QUERY', 'HOSPITAL_ADMIN_DASHBOARD', 'STAFF_AUDIT_VIEW',
        'DOCUMENT_VIEW', 'DOCUMENT_UPLOAD', 'DOCUMENT_DOWNLOAD', 'DOCUMENT_DELETE'))
    OR
    (r.code = 'RECEPTIONIST' AND p.code IN (
        'PATIENT_IDENTIFIER_VIEW', 'PATIENT_IDENTIFIER_CREATE', 'PATIENT_IDENTIFIER_UPDATE',
        'APPOINTMENT_VIEW', 'APPOINTMENT_CREATE', 'APPOINTMENT_UPDATE', 'APPOINTMENT_CANCEL',
        'APPOINTMENT_CHECK_IN', 'RECEP_ADMISSION_VIEW', 'RECEP_BED_VIEW',
        'IPD_ADMISSION_CREATE', 'IPD_BED_ASSIGN'))
)
WHERE r.organization_id IS NOT NULL
  AND r.scope_type = 'ORGANIZATION'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'c3f4e5d6-7a8b-4c9d-8e1f-2a3b4c5d6e7f', NULL, 'STAFF_INVITATION', 'EMAIL',
    'You have been invited to join {{organizationName}}',
    'Hello, you have been invited to join {{organizationName}} as staff. Use the link below within the next {{expiresInDays}} days to accept the invitation, set your password and activate your account. If you were not expecting this invitation, you can safely ignore this email. {{inviteUrl}}',
    'en', 'ACTIVE', NOW(), NOW()
) ON CONFLICT DO NOTHING;
