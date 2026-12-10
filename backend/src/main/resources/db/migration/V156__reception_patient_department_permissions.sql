INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES
    (gen_random_uuid(), 'PATIENT_VIEW', 'View Patient', 'PATIENT', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_CREATE', 'Create Patient', 'PATIENT', 'CREATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_UPDATE', 'Update Patient', 'PATIENT', 'UPDATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_ARCHIVE', 'Archive Patient', 'PATIENT', 'ARCHIVE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'DEPARTMENT_VIEW', 'View Department', 'DEPARTMENT', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'DEPARTMENT_CREATE', 'Create Department', 'DEPARTMENT', 'CREATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'DEPARTMENT_UPDATE', 'Update Department', 'DEPARTMENT', 'UPDATE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'DEPARTMENT_ARCHIVE', 'Archive Department', 'DEPARTMENT', 'ARCHIVE', 'ACTIVE', NOW())
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN (
    VALUES
        ('HOSPITAL_OWNER', 'PATIENT_VIEW'),
        ('HOSPITAL_OWNER', 'PATIENT_CREATE'),
        ('HOSPITAL_OWNER', 'PATIENT_UPDATE'),
        ('HOSPITAL_OWNER', 'PATIENT_ARCHIVE'),
        ('HOSPITAL_OWNER', 'DEPARTMENT_CREATE'),
        ('HOSPITAL_OWNER', 'DEPARTMENT_UPDATE'),
        ('HOSPITAL_OWNER', 'DEPARTMENT_ARCHIVE'),
        ('HOSPITAL_ADMIN', 'PATIENT_VIEW'),
        ('HOSPITAL_ADMIN', 'PATIENT_CREATE'),
        ('HOSPITAL_ADMIN', 'PATIENT_UPDATE'),
        ('HOSPITAL_ADMIN', 'PATIENT_ARCHIVE'),
        ('HOSPITAL_ADMIN', 'DEPARTMENT_CREATE'),
        ('HOSPITAL_ADMIN', 'DEPARTMENT_UPDATE'),
        ('HOSPITAL_ADMIN', 'DEPARTMENT_ARCHIVE'),
        ('RECEPTIONIST', 'PATIENT_VIEW'),
        ('RECEPTIONIST', 'PATIENT_CREATE'),
        ('RECEPTIONIST', 'PATIENT_UPDATE'),
        ('RECEPTIONIST', 'DEPARTMENT_VIEW'),
        ('DOCTOR', 'PATIENT_VIEW'),
        ('DOCTOR', 'DEPARTMENT_VIEW'),
        ('LABORATORY_STAFF', 'PATIENT_VIEW'),
        ('RADIOLOGY_STAFF', 'PATIENT_VIEW')
) AS permission_grants(role_code, permission_code) ON permission_grants.role_code = r.code
JOIN permissions p ON p.code = permission_grants.permission_code
WHERE r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
