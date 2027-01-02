INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (
    gen_random_uuid(),
    'LAB_ORDER_VIEW',
    'View Lab Order',
    'LABORATORY',
    'VIEW',
    'ACTIVE',
    NOW()
)
ON CONFLICT (code) DO UPDATE
SET status = 'ACTIVE';

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'LAB_ORDER_VIEW' AND p.status = 'ACTIVE'
WHERE r.code IN ('LABORATORY_STAFF', 'RECEPTIONIST')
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
