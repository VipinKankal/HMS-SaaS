-- Repair canonical genders missing or inactive in existing databases.
INSERT INTO gender_masters (id, code, name, status, created_at, updated_at)
SELECT seeded.id, seeded.code, seeded.name, 'ACTIVE', now(), now()
FROM (VALUES
    ('9a0b4c01-1f10-4c34-8e7f-000000000001'::uuid, 'MALE', 'Male'),
    ('9a0b4c01-1f10-4c34-8e7f-000000000002'::uuid, 'FEMALE', 'Female')
) AS seeded(id, code, name)
WHERE NOT EXISTS (
    SELECT 1
    FROM gender_masters existing
    WHERE existing.code = seeded.code
);

UPDATE gender_masters
SET name = CASE code
        WHEN 'MALE' THEN 'Male'
        WHEN 'FEMALE' THEN 'Female'
    END,
    status = 'ACTIVE',
    updated_at = now()
WHERE code IN ('MALE', 'FEMALE')
  AND (status IS DISTINCT FROM 'ACTIVE'
       OR name IS DISTINCT FROM CASE code
           WHEN 'MALE' THEN 'Male'
           WHEN 'FEMALE' THEN 'Female'
       END);
