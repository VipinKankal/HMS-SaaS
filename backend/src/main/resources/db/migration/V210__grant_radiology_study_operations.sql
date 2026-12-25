INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, now()
FROM roles r
JOIN permissions p ON p.code IN ('PACS_STUDY_CREATE', 'RADIOLOGY_REPORT_FINALIZE')
                 AND p.status = 'ACTIVE'
WHERE r.code = 'RADIOLOGY_STAFF'
  AND r.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id
        AND rp.permission_id = p.id
  );
