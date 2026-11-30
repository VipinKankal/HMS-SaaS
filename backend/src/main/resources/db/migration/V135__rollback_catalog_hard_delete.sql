DROP TRIGGER IF EXISTS lock_service_price_catalog_reference ON service_price_versions;
DROP TRIGGER IF EXISTS lock_ipd_price_catalog_reference ON ipd_price_operation_rows;
DROP TRIGGER IF EXISTS lock_ipd_package_service_catalog_reference ON ipd_package_version_services;
DROP TRIGGER IF EXISTS lock_ipd_package_coverage_catalog_reference ON ipd_package_coverage_versions;
DROP TRIGGER IF EXISTS lock_ipd_package_delivery_catalog_reference ON ipd_package_service_deliveries;
DROP TRIGGER IF EXISTS lock_ipd_package_consumption_catalog_reference ON ipd_package_consumption;
DROP TRIGGER IF EXISTS lock_lab_discount_catalog_reference ON lab_discounts;

DROP TRIGGER IF EXISTS guard_ward_hard_delete ON wards;
DROP TRIGGER IF EXISTS guard_room_hard_delete ON rooms;
DROP TRIGGER IF EXISTS guard_bed_hard_delete ON beds;
DROP TRIGGER IF EXISTS guard_ipd_package_category_hard_delete ON ipd_package_categories;
DROP TRIGGER IF EXISTS guard_radiology_procedure_hard_delete ON radiology_procedures;
DROP TRIGGER IF EXISTS guard_radiology_category_hard_delete ON radiology_procedure_categories;
DROP TRIGGER IF EXISTS guard_radiology_modality_hard_delete ON radiology_modalities;
DROP TRIGGER IF EXISTS guard_lab_test_hard_delete ON lab_test_masters;
DROP TRIGGER IF EXISTS guard_lab_category_hard_delete ON lab_test_categories;
DROP TRIGGER IF EXISTS guard_sample_type_hard_delete ON sample_types;

DROP FUNCTION IF EXISTS lock_catalog_reference_target();
DROP FUNCTION IF EXISTS guard_catalog_hard_delete();

ALTER TABLE rooms DROP CONSTRAINT IF EXISTS fk_rooms_ward_harddel;
ALTER TABLE beds
    DROP CONSTRAINT IF EXISTS fk_beds_ward_harddel,
    DROP CONSTRAINT IF EXISTS fk_beds_room_harddel;
ALTER TABLE bed_assignments DROP CONSTRAINT IF EXISTS fk_bed_assignments_bed_harddel;
ALTER TABLE lab_test_masters DROP CONSTRAINT IF EXISTS fk_lab_tests_sample_type_harddel;
ALTER TABLE lab_samples DROP CONSTRAINT IF EXISTS fk_lab_samples_sample_type_harddel;
ALTER TABLE lab_order_items DROP CONSTRAINT IF EXISTS fk_lab_order_items_test_harddel;
ALTER TABLE radiology_procedures DROP CONSTRAINT IF EXISTS fk_rad_procedures_category_harddel;
ALTER TABLE radiology_orders DROP CONSTRAINT IF EXISTS fk_rad_orders_procedure_harddel;
ALTER TABLE radiology_studies
    DROP CONSTRAINT IF EXISTS fk_rad_studies_procedure_harddel,
    DROP CONSTRAINT IF EXISTS fk_rad_studies_modality_harddel;

DELETE FROM role_permissions rp
USING permissions p
WHERE rp.permission_id = p.id
  AND p.code = 'CATALOG_HARD_DELETE';

DELETE FROM permissions
WHERE code = 'CATALOG_HARD_DELETE';
