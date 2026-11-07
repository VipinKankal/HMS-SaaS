-- Additive inventory metadata, separate from occupancy status. Legacy beds stay active.
ALTER TABLE beds ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE beds ADD COLUMN eligibility VARCHAR(30);
ALTER TABLE beds ADD COLUMN equipment VARCHAR(500);
ALTER TABLE beds ADD COLUMN notes VARCHAR(2000);

-- Abort rather than rename, merge or delete existing records with ambiguous numbers.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM beds
        WHERE branch_id IS NOT NULL AND bed_number IS NOT NULL
        GROUP BY branch_id, lower(btrim(bed_number)) HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Branch bed numbers are duplicated. Resolve with owner approval before inventory uniqueness migration.';
    END IF;
END $$;
CREATE UNIQUE INDEX uq_beds_branch_number ON beds (branch_id, lower(btrim(bed_number)))
    WHERE branch_id IS NOT NULL AND bed_number IS NOT NULL;
