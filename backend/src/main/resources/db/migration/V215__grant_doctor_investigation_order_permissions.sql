INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN ('LAB_ORDER_CREATE', 'RADIOLOGY_ORDER_CREATE')
    AND p.status = 'ACTIVE'
WHERE r.code = 'DOCTOR'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
