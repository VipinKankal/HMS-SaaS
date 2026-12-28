-- Preserve the administrative gender values offered by patient registration.
INSERT INTO gender_masters (id, code, name, status, created_at, updated_at)
VALUES
 ('9a0b4c01-1f10-4c34-8e7f-000000000005', 'NON_BINARY', 'Non-binary', 'ACTIVE', now(), now()),
 ('9a0b4c01-1f10-4c34-8e7f-000000000006', 'UNKNOWN', 'Unknown', 'ACTIVE', now(), now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO gender_masters (id, code, name, status, created_at, updated_at)
SELECT '9a0b4c01-1f10-4c34-8e7f-000000000003'::uuid, 'OTHER', 'Other', 'ACTIVE', now(), now()
WHERE NOT EXISTS (SELECT 1 FROM gender_masters WHERE code = 'OTHER');
