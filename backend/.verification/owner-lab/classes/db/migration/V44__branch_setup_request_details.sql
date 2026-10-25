-- Additional non-clinical data captured for Super Admin branch setup visits.
ALTER TABLE branch_onboarding ALTER COLUMN admin_email DROP NOT NULL;
ALTER TABLE branch_onboarding
    ADD COLUMN IF NOT EXISTS branch_type VARCHAR(50),
    ADD COLUMN IF NOT EXISTS maps_link VARCHAR(500),
    ADD COLUMN IF NOT EXISTS setup_type VARCHAR(30),
    ADD COLUMN IF NOT EXISTS expected_doctors INTEGER,
    ADD COLUMN IF NOT EXISTS expected_staff INTEGER,
    ADD COLUMN IF NOT EXISTS bed_capacity INTEGER,
    ADD COLUMN IF NOT EXISTS expected_opening_date DATE,
    ADD COLUMN IF NOT EXISTS facilities TEXT,
    ADD COLUMN IF NOT EXISTS visit_contact_name VARCHAR(200),
    ADD COLUMN IF NOT EXISTS visit_contact_mobile VARCHAR(30),
    ADD COLUMN IF NOT EXISTS preferred_visit_date DATE,
    ADD COLUMN IF NOT EXISTS setup_notes VARCHAR(2000);
