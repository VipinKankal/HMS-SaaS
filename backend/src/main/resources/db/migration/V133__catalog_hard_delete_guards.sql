ALTER TABLE rooms
    ADD CONSTRAINT fk_rooms_ward_harddel
        FOREIGN KEY (ward_id) REFERENCES wards(id) NOT VALID;

ALTER TABLE beds
    ADD CONSTRAINT fk_beds_ward_harddel
        FOREIGN KEY (ward_id) REFERENCES wards(id) NOT VALID,
    ADD CONSTRAINT fk_beds_room_harddel
        FOREIGN KEY (room_id) REFERENCES rooms(id) NOT VALID;

ALTER TABLE bed_assignments
    ADD CONSTRAINT fk_bed_assignments_bed_harddel
        FOREIGN KEY (bed_id) REFERENCES beds(id) NOT VALID;

ALTER TABLE lab_test_masters
    ADD CONSTRAINT fk_lab_tests_sample_type_harddel
        FOREIGN KEY (sample_type_id) REFERENCES sample_types(id) NOT VALID;

ALTER TABLE lab_samples
    ADD CONSTRAINT fk_lab_samples_sample_type_harddel
        FOREIGN KEY (sample_type_id) REFERENCES sample_types(id) NOT VALID;

ALTER TABLE lab_order_items
    ADD CONSTRAINT fk_lab_order_items_test_harddel
        FOREIGN KEY (lab_test_master_id) REFERENCES lab_test_masters(id) NOT VALID;

ALTER TABLE radiology_procedures
    ADD CONSTRAINT fk_rad_procedures_category_harddel
        FOREIGN KEY (category_id) REFERENCES radiology_procedure_categories(id) NOT VALID;

ALTER TABLE radiology_orders
    ADD CONSTRAINT fk_rad_orders_procedure_harddel
        FOREIGN KEY (procedure_id) REFERENCES radiology_procedures(id) NOT VALID;

ALTER TABLE radiology_studies
    ADD CONSTRAINT fk_rad_studies_procedure_harddel
        FOREIGN KEY (procedure_id) REFERENCES radiology_procedures(id) NOT VALID,
    ADD CONSTRAINT fk_rad_studies_modality_harddel
        FOREIGN KEY (modality_id) REFERENCES radiology_modalities(id) NOT VALID;

INSERT INTO permissions (id, code, name, module, action, status, created_at)
VALUES (gen_random_uuid(), 'CATALOG_HARD_DELETE', 'Permanently delete unused catalog records',
        'CATALOG', 'HARD_DELETE', 'ACTIVE', now())
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, now()
FROM roles r
JOIN permissions p ON p.code = 'CATALOG_HARD_DELETE' AND p.status = 'ACTIVE'
WHERE r.code = 'HOSPITAL_OWNER'
  AND r.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM role_permissions rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

CREATE OR REPLACE FUNCTION lock_catalog_reference_target() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    target_table TEXT;
    target_id UUID;
    ref_organization UUID;
    ref_branch UUID;
    target_found BOOLEAN;
