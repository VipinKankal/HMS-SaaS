ALTER TABLE branch_onboarding ADD COLUMN IF NOT EXISTS request_source VARCHAR(40) NOT NULL DEFAULT 'HOSPITAL_OWNER';
ALTER TABLE branch_onboarding ADD COLUMN IF NOT EXISTS waiver_reason VARCHAR(2000);
ALTER TABLE branch_onboarding ADD COLUMN IF NOT EXISTS waiver_authorized_by UUID;
ALTER TABLE branch_onboarding ADD COLUMN IF NOT EXISTS waiver_authorized_at TIMESTAMPTZ;
