INSERT INTO payment_methods (
    id,
    organization_id,
    name,
    code,
    status,
    created_at,
    updated_at
)
SELECT
    gen_random_uuid(),
    org.id,
    default_method.name,
    default_method.code,
    'ACTIVE',
    NOW(),
    NOW()
FROM organizations org
CROSS JOIN (
    VALUES
        ('Cash', 'CASH'),
        ('UPI', 'UPI'),
        ('Card', 'CARD'),
        ('Bank Transfer', 'BANK_TRANSFER')
) AS default_method(name, code)
WHERE NOT EXISTS (
    SELECT 1
    FROM payment_methods existing
    WHERE existing.organization_id = org.id
      AND UPPER(existing.code) = default_method.code
);