BEGIN
    CASE TG_TABLE_NAME
        WHEN 'service_price_versions' THEN
            target_id := NEW.service_id;
            ref_organization := NEW.organization_id;
            ref_branch := NEW.branch_id;
            target_table := CASE NEW.service_kind
                WHEN 'IPD_WARD' THEN 'wards'
                WHEN 'IPD_ROOM' THEN 'rooms'
                WHEN 'IPD_BED' THEN 'beds'
                WHEN 'IPD_PACKAGE' THEN 'ipd_packages'
                WHEN 'LAB_TEST' THEN 'lab_test_masters'
                WHEN 'RADIOLOGY_PROCEDURE' THEN 'radiology_procedures'
                ELSE NULL
            END;
        WHEN 'ipd_price_operation_rows' THEN
            target_id := NEW.service_id;
            ref_branch := NEW.branch_id;
            SELECT organization_id INTO ref_organization
            FROM ipd_price_operations WHERE id = NEW.operation_id;
            target_table := CASE NEW.kind
                WHEN 'IPD_WARD' THEN 'wards'
                WHEN 'IPD_ROOM' THEN 'rooms'
                WHEN 'IPD_BED' THEN 'beds'
                WHEN 'IPD_PACKAGE' THEN 'ipd_packages'
                ELSE NULL
            END;
        WHEN 'ipd_package_version_services' THEN
            target_id := NEW.service_id;
            SELECT p.organization_id, p.branch_id INTO ref_organization, ref_branch
            FROM ipd_package_versions v
            JOIN ipd_packages p ON p.id = v.package_id
            WHERE v.id = NEW.package_version_id;
            target_table := CASE NEW.service_type
                WHEN 'LAB' THEN 'lab_test_masters'
                WHEN 'RADIOLOGY' THEN 'radiology_procedures'
                ELSE NULL
            END;
        WHEN 'ipd_package_coverage_versions' THEN
            target_id := NEW.accommodation_service_id;
            SELECT organization_id, branch_id INTO ref_organization, ref_branch
            FROM ipd_packages WHERE id = NEW.package_id;
            target_table := CASE NEW.accommodation_kind
                WHEN 'IPD_WARD' THEN 'wards'
                WHEN 'IPD_ROOM' THEN 'rooms'
                ELSE NULL
            END;
        WHEN 'ipd_package_service_deliveries' THEN
            target_id := NEW.service_id;
            SELECT organization_id, branch_id INTO ref_organization, ref_branch
            FROM admissions WHERE id = NEW.admission_id;
            target_table := CASE NEW.service_type
                WHEN 'LAB' THEN 'lab_test_masters'
                WHEN 'RADIOLOGY' THEN 'radiology_procedures'
                ELSE NULL
            END;
        WHEN 'ipd_package_consumption' THEN
            target_id := NEW.service_id;
            SELECT organization_id, branch_id INTO ref_organization, ref_branch
            FROM ipd_package_activations WHERE id = NEW.activation_id;
            target_table := CASE NEW.service_type
                WHEN 'LAB' THEN 'lab_test_masters'
                WHEN 'RADIOLOGY' THEN 'radiology_procedures'
                ELSE NULL
            END;
        WHEN 'lab_discounts' THEN
            target_id := NEW.eligible_id;
            ref_organization := NEW.organization_id;
            ref_branch := NEW.branch_id;
            target_table := CASE NEW.eligible_type
                WHEN 'TEST' THEN 'lab_test_masters'
                ELSE NULL
            END;
        ELSE
            RETURN NEW;
    END CASE;

    IF target_table IS NULL THEN
        RETURN NEW;
    END IF;
    IF ref_organization IS NULL OR target_id IS NULL THEN
        RAISE EXCEPTION 'Catalog reference scope is unavailable'
            USING ERRCODE = '23503';
    END IF;

    EXECUTE format(
        'SELECT true FROM %I WHERE id = $1 AND organization_id = $2 AND '
        '(branch_id IS NULL OR $3 IS NULL OR branch_id IS NOT DISTINCT FROM $3) FOR KEY SHARE',
        target_table)
    INTO target_found
    USING target_id, ref_organization, ref_branch;

    IF target_found IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'Catalog reference target is unavailable'
            USING ERRCODE = '23503';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER lock_service_price_catalog_reference
    BEFORE INSERT OR UPDATE OF service_kind, service_id, organization_id, branch_id
    ON service_price_versions
    FOR EACH ROW EXECUTE FUNCTION lock_catalog_reference_target();

CREATE TRIGGER lock_ipd_price_catalog_reference
    BEFORE INSERT OR UPDATE OF kind, service_id, branch_id, operation_id
    ON ipd_price_operation_rows
    FOR EACH ROW EXECUTE FUNCTION lock_catalog_reference_target();

