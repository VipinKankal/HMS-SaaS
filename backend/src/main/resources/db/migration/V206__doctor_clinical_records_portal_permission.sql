INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (
    gen_random_uuid(),
    'DOCTOR_CLINICAL_RECORD_VIEW',
    'View Assigned Patient Diagnostic Records',
    'DOCTOR',
    'CLINICAL_RECORD_VIEW',
    'ACTIVE',
    NOW()
)
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'DOCTOR_CLINICAL_RECORD_VIEW'
WHERE r.code = 'DOCTOR'
  AND r.organization_id IS NOT NULL
  AND r.scope_type = 'ORGANIZATION'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
