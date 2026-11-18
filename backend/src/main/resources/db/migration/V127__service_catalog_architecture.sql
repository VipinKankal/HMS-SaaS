-- Shared service-catalog metadata for the admin configuration workflow.
-- Existing clinical catalog tables remain the source of truth for their
-- category-specific fields; this layer stores cross-cutting metadata only.
ALTER TABLE service_masters ADD COLUMN IF NOT EXISTS service_category VARCHAR(30);
ALTER TABLE service_masters ADD COLUMN IF NOT EXISTS created_by UUID;
ALTER TABLE service_masters ADD COLUMN IF NOT EXISTS updated_by UUID;

UPDATE service_masters
   SET service_category = CASE
       WHEN upper(coalesce(service_type, '')) LIKE '%LAB%' THEN 'LABORATORY'
       WHEN upper(coalesce(service_type, '')) LIKE '%RADIO%' THEN 'RADIOLOGY'
       WHEN upper(coalesce(service_type, '')) LIKE '%IPD%' OR upper(coalesce(service_type, '')) LIKE '%PACKAGE%' THEN 'IPD_PACKAGE'
       ELSE 'WARD_ROOM_BED'
   END
 WHERE service_category IS NULL;

ALTER TABLE service_masters ADD CONSTRAINT chk_service_master_category
  CHECK (service_category IS NULL OR service_category IN ('LABORATORY','RADIOLOGY','IPD_PACKAGE','WARD_ROOM_BED'));
CREATE INDEX IF NOT EXISTS ix_service_masters_org_category
  ON service_masters (organization_id, service_category, status);

CREATE TABLE IF NOT EXISTS service_custom_values (
    id UUID PRIMARY KEY,
    service_id UUID NOT NULL REFERENCES service_masters(id),
    field_key VARCHAR(100) NOT NULL,
    custom_value VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_service_custom_value_non_blank CHECK (length(trim(custom_value)) > 0),
    CONSTRAINT uq_service_custom_value UNIQUE (service_id, field_key)
);
CREATE INDEX IF NOT EXISTS ix_service_custom_values_service ON service_custom_values(service_id);

CREATE TABLE IF NOT EXISTS service_audit_logs (
    id UUID PRIMARY KEY,
    service_id UUID NOT NULL REFERENCES service_masters(id),
    action VARCHAR(50) NOT NULL,
    old_value JSONB,
    new_value JSONB,
    changed_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_service_audit_logs_service_time
  ON service_audit_logs(service_id, created_at DESC);

-- The shared immutable pricing table is also used by the IPD pricing module.
ALTER TABLE service_price_versions DROP CONSTRAINT IF EXISTS chk_spv_kind;
ALTER TABLE service_price_versions ADD CONSTRAINT chk_spv_kind CHECK (service_kind IN (
  'DOCTOR_FEE','LAB_TEST','RADIOLOGY_PROCEDURE','IPD_PACKAGE',
  'IPD_WARD','IPD_ROOM','IPD_BED','IPD_ADMISSION','IPD_DEPOSIT'
));
