ALTER TABLE admissions
    ADD COLUMN payment_category VARCHAR(30),
    ADD COLUMN insurance_company VARCHAR(200),
    ADD COLUMN policy_number VARCHAR(100),
    ADD COLUMN tpa_name VARCHAR(150),
    ADD COLUMN corporate_company_name VARCHAR(200),
    ADD COLUMN pre_authorization_number VARCHAR(100),
    ADD COLUMN estimated_deposit_amount NUMERIC(15, 2),
    ADD COLUMN payment_remarks TEXT;
