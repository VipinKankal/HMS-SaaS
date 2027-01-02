ALTER TABLE lab_orders
    ADD COLUMN IF NOT EXISTS ordered_by_doctor_name VARCHAR(200),
    ADD COLUMN IF NOT EXISTS workflow_stage VARCHAR(30) NOT NULL DEFAULT 'BOOKED';

UPDATE lab_orders o
SET workflow_stage = CASE
    WHEN o.status = 'CANCELLED' THEN 'CANCELLED'
    WHEN o.status = 'REPORTED' OR EXISTS (
        SELECT 1
        FROM lab_order_items i
        JOIN lab_results r ON r.lab_order_item_id = i.id
        WHERE i.lab_order_id = o.id AND r.status IN ('FINALIZED', 'AMENDED')
    ) THEN 'FINALIZED'
    WHEN EXISTS (
        SELECT 1
        FROM lab_order_items i
        JOIN lab_results r ON r.lab_order_item_id = i.id
        WHERE i.lab_order_id = o.id AND r.status = 'VERIFIED'
    ) THEN 'VERIFIED'
    WHEN EXISTS (
        SELECT 1
        FROM lab_order_items i
        JOIN lab_results r ON r.lab_order_item_id = i.id
        WHERE i.lab_order_id = o.id AND r.status = 'RESULT_ENTERED'
    ) THEN 'RESULT_ENTERED'
    WHEN EXISTS (
        SELECT 1
        FROM lab_samples s
        WHERE s.lab_order_id = o.id AND s.status IN ('COLLECTED', 'RECEIVED')
    ) THEN 'SAMPLE_COLLECTED'
    ELSE 'BOOKED'
END
WHERE o.workflow_stage = 'BOOKED';

UPDATE lab_orders o
SET ordered_by_doctor_name = 'Dr. ' || concat_ws(' ', u.first_name, u.middle_name, u.last_name)
FROM doctor_profiles d
JOIN users u ON u.id = d.user_id
WHERE o.ordered_by = d.id
  AND o.ordered_by_doctor_name IS NULL
  AND u.organization_id = o.organization_id
  AND EXISTS (
      SELECT 1
      FROM user_branches ub
      WHERE ub.user_id = u.id
        AND ub.organization_id = o.organization_id
        AND ub.branch_id = o.branch_id
  );

INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (gen_random_uuid(), 'LAB_REPORT_PRINT', 'Print Lab Report', 'LABORATORY', 'PRINT', 'ACTIVE', NOW())
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code = 'LAB_REPORT_PRINT' AND p.status = 'ACTIVE'
WHERE r.code = 'RECEPTIONIST'
  AND r.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

DELETE FROM role_permissions rp
USING roles r, permissions p
WHERE rp.role_id = r.id
  AND rp.permission_id = p.id
  AND r.code = 'RECEPTIONIST'
  AND p.code = 'LAB_RESULT_VIEW';
