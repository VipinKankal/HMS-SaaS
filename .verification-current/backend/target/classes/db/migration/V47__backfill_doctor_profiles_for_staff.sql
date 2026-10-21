-- Every staff member assigned the Doctor role needs a clinical profile so that
-- branch pricing and appointment workflows can list that doctor.
INSERT INTO doctor_profiles (
    id, user_id, status, created_at, updated_at
)
SELECT gen_random_uuid(), u.id, 'ACTIVE', now(), now()
FROM users u
JOIN user_roles ur ON ur.user_id = u.id AND ur.status = 'ACTIVE'
JOIN roles r ON r.id = ur.role_id
WHERE upper(r.code) = 'DOCTOR'
  AND NOT EXISTS (
      SELECT 1 FROM doctor_profiles dp WHERE dp.user_id = u.id
  );
