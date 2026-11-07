-- Additive radiology publication and billing snapshots. Legacy versions remain readable.
ALTER TABLE service_price_versions ADD COLUMN radiology_pricing BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE service_price_versions ADD CONSTRAINT chk_radiology_published CHECK
 (NOT radiology_pricing OR (service_kind='RADIOLOGY_PROCEDURE' AND status='PUBLISHED'
 AND version_number>0 AND operation_id IS NOT NULL AND appointment_type_id IS NULL
 AND currency_code IS NOT NULL AND price>=0));
CREATE UNIQUE INDEX uq_radiology_price_date ON service_price_versions
 (organization_id,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),effective_from)
 WHERE radiology_pricing;
CREATE UNIQUE INDEX uq_radiology_price_number ON service_price_versions
 (organization_id,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),version_number)
 WHERE radiology_pricing;
CREATE FUNCTION protect_radiology_price() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.service_kind='RADIOLOGY_PROCEDURE' THEN RAISE EXCEPTION 'Published radiology pricing is immutable'; END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER immutable_radiology_price BEFORE UPDATE OR DELETE ON service_price_versions
 FOR EACH ROW EXECUTE FUNCTION protect_radiology_price();
CREATE TABLE radiology_price_operations (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id),
 actor_id UUID NOT NULL REFERENCES users(id), currency_code VARCHAR(10) NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), published_at TIMESTAMPTZ
);
CREATE TABLE radiology_price_operation_rows (
 operation_id UUID NOT NULL REFERENCES radiology_price_operations(id), row_number INTEGER NOT NULL,
 procedure_id UUID NOT NULL REFERENCES radiology_procedures(id), branch_id UUID REFERENCES branches(id),
 price NUMERIC(19,4) NOT NULL CHECK(price>=0), previous_price NUMERIC(19,4),
 effective_from TIMESTAMPTZ NOT NULL, reason VARCHAR(500) NOT NULL,
 base_version_id UUID REFERENCES service_price_versions(id),
 PRIMARY KEY(operation_id,row_number)
);
CREATE TABLE IF NOT EXISTS radiology_catalog_events (
 event_key VARCHAR(250) PRIMARY KEY, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE radiology_pricing_events (
 event_key VARCHAR(250) PRIMARY KEY, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE patient_charges ADD COLUMN radiology_order_id UUID REFERENCES radiology_orders(id);
ALTER TABLE patient_charges ADD COLUMN radiology_pricing_version_id UUID REFERENCES service_price_versions(id);
ALTER TABLE patient_charges ADD COLUMN radiology_currency_code VARCHAR(10);
ALTER TABLE patient_charges ADD COLUMN radiology_procedure_name VARCHAR(200);
CREATE UNIQUE INDEX uq_radiology_order_charge ON patient_charges(radiology_order_id)
 WHERE radiology_order_id IS NOT NULL;
CREATE FUNCTION protect_radiology_charge_snapshot() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.radiology_order_id IS NOT NULL AND
  (TG_OP='DELETE' OR NEW.unit_price IS DISTINCT FROM OLD.unit_price
   OR NEW.gross_amount IS DISTINCT FROM OLD.gross_amount
   OR NEW.radiology_order_id IS DISTINCT FROM OLD.radiology_order_id
   OR NEW.radiology_pricing_version_id IS DISTINCT FROM OLD.radiology_pricing_version_id
   OR NEW.radiology_currency_code IS DISTINCT FROM OLD.radiology_currency_code
   OR NEW.radiology_procedure_name IS DISTINCT FROM OLD.radiology_procedure_name
   OR NEW.service_id IS DISTINCT FROM OLD.service_id OR NEW.quantity IS DISTINCT FROM OLD.quantity
   OR NEW.patient_id IS DISTINCT FROM OLD.patient_id OR NEW.branch_id IS DISTINCT FROM OLD.branch_id
   OR NEW.organization_id IS DISTINCT FROM OLD.organization_id) THEN
  RAISE EXCEPTION 'Radiology financial snapshot is immutable';
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER immutable_radiology_charge BEFORE UPDATE OR DELETE ON patient_charges
 FOR EACH ROW EXECUTE FUNCTION protect_radiology_charge_snapshot();
