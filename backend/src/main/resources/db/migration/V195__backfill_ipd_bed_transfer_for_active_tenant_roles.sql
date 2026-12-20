INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'IPD_BED_TRANSFER'
WHERE r.code IN ('HOSPITAL_ADMIN', 'RECEPTIONIST')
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
