INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (
    gen_random_uuid(),
    'PATIENT_REFUND_EXECUTE',
    'Execute Patient Refund',
    'PATIENT_BILLING',
    'EXECUTE',
    'ACTIVE',
    NOW()
)
ON CONFLICT (code) DO UPDATE
SET name = EXCLUDED.name,
    module = EXCLUDED.module,
    action = EXCLUDED.action,
    status = 'ACTIVE';

INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (
    gen_random_uuid(),
    'PATIENT_PAYMENT_VIEW',
    'View Patient Payment',
    'PATIENT_BILLING',
    'VIEW',
    'ACTIVE',
    NOW()
)
ON CONFLICT (code) DO UPDATE
SET name = EXCLUDED.name,
    module = EXCLUDED.module,
    action = EXCLUDED.action,
    status = 'ACTIVE';

INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (
    gen_random_uuid(),
    'PATIENT_REFUND_VIEW',
    'View Patient Refund',
    'PATIENT_BILLING',
    'VIEW',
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
JOIN permissions p ON p.code IN (
    'PATIENT_PAYMENT_VIEW',
    'PATIENT_REFUND_VIEW',
    'PATIENT_REFUND_EXECUTE'
)
WHERE r.code = 'RECEPTIONIST'
  AND r.organization_id IS NOT NULL
  AND r.scope_type = 'ORGANIZATION'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
ON CONFLICT (role_id, permission_id) DO NOTHING;

DELETE FROM role_permissions rp
USING roles r, permissions p
WHERE rp.role_id = r.id
  AND rp.permission_id = p.id
  AND r.code = 'RECEPTIONIST'
  AND p.code IN (
      'PATIENT_REFUND_REQUEST',
      'PATIENT_REFUND_APPROVE',
      'PATIENT_REFUND_PROCESS',
      'PATIENT_REFUND_NON_CONSULTATION_REQUEST',
      'PATIENT_REFUND_NON_CONSULTATION_APPROVE',
      'PATIENT_REFUND_NON_CONSULTATION_PROCESS'
  );
