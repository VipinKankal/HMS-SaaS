-- V150: add Room Category (rooms.room_type) to IPD_BED category pricing keys.
--
-- Existing published price versions remain immutable.  A legacy key is migrated only
-- when the existing Bed scope resolves unambiguously to exactly one room_type.
-- Mixed Room Category scopes are left untouched and are intentionally not inherited
-- across categories, preventing an old broad key from overwriting either category.

-- V80's trigger rejects every update to a published price, including this derived-key migration.
DROP TRIGGER immutable_ipd_price ON service_price_versions;

UPDATE service_price_versions p
SET ipd_pricing_category_key =
        p.branch_id::varchar || ':' || s.ward_id::varchar || ':' ||
        upper(s.room_type) || ':' || upper(s.bed_type),
    updated_at = now()
FROM (
    SELECT d.branch_id,
           d.ward_id,
           upper(d.bed_type) AS bed_type,
           upper(r.room_type) AS room_type,
           count(*) AS matching_beds
    FROM beds d
    JOIN rooms r ON r.id = d.room_id
    WHERE d.deleted_at IS NULL
      AND r.deleted_at IS NULL
      AND d.branch_id IS NOT NULL
      AND d.ward_id IS NOT NULL
      AND r.room_type IS NOT NULL
    GROUP BY d.branch_id, d.ward_id, upper(d.bed_type), upper(r.room_type)
) s
WHERE p.ipd_pricing = true
  AND p.ipd_category_pricing = true
  AND p.service_kind = 'IPD_BED'
  AND p.branch_id = s.branch_id
  AND p.ipd_pricing_category_key =
      s.branch_id::varchar || ':' || s.ward_id::varchar || ':' || upper(s.bed_type)
  AND NOT EXISTS (
      SELECT 1
      FROM beds d2
      JOIN rooms r2 ON r2.id = d2.room_id
      WHERE d2.deleted_at IS NULL
        AND r2.deleted_at IS NULL
        AND d2.branch_id = s.branch_id
        AND d2.ward_id = s.ward_id
        AND upper(d2.bed_type) = upper(s.bed_type)
        AND upper(r2.room_type) <> upper(s.room_type)
  );

CREATE TRIGGER immutable_ipd_price
BEFORE UPDATE OR DELETE ON service_price_versions
FOR EACH ROW EXECUTE FUNCTION protect_ipd_price();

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
          d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(r.room_type) || ':' || upper(d.bed_type),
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
