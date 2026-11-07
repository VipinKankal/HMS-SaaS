-- Imaging charges retain the existing radiology procedure identity, which is not a service_masters row.
ALTER TABLE ipd_tax_versions DROP CONSTRAINT ipd_tax_versions_service_id_fkey;
ALTER TABLE ipd_tax_versions ADD COLUMN service_kind VARCHAR(30) NOT NULL DEFAULT 'BILLING_SERVICE'
 CHECK(service_kind IN ('BILLING_SERVICE','RADIOLOGY_PROCEDURE'));
