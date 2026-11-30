CREATE TABLE branch_facility_setups (
    branch_id UUID PRIMARY KEY REFERENCES branches(id) ON DELETE CASCADE,
    setup_status VARCHAR(30) NOT NULL DEFAULT 'IN_PROGRESS'
        CHECK (setup_status IN ('IN_PROGRESS', 'SETUP_COMPLETED')),
    started_by UUID,
    completed_at TIMESTAMPTZ,
    completed_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE rooms ADD COLUMN created_by UUID;
ALTER TABLE beds ADD COLUMN created_by UUID;

INSERT INTO branch_facility_setups (branch_id, setup_status, completed_at)
SELECT b.id,
       CASE WHEN EXISTS (SELECT 1 FROM wards w WHERE w.branch_id = b.id)
                  OR EXISTS (SELECT 1 FROM rooms r WHERE r.branch_id = b.id)
                  OR EXISTS (SELECT 1 FROM beds d WHERE d.branch_id = b.id)
            THEN 'SETUP_COMPLETED' ELSE 'IN_PROGRESS' END,
       CASE WHEN EXISTS (SELECT 1 FROM wards w WHERE w.branch_id = b.id)
                  OR EXISTS (SELECT 1 FROM rooms r WHERE r.branch_id = b.id)
                  OR EXISTS (SELECT 1 FROM beds d WHERE d.branch_id = b.id)
            THEN now() ELSE NULL END
FROM branches b;

CREATE FUNCTION create_branch_facility_setup() RETURNS trigger AS $$
BEGIN
    INSERT INTO branch_facility_setups (branch_id, setup_status)
    VALUES (NEW.id, 'IN_PROGRESS');
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_branch_facility_setup
AFTER INSERT ON branches
FOR EACH ROW EXECUTE FUNCTION create_branch_facility_setup();
