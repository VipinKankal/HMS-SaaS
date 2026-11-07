-- Retain the effective branch/central base independently of the latest scope version.
ALTER TABLE laboratory_price_operation_rows
    ADD COLUMN effective_base_version_id UUID REFERENCES service_price_versions(id);
