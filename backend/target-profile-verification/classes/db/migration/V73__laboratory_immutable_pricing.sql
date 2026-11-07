ALTER TABLE service_price_versions ADD COLUMN lab_pricing BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE service_price_versions ADD COLUMN mrp NUMERIC(19,4);
ALTER TABLE service_price_versions ADD COLUMN selling_price NUMERIC(19,4);
ALTER TABLE service_price_versions ADD CONSTRAINT chk_lab_published CHECK
 (NOT lab_pricing OR (service_kind='LAB_TEST' AND status='PUBLISHED' AND version_number>0
 AND currency_code='INR' AND appointment_type_id IS NULL AND operation_id IS NOT NULL
 AND (mrp IS NULL OR mrp>=0) AND (selling_price IS NULL OR selling_price>=0)));
CREATE UNIQUE INDEX uq_lab_price_date ON service_price_versions
 (organization_id,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),effective_from)
 WHERE lab_pricing;
CREATE UNIQUE INDEX uq_lab_price_number ON service_price_versions
 (organization_id,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),version_number)
 WHERE lab_pricing;
CREATE FUNCTION protect_laboratory_price() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.lab_pricing THEN RAISE EXCEPTION 'Published laboratory pricing is immutable'; END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER immutable_laboratory_price BEFORE UPDATE OR DELETE ON service_price_versions
 FOR EACH ROW EXECUTE FUNCTION protect_laboratory_price();
CREATE TABLE laboratory_price_operations (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id),
 actor_id UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 published_at TIMESTAMPTZ
);
CREATE TABLE laboratory_price_operation_rows (
 operation_id UUID NOT NULL REFERENCES laboratory_price_operations(id), row_number INTEGER NOT NULL,
 test_id UUID NOT NULL REFERENCES lab_test_masters(id), branch_id UUID REFERENCES branches(id),
 price NUMERIC(19,4) NOT NULL CHECK(price>=0), mrp NUMERIC(19,4) CHECK(mrp>=0),
 selling_price NUMERIC(19,4) CHECK(selling_price>=0), effective_from TIMESTAMPTZ NOT NULL,
 reason VARCHAR(500) NOT NULL, base_version_id UUID REFERENCES service_price_versions(id),
 PRIMARY KEY(operation_id,row_number)
);
ALTER TABLE lab_order_items ADD COLUMN pricing_version_id UUID REFERENCES service_price_versions(id);
CREATE TABLE laboratory_pricing_events (
 event_key VARCHAR(250) PRIMARY KEY, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE laboratory_catalog_events (
 event_key VARCHAR(250) PRIMARY KEY, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
