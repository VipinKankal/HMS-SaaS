ALTER TABLE plans ADD COLUMN IF NOT EXISTS duration_months INTEGER;
UPDATE plans SET duration_months = CASE WHEN billing_cycle = 'YEARLY' THEN 12 WHEN billing_cycle = 'QUARTERLY' THEN 3 ELSE 1 END WHERE duration_months IS NULL;
ALTER TABLE plans ADD CONSTRAINT chk_plans_duration_months_positive CHECK (duration_months IS NULL OR duration_months > 0);
