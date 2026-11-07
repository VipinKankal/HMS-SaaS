CREATE SEQUENCE IF NOT EXISTS plan_code_seq START WITH 1 INCREMENT BY 1;

WITH ordered AS (
    SELECT id, ROW_NUMBER() OVER (ORDER BY created_at NULLS FIRST, id) AS seq
    FROM plans
)
UPDATE plans p
SET code = 'HMS-' || LPAD(ordered.seq::text, 4, '0')
FROM ordered
WHERE p.id = ordered.id;

SELECT setval('plan_code_seq', GREATEST(COALESCE((SELECT COUNT(*) FROM plans), 0), 1), true);
