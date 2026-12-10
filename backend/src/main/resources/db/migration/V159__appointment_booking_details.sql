ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS reason TEXT,
    ADD COLUMN IF NOT EXISTS consultation_mode VARCHAR(40),
    ADD COLUMN IF NOT EXISTS booked_at TIMESTAMPTZ;

UPDATE appointments
SET booked_at = created_at
WHERE booked_at IS NULL
  AND created_at IS NOT NULL;
