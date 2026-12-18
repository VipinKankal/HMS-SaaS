ALTER TABLE discharges
    ADD COLUMN discharge_reason TEXT,
    ADD COLUMN handover_received_by VARCHAR(200),
    ADD COLUMN handover_relationship VARCHAR(30),
    ADD COLUMN handover_contact_number VARCHAR(30);
