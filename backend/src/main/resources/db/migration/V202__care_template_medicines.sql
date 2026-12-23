CREATE TABLE care_template_medicines (
    id UUID PRIMARY KEY,
    care_template_id UUID NOT NULL REFERENCES care_templates(id) ON DELETE CASCADE,
    medicine_name VARCHAR(160) NOT NULL,
    dose VARCHAR(64),
    frequency VARCHAR(64),
    duration_value INTEGER CHECK (duration_value IS NULL OR duration_value > 0),
    duration_unit VARCHAR(20) CHECK (
        duration_unit IS NULL OR duration_unit IN ('DAYS', 'WEEKS', 'MONTHS')
    ),
    food_timing VARCHAR(20) CHECK (
        food_timing IS NULL OR food_timing IN ('BEFORE_FOOD', 'AFTER_FOOD', 'WITH_FOOD', 'ANY_TIME')
    ),
    sort_order INTEGER NOT NULL CHECK (sort_order >= 0)
);

CREATE INDEX ix_care_template_medicines_template_order
    ON care_template_medicines (care_template_id, sort_order);
