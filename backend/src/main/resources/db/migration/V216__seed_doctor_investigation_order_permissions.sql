INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES
    (gen_random_uuid(), 'LAB_ORDER_CREATE', 'Create Lab Order', 'LABORATORY', 'CREATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'RADIOLOGY_ORDER_CREATE', 'Create Radiology Order', 'RADIOLOGY', 'CREATE', 'ACTIVE', NOW())
ON CONFLICT DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN ('LAB_ORDER_CREATE', 'RADIOLOGY_ORDER_CREATE')
WHERE r.code = 'DOCTOR'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
ON CONFLICT DO NOTHING;
