CREATE TABLE facility_setup_batches (
    id UUID PRIMARY KEY,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    setup_status VARCHAR(30) NOT NULL
        CHECK (setup_status IN ('IN_PROGRESS', 'SETUP_COMPLETED')),
    created_by UUID NOT NULL,
    completed_at TIMESTAMPTZ,
    completed_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((setup_status = 'IN_PROGRESS' AND completed_at IS NULL AND completed_by IS NULL)
        OR (setup_status = 'SETUP_COMPLETED' AND completed_at IS NOT NULL AND completed_by IS NOT NULL))
);

CREATE UNIQUE INDEX uq_facility_setup_one_open_per_admin
    ON facility_setup_batches (branch_id, created_by)
    WHERE setup_status = 'IN_PROGRESS';

INSERT INTO facility_setup_batches
    (id, branch_id, setup_status, created_by, completed_at, completed_by, created_at, updated_at)
SELECT s.branch_id, s.branch_id, 'SETUP_COMPLETED',
       '00000000-0000-0000-0000-000000000000'::uuid,
       COALESCE(s.completed_at, s.updated_at, now()),
       '00000000-0000-0000-0000-000000000000'::uuid,
       s.created_at, s.updated_at
FROM branch_facility_setups s
WHERE s.setup_status = 'SETUP_COMPLETED'
   OR EXISTS (SELECT 1 FROM wards w WHERE w.branch_id = s.branch_id)
   OR EXISTS (SELECT 1 FROM rooms r WHERE r.branch_id = s.branch_id)
   OR EXISTS (SELECT 1 FROM beds d WHERE d.branch_id = s.branch_id);

ALTER TABLE wards ADD COLUMN facility_setup_id UUID;
ALTER TABLE rooms ADD COLUMN facility_setup_id UUID;
ALTER TABLE beds ADD COLUMN facility_setup_id UUID;

UPDATE wards SET facility_setup_id = branch_id WHERE branch_id IS NOT NULL;
UPDATE rooms SET facility_setup_id = branch_id WHERE branch_id IS NOT NULL;
UPDATE beds SET facility_setup_id = branch_id WHERE branch_id IS NOT NULL;

ALTER TABLE wards ADD CONSTRAINT fk_wards_facility_setup
    FOREIGN KEY (facility_setup_id) REFERENCES facility_setup_batches(id);
ALTER TABLE rooms ADD CONSTRAINT fk_rooms_facility_setup
    FOREIGN KEY (facility_setup_id) REFERENCES facility_setup_batches(id);
ALTER TABLE beds ADD CONSTRAINT fk_beds_facility_setup
    FOREIGN KEY (facility_setup_id) REFERENCES facility_setup_batches(id);

CREATE INDEX ix_wards_facility_setup ON wards (branch_id, facility_setup_id);
CREATE INDEX ix_rooms_facility_setup ON rooms (branch_id, facility_setup_id);
CREATE INDEX ix_beds_facility_setup ON beds (branch_id, facility_setup_id);

DROP TRIGGER IF EXISTS trg_branch_facility_setup ON branches;
DROP FUNCTION IF EXISTS create_branch_facility_setup();
DROP TABLE branch_facility_setups;

CREATE OR REPLACE VIEW ipd_pricing_inventory AS
 SELECT organization_id,branch_id,'IPD_WARD'::varchar AS kind,id AS service_id,code,name,
        ward_type AS category,status AS inventory_status,id AS ward_id,NULL::uuid AS room_id,
        NULL::uuid AS bed_id,NULL::uuid AS definition_version_id,facility_setup_id
 FROM wards WHERE deleted_at IS NULL
 UNION ALL
 SELECT organization_id,branch_id,'IPD_ROOM',id,service_code,COALESCE(room_name,room_number),
        room_type,status,ward_id,id,NULL,NULL,facility_setup_id
 FROM rooms WHERE deleted_at IS NULL
 UNION ALL
 SELECT organization_id,branch_id,'IPD_BED',id,service_code,bed_number,bed_type,status,
        ward_id,room_id,id,NULL,facility_setup_id
 FROM beds WHERE deleted_at IS NULL
 UNION ALL
 SELECT p.organization_id,p.branch_id,'IPD_PACKAGE',p.id,p.code,v.name,v.category,p.catalog_status,
        NULL,NULL,NULL,v.id,NULL
 FROM ipd_packages p
 JOIN ipd_package_versions v ON v.package_id=p.id AND v.version_number=p.current_version
 WHERE p.deleted_at IS NULL
 UNION ALL
 SELECT id,NULL,'IPD_ADMISSION',id,'STANDARD_ADMISSION','Standard admission','ADMISSION',
        'ACTIVE',NULL,NULL,NULL,NULL,NULL
 FROM organizations
 UNION ALL
 SELECT id,NULL,'IPD_DEPOSIT',id,'ADVANCE_DEPOSIT','Advance deposit requirement','DEPOSIT',
        'ACTIVE',NULL,NULL,NULL,NULL,NULL
 FROM organizations;
