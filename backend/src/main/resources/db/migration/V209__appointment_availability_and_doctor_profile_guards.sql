INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (
    gen_random_uuid(),
    'APPOINTMENT_AVAILABILITY_OVERRIDE',
    'Override Appointment Availability',
    'APPOINTMENT',
    'OVERRIDE',
    'ACTIVE',
    NOW()
)
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'APPOINTMENT_AVAILABILITY_OVERRIDE'
WHERE r.organization_id IS NOT NULL
  AND r.scope_type = 'ORGANIZATION'
  AND r.code = 'RECEPTIONIST'
  AND r.system_role = TRUE
  AND r.status = 'ACTIVE'
  AND p.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

-- A user has one active doctor profile; branch assignments remain on user_branches.
CREATE UNIQUE INDEX uq_doctor_profiles_one_active_user
    ON doctor_profiles (user_id)
    WHERE user_id IS NOT NULL AND status = 'ACTIVE';
