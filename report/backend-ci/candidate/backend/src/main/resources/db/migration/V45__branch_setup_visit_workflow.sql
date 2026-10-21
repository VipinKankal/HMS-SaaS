ALTER TABLE branch_onboarding
    ADD COLUMN IF NOT EXISTS scheduled_visit_date DATE,
    ADD COLUMN IF NOT EXISTS visit_status VARCHAR(30),
    ADD COLUMN IF NOT EXISTS visit_completed_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS super_admin_notes VARCHAR(2000);

UPDATE branch_onboarding
SET visit_status = 'NOT_SCHEDULED'
WHERE visit_status IS NULL;
