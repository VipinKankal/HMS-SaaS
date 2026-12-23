ALTER TABLE care_template_medicines
    DROP CONSTRAINT IF EXISTS care_template_medicines_food_timing_check;

ALTER TABLE care_template_medicines
    ADD CONSTRAINT ck_care_template_medicines_food_timing
        CHECK (food_timing IS NULL OR food_timing IN (
            'BEFORE_FOOD', 'AFTER_FOOD', 'WITH_FOOD', 'ANY_TIME', 'INDEPENDENT'
        ));
