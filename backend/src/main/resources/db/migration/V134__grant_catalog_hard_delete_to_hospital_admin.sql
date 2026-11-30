INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, now()
FROM roles r
JOIN permissions p ON p.code = 'CATALOG_HARD_DELETE' AND p.status = 'ACTIVE'
WHERE r.code = 'HOSPITAL_ADMIN'
  AND r.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
