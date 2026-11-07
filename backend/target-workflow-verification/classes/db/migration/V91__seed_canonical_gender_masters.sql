-- Global reference data used by receptionist registration and existing gender policies.
INSERT INTO gender_masters (id, code, name, status, created_at, updated_at)
SELECT '9a0b4c01-1f10-4c34-8e7f-000000000001'::uuid, 'MALE', 'Male', 'ACTIVE', now(), now()
WHERE NOT EXISTS (SELECT 1 FROM gender_masters WHERE code = 'MALE');

INSERT INTO gender_masters (id, code, name, status, created_at, updated_at)
SELECT '9a0b4c01-1f10-4c34-8e7f-000000000002'::uuid, 'FEMALE', 'Female', 'ACTIVE', now(), now()
WHERE NOT EXISTS (SELECT 1 FROM gender_masters WHERE code = 'FEMALE');

INSERT INTO gender_masters (id, code, name, status, created_at, updated_at)
SELECT '9a0b4c01-1f10-4c34-8e7f-000000000003'::uuid, 'OTHER', 'Other', 'ACTIVE', now(), now()
WHERE NOT EXISTS (SELECT 1 FROM gender_masters WHERE code = 'OTHER');

INSERT INTO gender_masters (id, code, name, status, created_at, updated_at)
SELECT '9a0b4c01-1f10-4c34-8e7f-000000000004'::uuid, 'UNDISCLOSED', 'Undisclosed', 'ACTIVE', now(), now()
WHERE NOT EXISTS (SELECT 1 FROM gender_masters WHERE code = 'UNDISCLOSED');
