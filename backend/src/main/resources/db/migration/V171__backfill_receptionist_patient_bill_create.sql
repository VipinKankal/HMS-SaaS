INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (
    gen_random_uuid(),
    'PATIENT_BILL_CREATE',
    'Create Patient Bill',
    'PATIENT_BILLING',
    'CREATE',
    'ACTIVE',
    NOW()
)
ON CONFLICT (code) DO UPDATE
SET name = EXCLUDED.name,
    module = EXCLUDED.module,
    action = EXCLUDED.action,
    status = 'ACTIVE';

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'PATIENT_BILL_CREATE'
WHERE r.code = 'RECEPTIONIST'
  AND r.organization_id IS NOT NULL
  AND r.scope_type = 'ORGANIZATION'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
ON CONFLICT (role_id, permission_id) DO NOTHING;
