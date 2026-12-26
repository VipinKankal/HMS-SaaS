ALTER TABLE consultations
    ADD COLUMN follow_up_required BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN follow_up_date DATE,
    ADD COLUMN follow_up_time TIME WITHOUT TIME ZONE;

ALTER TABLE prescription_items
    ADD COLUMN food_timing VARCHAR(100);
