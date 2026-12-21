ALTER TABLE patient_refunds
    ADD COLUMN processed_by_role VARCHAR(500);

ALTER TABLE ipd_financial_entries
    ADD COLUMN actor_name VARCHAR(200),
    ADD COLUMN actor_role VARCHAR(500);
