INSERT INTO features (id, code, name, description, category, status, created_at, updated_at)
VALUES (
    'e3a5e38d-1404-44e9-a077-116c8a56e7c1',
    'LAB_ENABLED',
    'Laboratory',
    'Enables laboratory module access for a plan',
    'SUBSCRIPTION',
    'ACTIVE',
    now(),
    now()
)
ON CONFLICT (code) DO NOTHING;
