INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES
    (gen_random_uuid(), 'PATIENT_REFUND_NON_CONSULTATION_VIEW',
     'View Non-Consultation Patient Refund', 'PATIENT_BILLING', 'VIEW', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_REFUND_NON_CONSULTATION_REQUEST',
     'Request Non-Consultation Patient Refund', 'PATIENT_BILLING', 'REQUEST', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_REFUND_NON_CONSULTATION_APPROVE',
     'Approve Non-Consultation Patient Refund', 'PATIENT_BILLING', 'APPROVE', 'ACTIVE', NOW()),
    (gen_random_uuid(), 'PATIENT_REFUND_NON_CONSULTATION_PROCESS',
     'Process Non-Consultation Patient Refund', 'PATIENT_BILLING', 'PROCESS', 'ACTIVE', NOW())
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), rp.role_id, target.id, NOW()
FROM role_permissions rp
JOIN roles r ON r.id = rp.role_id
JOIN permissions source ON source.id = rp.permission_id
JOIN (
    VALUES
        ('PATIENT_REFUND_VIEW', 'PATIENT_REFUND_NON_CONSULTATION_VIEW'),
        ('PATIENT_REFUND_REQUEST', 'PATIENT_REFUND_NON_CONSULTATION_REQUEST'),
        ('PATIENT_REFUND_APPROVE', 'PATIENT_REFUND_NON_CONSULTATION_APPROVE'),
        ('PATIENT_REFUND_PROCESS', 'PATIENT_REFUND_NON_CONSULTATION_PROCESS')
) AS mapping(source_code, target_code) ON mapping.source_code = source.code
JOIN permissions target ON target.code = mapping.target_code
WHERE r.code <> 'SUPER_ADMIN'
  AND (r.code <> 'HOSPITAL_OWNER' OR source.code = 'PATIENT_REFUND_VIEW')
ON CONFLICT (role_id, permission_id) DO NOTHING;

DELETE FROM role_permissions rp
USING roles r, permissions p
WHERE rp.role_id = r.id
  AND rp.permission_id = p.id
  AND r.code = 'HOSPITAL_OWNER'
  AND p.code IN (
      'PATIENT_REFUND_REQUEST',
      'PATIENT_REFUND_APPROVE',
      'PATIENT_REFUND_PROCESS'
  );

DELETE FROM role_permissions rp
USING roles r, permissions p
WHERE rp.role_id = r.id
  AND rp.permission_id = p.id
  AND r.code <> 'SUPER_ADMIN'
  AND p.code IN (
      'PATIENT_REFUND_REQUEST',
      'PATIENT_REFUND_APPROVE',
      'PATIENT_REFUND_PROCESS'
  );

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN (
    'PATIENT_BILL_VIEW',
    'PATIENT_BILL_CREATE',
    'PATIENT_PAYMENT_VIEW',
    'PATIENT_PAYMENT_CREATE',
    'PATIENT_REFUND_VIEW',
    'PATIENT_REFUND_REQUEST',
    'PATIENT_REFUND_APPROVE',
    'PATIENT_REFUND_PROCESS'
)
WHERE r.code = 'RECEPTIONIST'
  AND r.organization_id IS NOT NULL
  AND r.scope_type = 'ORGANIZATION'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
ON CONFLICT (role_id, permission_id) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'PATIENT_REFUND_VIEW'
WHERE r.code = 'HOSPITAL_OWNER'
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
ON CONFLICT (role_id, permission_id) DO NOTHING;
