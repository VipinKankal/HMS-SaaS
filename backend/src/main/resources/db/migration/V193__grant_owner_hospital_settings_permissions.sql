INSERT INTO permissions (id, code, name, module, action, description, status, created_at)
SELECT gen_random_uuid(), 'ORGANIZATION_VIEW', 'View Organization', 'ORGANIZATION', 'VIEW', 'View hospital organization settings', 'ACTIVE', NOW()
WHERE NOT EXISTS (SELECT 1 FROM permissions WHERE code = 'ORGANIZATION_VIEW');

INSERT INTO permissions (id, code, name, module, action, description, status, created_at)
SELECT gen_random_uuid(), 'ORGANIZATION_UPDATE', 'Update Organization', 'ORGANIZATION', 'UPDATE', 'Update hospital organization settings', 'ACTIVE', NOW()
WHERE NOT EXISTS (SELECT 1 FROM permissions WHERE code = 'ORGANIZATION_UPDATE');

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN ('ORGANIZATION_VIEW', 'ORGANIZATION_UPDATE')
WHERE r.code = 'HOSPITAL_OWNER'
  AND p.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id
        AND rp.permission_id = p.id
  );
