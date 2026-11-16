CREATE SEQUENCE IF NOT EXISTS hospital_code_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS branch_code_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS addon_code_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS subscription_code_seq START WITH 1 INCREMENT BY 1;

ALTER TABLE subscriptions ADD COLUMN IF NOT EXISTS code VARCHAR(50);

WITH ordered AS (
    SELECT id, ROW_NUMBER() OVER (ORDER BY created_at NULLS FIRST, id) AS seq
    FROM subscriptions
    WHERE code IS NULL
)
UPDATE subscriptions s
SET code = 'SUB-' || LPAD(ordered.seq::text, 4, '0')
FROM ordered
WHERE s.id = ordered.id;

ALTER TABLE subscriptions ALTER COLUMN code SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_subscriptions_code ON subscriptions(code);

SELECT setval('hospital_code_seq', COALESCE(max_code, 1), max_code IS NOT NULL)
FROM (SELECT MAX(NULLIF(regexp_replace(code, '\\D', '', 'g'), '')::BIGINT) AS max_code
      FROM organizations WHERE code ~ '^HSP-[0-9]+$') existing;

SELECT setval('branch_code_seq', COALESCE(max_code, 1), max_code IS NOT NULL)
FROM (SELECT MAX(NULLIF(regexp_replace(code, '\\D', '', 'g'), '')::BIGINT) AS max_code
      FROM branches WHERE code ~ '^BRN-[0-9]+$') existing;

SELECT setval('addon_code_seq', COALESCE(max_code, 1), max_code IS NOT NULL)
FROM (SELECT MAX(NULLIF(regexp_replace(code, '\\D', '', 'g'), '')::BIGINT) AS max_code
      FROM add_on_plans WHERE code ~ '^ADD-[0-9]+$') existing;

SELECT setval('subscription_code_seq', COALESCE(max_code, 1), max_code IS NOT NULL)
FROM (SELECT MAX(NULLIF(regexp_replace(code, '\\D', '', 'g'), '')::BIGINT) AS max_code
      FROM subscriptions WHERE code ~ '^SUB-[0-9]+$') existing;