CREATE TRIGGER lock_ipd_package_service_catalog_reference
    BEFORE INSERT OR UPDATE OF service_type, service_id, package_version_id
    ON ipd_package_version_services
    FOR EACH ROW EXECUTE FUNCTION lock_catalog_reference_target();

CREATE TRIGGER lock_ipd_package_coverage_catalog_reference
    BEFORE INSERT OR UPDATE OF accommodation_kind, accommodation_service_id, package_id
    ON ipd_package_coverage_versions
    FOR EACH ROW EXECUTE FUNCTION lock_catalog_reference_target();

CREATE TRIGGER lock_ipd_package_delivery_catalog_reference
    BEFORE INSERT OR UPDATE OF service_type, service_id, admission_id
    ON ipd_package_service_deliveries
    FOR EACH ROW EXECUTE FUNCTION lock_catalog_reference_target();

CREATE TRIGGER lock_ipd_package_consumption_catalog_reference
    BEFORE INSERT OR UPDATE OF service_type, service_id, activation_id
    ON ipd_package_consumption
    FOR EACH ROW EXECUTE FUNCTION lock_catalog_reference_target();

CREATE TRIGGER lock_lab_discount_catalog_reference
    BEFORE INSERT OR UPDATE OF eligible_type, eligible_id, organization_id, branch_id
    ON lab_discounts
    FOR EACH ROW EXECUTE FUNCTION lock_catalog_reference_target();

