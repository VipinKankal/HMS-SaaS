ALTER TABLE admission_requests ADD COLUMN IF NOT EXISTS doctor_advice_id UUID;
ALTER TABLE admission_requests ADD COLUMN IF NOT EXISTS admission_id UUID;
CREATE UNIQUE INDEX IF NOT EXISTS uq_admission_request_admission ON admission_requests(admission_id) WHERE admission_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_admission_request_advice ON admission_requests(doctor_advice_id);
