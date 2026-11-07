-- Extend the authoritative pricing history. Legacy single-fee versions remain intact.
ALTER TABLE service_price_versions ADD COLUMN follow_up_price NUMERIC(19,4);
ALTER TABLE service_price_versions ADD COLUMN version_number BIGINT;
ALTER TABLE service_price_versions ADD COLUMN operation_id UUID;
ALTER TABLE service_price_versions DROP CONSTRAINT chk_spv_status;
ALTER TABLE service_price_versions ADD CONSTRAINT chk_spv_status
 CHECK (status IN ('SCHEDULED','ACTIVE','SUPERSEDED','CANCELLED','PUBLISHED'));
ALTER TABLE service_price_versions ADD CONSTRAINT chk_spv_paired_fee
 CHECK (follow_up_price IS NULL OR (service_kind='DOCTOR_FEE' AND price>0 AND follow_up_price>0
 AND currency_code='INR' AND appointment_type_id IS NULL AND version_number>0 AND status='PUBLISHED'));
CREATE UNIQUE INDEX uq_spv_paired_version ON service_price_versions
 (organization_id,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),version_number)
 WHERE follow_up_price IS NOT NULL;
CREATE UNIQUE INDEX uq_spv_paired_date ON service_price_versions
 (organization_id,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),effective_from)
 WHERE follow_up_price IS NOT NULL;
CREATE FUNCTION protect_paired_doctor_price() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.follow_up_price IS NOT NULL THEN
  RAISE EXCEPTION 'Published doctor consultation versions are immutable';
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER immutable_paired_doctor_price BEFORE UPDATE OR DELETE ON service_price_versions
 FOR EACH ROW EXECUTE FUNCTION protect_paired_doctor_price();

CREATE TABLE doctor_fee_operations (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL, actor_id UUID NOT NULL,
 mode VARCHAR(20) NOT NULL CHECK(mode IN ('INITIAL','REVISION','IMPORT')),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), published_at TIMESTAMPTZ
);
CREATE TABLE doctor_fee_operation_rows (
 operation_id UUID NOT NULL REFERENCES doctor_fee_operations(id), row_number INTEGER NOT NULL,
 doctor_id UUID NOT NULL, branch_id UUID, new_fee NUMERIC(19,4) NOT NULL,
 follow_up_fee NUMERIC(19,4) NOT NULL, effective_from TIMESTAMPTZ NOT NULL,
 reason VARCHAR(500) NOT NULL, base_version_id UUID, PRIMARY KEY(operation_id,row_number)
);
CREATE TABLE doctor_fee_notification_events (
 event_key VARCHAR(250) PRIMARY KEY, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE appointments ADD COLUMN consultation_fee_version_id UUID;
ALTER TABLE appointments ADD COLUMN consultation_fee_snapshot NUMERIC(19,4);
ALTER TABLE appointments ADD COLUMN consultation_currency CHAR(3);
