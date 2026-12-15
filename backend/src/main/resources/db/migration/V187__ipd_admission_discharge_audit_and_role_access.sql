ALTER TABLE admissions
    ADD COLUMN created_by UUID,
    ADD COLUMN created_by_name VARCHAR(300),
    ADD COLUMN created_by_role VARCHAR(200);

ALTER TABLE discharges
    ADD COLUMN finalized_by_name VARCHAR(300),
    ADD COLUMN finalized_by_role VARCHAR(200);

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN (
    'IPD_ADMISSION_CREATE', 'IPD_BED_ASSIGN', 'IPD_BED_TRANSFER', 'IPD_DISCHARGE'
)
WHERE r.code = 'HOSPITAL_ADMIN'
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
