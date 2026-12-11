ALTER TABLE patient_bills
    ADD COLUMN appointment_id UUID;

ALTER TABLE patient_bills
    ADD CONSTRAINT fk_patient_bills_appointment
        FOREIGN KEY (appointment_id) REFERENCES appointments(id);

CREATE UNIQUE INDEX uq_patient_bills_appointment
    ON patient_bills (appointment_id)
    WHERE appointment_id IS NOT NULL;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN (
    'PATIENT_BILL_VIEW',
    'PATIENT_BILL_CREATE',
    'PATIENT_PAYMENT_VIEW',
    'PATIENT_PAYMENT_CREATE'
)
WHERE r.code = 'RECEPTIONIST'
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