CREATE OR REPLACE FUNCTION guard_catalog_hard_delete() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    has_reference BOOLEAN := FALSE;
BEGIN
    CASE TG_TABLE_NAME
        WHEN 'wards' THEN
            SELECT EXISTS (SELECT 1 FROM rooms WHERE ward_id = OLD.id)
                OR EXISTS (SELECT 1 FROM beds WHERE ward_id = OLD.id)
                OR EXISTS (SELECT 1 FROM bed_assignments a JOIN beds b ON b.id = a.bed_id WHERE b.ward_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ward_custom_option_selections WHERE ward_id = OLD.id)
                OR EXISTS (SELECT 1 FROM service_price_versions WHERE service_kind = 'IPD_WARD' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_price_operation_rows WHERE kind = 'IPD_WARD' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_package_coverage_versions
                           WHERE accommodation_kind = 'IPD_WARD' AND accommodation_service_id = OLD.id)
                INTO has_reference;
        WHEN 'rooms' THEN
            SELECT EXISTS (SELECT 1 FROM beds WHERE room_id = OLD.id)
                OR EXISTS (SELECT 1 FROM bed_assignments a JOIN beds b ON b.id = a.bed_id WHERE b.room_id = OLD.id)
                OR EXISTS (SELECT 1 FROM room_custom_option_selections WHERE room_id = OLD.id)
                OR EXISTS (SELECT 1 FROM service_price_versions WHERE service_kind = 'IPD_ROOM' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_price_operation_rows WHERE kind = 'IPD_ROOM' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_package_coverage_versions
                           WHERE accommodation_kind = 'IPD_ROOM' AND accommodation_service_id = OLD.id)
                INTO has_reference;
        WHEN 'beds' THEN
            SELECT upper(OLD.status) IN ('OCCUPIED', 'RESERVED')
                OR EXISTS (SELECT 1 FROM bed_assignments WHERE bed_id = OLD.id)
                OR EXISTS (SELECT 1 FROM bed_custom_option_selections WHERE bed_id = OLD.id)
                OR EXISTS (SELECT 1 FROM service_price_versions WHERE service_kind = 'IPD_BED' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_price_operation_rows WHERE kind = 'IPD_BED' AND service_id = OLD.id)
                INTO has_reference;
        WHEN 'ipd_package_categories' THEN
            SELECT EXISTS (SELECT 1 FROM ipd_package_versions WHERE package_category_id = OLD.id)
                INTO has_reference;
        WHEN 'radiology_procedures' THEN
            SELECT EXISTS (SELECT 1 FROM radiology_orders WHERE procedure_id = OLD.id)
                OR EXISTS (SELECT 1 FROM radiology_studies WHERE procedure_id = OLD.id)
                OR EXISTS (SELECT 1 FROM service_price_versions
                           WHERE service_kind = 'RADIOLOGY_PROCEDURE' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM radiology_price_operation_rows WHERE procedure_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_package_version_services
                           WHERE service_type = 'RADIOLOGY' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_package_service_deliveries
                           WHERE service_type = 'RADIOLOGY' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_package_consumption
                           WHERE service_type = 'RADIOLOGY' AND service_id = OLD.id)
                INTO has_reference;
        WHEN 'radiology_procedure_categories' THEN
            SELECT EXISTS (SELECT 1 FROM radiology_procedures WHERE category_id = OLD.id)
                INTO has_reference;
        WHEN 'radiology_modalities' THEN
            SELECT EXISTS (SELECT 1 FROM radiology_procedures WHERE modality_id = OLD.id)
                OR EXISTS (SELECT 1 FROM radiology_studies WHERE modality_id = OLD.id)
                INTO has_reference;
        WHEN 'lab_test_masters' THEN
            SELECT EXISTS (SELECT 1 FROM lab_order_items WHERE lab_test_master_id = OLD.id)
                OR EXISTS (SELECT 1 FROM lab_package_composition_items WHERE test_id = OLD.id)
                OR EXISTS (SELECT 1 FROM lab_billing_service_links WHERE test_id = OLD.id)
                OR EXISTS (SELECT 1 FROM laboratory_price_operation_rows WHERE test_id = OLD.id)
                OR EXISTS (SELECT 1 FROM service_price_versions WHERE service_kind = 'LAB_TEST' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM lab_discounts WHERE eligible_type = 'TEST' AND eligible_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_package_version_services WHERE service_type = 'LAB' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_package_service_deliveries WHERE service_type = 'LAB' AND service_id = OLD.id)
                OR EXISTS (SELECT 1 FROM ipd_package_consumption WHERE service_type = 'LAB' AND service_id = OLD.id)
                INTO has_reference;
        WHEN 'lab_test_categories' THEN
            SELECT EXISTS (SELECT 1 FROM lab_test_masters WHERE category_id = OLD.id)
                INTO has_reference;
        WHEN 'sample_types' THEN
            SELECT EXISTS (SELECT 1 FROM lab_test_masters WHERE sample_type_id = OLD.id)
                OR EXISTS (SELECT 1 FROM lab_samples WHERE sample_type_id = OLD.id)
                INTO has_reference;
        ELSE
            RAISE EXCEPTION 'Hard Delete is not enabled for table %', TG_TABLE_NAME
                USING ERRCODE = '42501';
    END CASE;

    IF has_reference THEN
        RAISE EXCEPTION 'Catalog record has retained dependencies'
            USING ERRCODE = '23503';
    END IF;
    RETURN OLD;
END;
$$;

CREATE TRIGGER guard_ward_hard_delete BEFORE DELETE ON wards
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_room_hard_delete BEFORE DELETE ON rooms
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_bed_hard_delete BEFORE DELETE ON beds
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_ipd_package_category_hard_delete BEFORE DELETE ON ipd_package_categories
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_radiology_procedure_hard_delete BEFORE DELETE ON radiology_procedures
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_radiology_category_hard_delete BEFORE DELETE ON radiology_procedure_categories
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_radiology_modality_hard_delete BEFORE DELETE ON radiology_modalities
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_lab_test_hard_delete BEFORE DELETE ON lab_test_masters
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_lab_category_hard_delete BEFORE DELETE ON lab_test_categories
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
CREATE TRIGGER guard_sample_type_hard_delete BEFORE DELETE ON sample_types
    FOR EACH ROW EXECUTE FUNCTION guard_catalog_hard_delete();
