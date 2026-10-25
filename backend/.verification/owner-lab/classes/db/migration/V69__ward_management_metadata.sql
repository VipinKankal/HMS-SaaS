ALTER TABLE wards
    ADD COLUMN building VARCHAR(100),
    ADD COLUMN floor_number INTEGER,
    ADD COLUMN gender_policy VARCHAR(20),
    ADD COLUMN description VARCHAR(500),
    ADD COLUMN internal_notes VARCHAR(1000),
    ADD COLUMN created_by UUID,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- Existing data is retained. Guard uniqueness for normalized codes without rewriting legacy rows.
CREATE UNIQUE INDEX uq_wards_branch_normalized_code
    ON wards (branch_id, upper(trim(code)))
    WHERE branch_id IS NOT NULL AND code IS NOT NULL;
