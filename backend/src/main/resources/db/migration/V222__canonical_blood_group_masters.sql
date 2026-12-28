-- Keep patient blood groups as nullable master references while standardizing
-- the catalog codes consumed by registration and profile workflows.
INSERT INTO blood_group_masters (id, code, name, status, created_at, updated_at)
SELECT md5('hms-blood-group:' || catalog.code)::uuid,
       catalog.code,
       catalog.name,
       'ACTIVE',
       NOW(),
       NOW()
FROM (VALUES
    ('A_POSITIVE', 'A+'),
    ('A_NEGATIVE', 'A-'),
    ('B_POSITIVE', 'B+'),
    ('B_NEGATIVE', 'B-'),
    ('AB_POSITIVE', 'AB+'),
    ('AB_NEGATIVE', 'AB-'),
    ('O_POSITIVE', 'O+'),
    ('O_NEGATIVE', 'O-'),
    ('UNKNOWN', 'Unknown'),
    ('NOT_PROVIDED', 'Not provided')
) AS catalog(code, name)
WHERE NOT EXISTS (
    SELECT 1 FROM blood_group_masters existing WHERE UPPER(existing.code) = catalog.code
);
