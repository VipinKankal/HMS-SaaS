-- Sequence values are global per category, so a deleted code cannot be issued again.
CREATE SEQUENCE lab_service_code_seq;
CREATE SEQUENCE radiology_service_code_seq;
CREATE SEQUENCE ipd_package_service_code_seq;
CREATE SEQUENCE ward_service_code_seq;
CREATE SEQUENCE room_service_code_seq;
CREATE SEQUENCE bed_service_code_seq;

SELECT setval('lab_service_code_seq', COALESCE((SELECT max(substring(code from 4)::bigint)
    FROM lab_test_masters WHERE code ~ '^LAB[0-9]+$'), 0) + 1, false);
SELECT setval('radiology_service_code_seq', COALESCE((SELECT max(substring(code from 4)::bigint)
    FROM radiology_procedures WHERE code ~ '^RAD[0-9]+$'), 0) + 1, false);
SELECT setval('ipd_package_service_code_seq', COALESCE((SELECT max(substring(code from 4)::bigint)
    FROM ipd_packages WHERE code ~ '^IPD[0-9]+$'), 0) + 1, false);
SELECT setval('ward_service_code_seq', COALESCE((SELECT max(substring(code from 4)::bigint)
    FROM wards WHERE code ~ '^WRD[0-9]+$'), 0) + 1, false);
SELECT setval('room_service_code_seq', 1, false);
SELECT setval('bed_service_code_seq', 1, false);

ALTER TABLE rooms ADD COLUMN service_code VARCHAR(50);
ALTER TABLE beds ADD COLUMN service_code VARCHAR(50);
ALTER TABLE lab_test_masters ADD COLUMN branch_id UUID REFERENCES branches(id);
ALTER TABLE radiology_procedures ADD COLUMN branch_id UUID REFERENCES branches(id);
ALTER TABLE lab_test_masters ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE radiology_procedures ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE ipd_packages ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE wards ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE rooms ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE beds ADD COLUMN deleted_at TIMESTAMPTZ;
UPDATE rooms SET service_code = 'ROM' || lpad(nextval('room_service_code_seq')::text, 3, '0') WHERE service_code IS NULL;
UPDATE beds SET service_code = 'BED' || lpad(nextval('bed_service_code_seq')::text, 3, '0') WHERE service_code IS NULL;
ALTER TABLE rooms ALTER COLUMN service_code SET NOT NULL;
ALTER TABLE beds ALTER COLUMN service_code SET NOT NULL;
ALTER TABLE lab_test_masters ADD CONSTRAINT uq_lab_service_branch_code UNIQUE (branch_id, code);
ALTER TABLE radiology_procedures ADD CONSTRAINT uq_radiology_service_branch_code UNIQUE (branch_id, code);
ALTER TABLE rooms ADD CONSTRAINT uq_room_service_code UNIQUE (branch_id, service_code);
ALTER TABLE beds ADD CONSTRAINT uq_bed_service_code UNIQUE (branch_id, service_code);

-- Legacy SQL writers omit this new field; allocate it in the database for those inserts.
CREATE FUNCTION assign_room_bed_service_code() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF NEW.service_code IS NULL THEN
   IF TG_TABLE_NAME = 'rooms' THEN
     NEW.service_code := 'ROM' || lpad(nextval('room_service_code_seq')::text, 3, '0');
   ELSE
     NEW.service_code := 'BED' || lpad(nextval('bed_service_code_seq')::text, 3, '0');
   END IF;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER assign_room_service_code BEFORE INSERT ON rooms FOR EACH ROW EXECUTE FUNCTION assign_room_bed_service_code();
CREATE TRIGGER assign_bed_service_code BEFORE INSERT ON beds FOR EACH ROW EXECUTE FUNCTION assign_room_bed_service_code();

CREATE OR REPLACE VIEW ipd_pricing_inventory AS
 SELECT organization_id,branch_id,'IPD_WARD'::varchar AS kind,id AS service_id,code,name,ward_type AS category,status AS inventory_status,
 id AS ward_id,NULL::uuid AS room_id,NULL::uuid AS bed_id,NULL::uuid AS definition_version_id FROM wards WHERE deleted_at IS NULL
 UNION ALL SELECT organization_id,branch_id,'IPD_ROOM',id,service_code,COALESCE(room_name,room_number),room_type,status,
 ward_id,id,NULL,NULL FROM rooms WHERE deleted_at IS NULL
 UNION ALL SELECT organization_id,branch_id,'IPD_BED',id,service_code,bed_number,bed_type,status,ward_id,room_id,id,NULL FROM beds WHERE deleted_at IS NULL
 UNION ALL SELECT p.organization_id,p.branch_id,'IPD_PACKAGE',p.id,p.code,v.name,v.category,p.catalog_status,
 NULL,NULL,NULL,v.id FROM ipd_packages p JOIN ipd_package_versions v ON v.package_id=p.id AND v.version_number=p.current_version WHERE p.deleted_at IS NULL
 UNION ALL SELECT id,NULL,'IPD_ADMISSION',id,'STANDARD_ADMISSION','Standard admission','ADMISSION','ACTIVE',NULL,NULL,NULL,NULL FROM organizations
 UNION ALL SELECT id,NULL,'IPD_DEPOSIT',id,'ADVANCE_DEPOSIT','Advance deposit requirement','DEPOSIT','ACTIVE',NULL,NULL,NULL,NULL FROM organizations;

CREATE FUNCTION protect_catalog_service_code() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF TG_TABLE_NAME IN ('rooms','beds') THEN
   IF NEW.service_code IS DISTINCT FROM OLD.service_code THEN
     RAISE EXCEPTION 'Generated service code is immutable';
   END IF;
 ELSE
   IF NEW.code IS DISTINCT FROM OLD.code THEN
     RAISE EXCEPTION 'Generated service code is immutable';
   END IF;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER protect_lab_service_code BEFORE UPDATE ON lab_test_masters FOR EACH ROW EXECUTE FUNCTION protect_catalog_service_code();
CREATE TRIGGER protect_radiology_service_code BEFORE UPDATE ON radiology_procedures FOR EACH ROW EXECUTE FUNCTION protect_catalog_service_code();
CREATE TRIGGER protect_ward_service_code BEFORE UPDATE ON wards FOR EACH ROW EXECUTE FUNCTION protect_catalog_service_code();
CREATE TRIGGER protect_package_service_code BEFORE UPDATE ON ipd_packages FOR EACH ROW EXECUTE FUNCTION protect_catalog_service_code();
CREATE TRIGGER protect_room_service_code BEFORE UPDATE ON rooms FOR EACH ROW EXECUTE FUNCTION protect_catalog_service_code();
CREATE TRIGGER protect_bed_service_code BEFORE UPDATE ON beds FOR EACH ROW EXECUTE FUNCTION protect_catalog_service_code();
