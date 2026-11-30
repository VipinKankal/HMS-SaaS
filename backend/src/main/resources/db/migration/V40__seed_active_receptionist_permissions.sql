INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), v.code, v.name, v.module, v.action, 'ACTIVE', NOW()
FROM (VALUES
    ('RECEP_ADMISSION_VIEW', 'View Receptionist Admission', 'RECEPTIONIST', 'VIEW'),
    ('RECEP_BED_VIEW', 'View Receptionist Bed', 'RECEPTIONIST', 'VIEW')
) AS v(code, name, module, action)
ON CONFLICT (code) DO NOTHING;
