INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN (
    'PATIENT_VIEW',
    'LAB_ORDER_VIEW',
    'LAB_ORDER_CREATE',
    'LAB_RESULT_VIEW',
    'LAB_RESULT_ENTER',
    'LAB_RESULT_VERIFY',
    'LAB_RESULT_FINALIZE',
    'LAB_RESULT_AMEND'
)
WHERE r.code = 'LABORATORY_STAFF'
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'LAB_ORDER_VIEW' AND p.status = 'ACTIVE'
WHERE r.code = 'RECEPTIONIST'
  AND r.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

DELETE FROM role_permissions rp
USING roles r, permissions p
WHERE rp.role_id = r.id
  AND rp.permission_id = p.id
  AND r.code = 'RECEPTIONIST'
  AND p.code = 'LAB_RESULT_VIEW';
