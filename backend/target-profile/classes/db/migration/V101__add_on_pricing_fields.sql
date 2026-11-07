ALTER TABLE add_on_plans
    ADD COLUMN IF NOT EXISTS custom_duration_months INTEGER,
    ADD COLUMN IF NOT EXISTS pricing_type VARCHAR(30) NOT NULL DEFAULT 'RECURRING',
    ADD COLUMN IF NOT EXISTS plan_category VARCHAR(30) NOT NULL DEFAULT 'STANDARD',
    ADD COLUMN IF NOT EXISTS description VARCHAR(4000),
    ADD COLUMN IF NOT EXISTS setup_fee NUMERIC(19,4),
    ADD COLUMN IF NOT EXISTS discount_percent NUMERIC(5,2),
    ADD COLUMN IF NOT EXISTS tax_percent NUMERIC(5,2),
    ADD COLUMN IF NOT EXISTS entitlement_quantity NUMERIC(19,4),
    ADD COLUMN IF NOT EXISTS entitlement_unit VARCHAR(30);

ALTER TABLE add_on_plans
    ADD CONSTRAINT ck_add_on_discount_percent CHECK (discount_percent IS NULL OR discount_percent BETWEEN 0 AND 100),
    ADD CONSTRAINT ck_add_on_tax_percent CHECK (tax_percent IS NULL OR tax_percent BETWEEN 0 AND 100),
    ADD CONSTRAINT ck_add_on_custom_duration CHECK (billing <> 'CUSTOM' OR custom_duration_months >= 1),
    ADD CONSTRAINT ck_add_on_setup_fee CHECK (setup_fee IS NULL OR setup_fee >= 0),
    ADD CONSTRAINT ck_add_on_entitlement_quantity CHECK (entitlement_quantity IS NULL OR entitlement_quantity >= 0);
