ALTER TABLE service_price_versions
    ADD COLUMN ipd_category_pricing BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN ipd_pricing_category_key VARCHAR(300);

ALTER TABLE service_price_versions
    ADD CONSTRAINT ck_ipd_category_pricing
    CHECK (
        (ipd_category_pricing AND ipd_pricing
            AND service_kind IN ('IPD_BED', 'IPD_ROOM')
            AND ipd_pricing_category_key IS NOT NULL)
        OR (NOT ipd_category_pricing AND ipd_pricing_category_key IS NULL)
    );

ALTER TABLE ipd_price_operation_rows
    ADD COLUMN category_pricing BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN category_key VARCHAR(300);

ALTER TABLE ipd_price_operation_rows
    ADD CONSTRAINT ck_ipd_price_operation_category
    CHECK (
        (category_pricing AND kind IN ('IPD_BED', 'IPD_ROOM') AND category_key IS NOT NULL)
        OR (NOT category_pricing AND category_key IS NULL)
    );

CREATE INDEX ix_ipd_category_price_lookup
    ON service_price_versions
        (organization_id, service_kind, ipd_pricing_category_key, branch_id, effective_from DESC)
    WHERE ipd_pricing AND ipd_category_pricing;

CREATE OR REPLACE VIEW ipd_pricing_inventory AS
 SELECT organization_id,branch_id,'IPD_WARD'::varchar AS kind,id AS service_id,code,name,
        ward_type AS category,status AS inventory_status,id AS ward_id,NULL::uuid AS room_id,
        NULL::uuid AS bed_id,NULL::uuid AS definition_version_id,facility_setup_id,
        NULL::varchar AS bed_category_key,NULL::varchar AS room_category_key
 FROM wards WHERE deleted_at IS NULL
 UNION ALL
 SELECT organization_id,branch_id,'IPD_ROOM',id,service_code,COALESCE(room_name,room_number),
        room_type,status,ward_id,id,NULL,NULL,facility_setup_id,NULL::varchar,
        branch_id::varchar || ':' || ward_id::varchar || ':' || upper(room_type)
 FROM rooms WHERE deleted_at IS NULL
 UNION ALL
 SELECT d.organization_id,d.branch_id,'IPD_BED',d.id,d.service_code,d.bed_number,d.bed_type,d.status,
        d.ward_id,d.room_id,d.id,NULL,d.facility_setup_id,
        d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(d.bed_type),
        d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(r.room_type)
 FROM beds d LEFT JOIN rooms r ON r.id=d.room_id WHERE d.deleted_at IS NULL
 UNION ALL
 SELECT p.organization_id,p.branch_id,'IPD_PACKAGE',p.id,p.code,v.name,v.category,p.catalog_status,
        NULL,NULL,NULL,v.id,NULL,NULL,NULL
 FROM ipd_packages p
 JOIN ipd_package_versions v ON v.package_id=p.id AND v.version_number=p.current_version
 WHERE p.deleted_at IS NULL
 UNION ALL
 SELECT id,NULL,'IPD_ADMISSION',id,'STANDARD_ADMISSION','Standard admission','ADMISSION',
        'ACTIVE',NULL,NULL,NULL,NULL,NULL,NULL,NULL
 FROM organizations
 UNION ALL
 SELECT id,NULL,'IPD_DEPOSIT',id,'ADVANCE_DEPOSIT','Advance deposit requirement','DEPOSIT',
        'ACTIVE',NULL,NULL,NULL,NULL,NULL,NULL,NULL
 FROM organizations;
