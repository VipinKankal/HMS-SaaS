-- V213: Ensure DOCTOR roles hold the permissions enforced by the doctor consultation workflow.
--
-- GET /api/v1/doctor/appointments/{appointmentId}/consultation reads consultations through
-- ConsultationService.listByVisit, which requires OPD_VIEW; starting/saving/completing a
-- consultation additionally requires CONSULTATION_CREATE and CONSULTATION_COMPLETE.
-- Seed missing catalog entries defensively and grant them to existing active system DOCTOR roles.
INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), v.code, v.name, v.module, v.action, 'ACTIVE', NOW()
FROM (VALUES
    ('OPD_VIEW', 'View OPD', 'OPD', 'VIEW'),
    ('CONSULTATION_CREATE', 'Create Consultation', 'CLINICAL', 'CREATE'),
    ('CONSULTATION_COMPLETE', 'Complete Consultation', 'CLINICAL', 'COMPLETE'),
    ('DOCTOR_CLINICAL_RECORD_VIEW', 'View Assigned Patient Diagnostic Records', 'DOCTOR', 'CLINICAL_RECORD_VIEW')
) AS v(code, name, module, action)
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN (
    'OPD_VIEW', 'CONSULTATION_CREATE', 'CONSULTATION_COMPLETE', 'DOCTOR_CLINICAL_RECORD_VIEW'
) AND p.status = 'ACTIVE'
WHERE r.code = 'DOCTOR'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
