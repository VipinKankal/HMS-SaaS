ALTER TABLE patient_payments
    ADD COLUMN IF NOT EXISTS mixed_collection_id UUID;

CREATE INDEX IF NOT EXISTS idx_patient_payments_mixed_collection_id
    ON patient_payments (mixed_collection_id)
    WHERE mixed_collection_id IS NOT NULL;
