-- Forward-only security correction: payment collection and final billing
-- clearance are separate duties. This permission is intentionally not granted
-- to receptionist, hospital administrator, or doctor roles.
INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), 'IPD_BILLING_CLEARANCE_APPROVE', 'Approve IPD Billing Clearance',
       'IPD', 'APPROVE', 'ACTIVE', NOW()
WHERE NOT EXISTS (SELECT 1 FROM permissions WHERE code = 'IPD_BILLING_CLEARANCE_APPROVE');
