INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES
    (gen_random_uuid(), 'LAB_RESULT_ENTER', 'Enter Lab Result', 'LABORATORY', 'ENTER', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'LAB_RESULT_VERIFY', 'Verify Lab Result', 'LABORATORY', 'VERIFY', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'LAB_RESULT_FINALIZE', 'Finalize Lab Result', 'LABORATORY', 'FINALIZE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'LAB_RESULT_AMEND', 'Amend Lab Result', 'LABORATORY', 'AMEND', 'ACTIVE', NOW())
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN (
    'LAB_RESULT_ENTER', 'LAB_RESULT_VERIFY', 'LAB_RESULT_FINALIZE', 'LAB_RESULT_AMEND'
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
