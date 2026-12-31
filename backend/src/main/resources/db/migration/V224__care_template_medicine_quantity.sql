ALTER TABLE care_template_medicines
    ADD COLUMN quantity NUMERIC(12,3),
    ADD CONSTRAINT ck_care_template_medicines_quantity
        CHECK (quantity IS NULL OR quantity > 0);
