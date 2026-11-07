-- Additive IPD pricing. Existing catalog, invoices and legacy occupancy are preserved.
ALTER TABLE service_price_versions DROP CONSTRAINT chk_spv_kind;
ALTER TABLE service_price_versions ADD CONSTRAINT chk_spv_kind CHECK (service_kind IN
 ('DOCTOR_FEE','LAB_TEST','RADIOLOGY_PROCEDURE','IPD_ADMISSION','IPD_WARD','IPD_ROOM','IPD_BED','IPD_PACKAGE','IPD_DEPOSIT'));
ALTER TABLE service_price_versions ADD COLUMN ipd_pricing BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE service_price_versions ADD COLUMN ipd_definition_version_id UUID REFERENCES ipd_package_versions(id);
ALTER TABLE service_price_versions ADD CONSTRAINT ck_ipd_price CHECK (NOT ipd_pricing OR
 (service_kind LIKE 'IPD_%' AND status='PUBLISHED' AND version_number IS NOT NULL AND version_number>0
 AND operation_id IS NOT NULL AND currency_code IS NOT NULL AND appointment_type_id IS NULL));
CREATE UNIQUE INDEX uq_ipd_price_version ON service_price_versions
 (organization_id,service_kind,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),version_number) WHERE ipd_pricing;
CREATE UNIQUE INDEX uq_ipd_price_date ON service_price_versions
 (organization_id,service_kind,service_id,COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid),effective_from) WHERE ipd_pricing;
CREATE FUNCTION protect_ipd_price() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.ipd_pricing THEN RAISE EXCEPTION 'Published IPD prices are immutable'; END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER immutable_ipd_price BEFORE UPDATE OR DELETE ON service_price_versions FOR EACH ROW EXECUTE FUNCTION protect_ipd_price();

CREATE TABLE ipd_price_operations (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id), actor_id UUID NOT NULL REFERENCES users(id),
 mode VARCHAR(20) NOT NULL CHECK(mode IN ('INITIAL','REVISION')),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), published_at TIMESTAMPTZ
);
CREATE TABLE ipd_price_operation_rows (
 operation_id UUID NOT NULL REFERENCES ipd_price_operations(id), row_number INTEGER NOT NULL,
 kind VARCHAR(30) NOT NULL, service_id UUID NOT NULL, branch_id UUID REFERENCES branches(id),
 price NUMERIC(19,4) NOT NULL CHECK(price>=0), effective_from TIMESTAMPTZ NOT NULL,
 reason VARCHAR(500) NOT NULL, base_version_id UUID REFERENCES service_price_versions(id),
 definition_version_id UUID REFERENCES ipd_package_versions(id), PRIMARY KEY(operation_id,row_number)
);
CREATE TABLE ipd_pricing_events (event_key VARCHAR(300) PRIMARY KEY, created_at TIMESTAMPTZ NOT NULL DEFAULT now());

CREATE VIEW ipd_pricing_inventory AS
 SELECT organization_id,branch_id,'IPD_WARD'::varchar AS kind,id AS service_id,code,name,ward_type AS category,status AS inventory_status,
 id AS ward_id,NULL::uuid AS room_id,NULL::uuid AS bed_id,NULL::uuid AS definition_version_id FROM wards
 UNION ALL SELECT organization_id,branch_id,'IPD_ROOM',id,room_number,COALESCE(room_name,room_number),room_type,status,
 ward_id,id,NULL,NULL FROM rooms
 UNION ALL SELECT organization_id,branch_id,'IPD_BED',id,bed_number,bed_number,bed_type,status,ward_id,room_id,id,NULL FROM beds
 UNION ALL SELECT p.organization_id,p.branch_id,'IPD_PACKAGE',p.id,p.code,v.name,v.category,p.catalog_status,
 NULL,NULL,NULL,v.id FROM ipd_packages p JOIN ipd_package_versions v ON v.package_id=p.id AND v.version_number=p.current_version
 UNION ALL SELECT id,NULL,'IPD_ADMISSION',id,'STANDARD_ADMISSION','Standard admission','ADMISSION','ACTIVE',NULL,NULL,NULL,NULL FROM organizations
 UNION ALL SELECT id,NULL,'IPD_DEPOSIT',id,'ADVANCE_DEPOSIT','Advance deposit requirement','DEPOSIT','ACTIVE',NULL,NULL,NULL,NULL FROM organizations;

CREATE TABLE ipd_admission_pricing (
 admission_id UUID PRIMARY KEY REFERENCES admissions(id), organization_id UUID NOT NULL REFERENCES organizations(id),
 branch_id UUID NOT NULL REFERENCES branches(id), tariff_version_id UUID NOT NULL REFERENCES service_price_versions(id),
 amount NUMERIC(19,4) NOT NULL CHECK(amount>=0), currency_code CHAR(3) NOT NULL, scope_branch_id UUID,
 locked_at TIMESTAMPTZ NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE bed_assignments ADD COLUMN ipd_tariff_version_id UUID REFERENCES service_price_versions(id);
ALTER TABLE bed_assignments ADD COLUMN ipd_daily_tariff NUMERIC(19,4);
ALTER TABLE bed_assignments ADD COLUMN ipd_currency_code CHAR(3);
ALTER TABLE bed_assignments ADD COLUMN ipd_scope_branch_id UUID;
ALTER TABLE bed_assignments ADD CONSTRAINT ck_ipd_assignment_tariff CHECK
 (ipd_tariff_version_id IS NULL OR (ipd_daily_tariff IS NOT NULL AND ipd_daily_tariff>=0 AND ipd_currency_code IS NOT NULL));
CREATE FUNCTION protect_ipd_assignment_tariff() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.ipd_tariff_version_id IS NOT NULL AND (TG_OP='DELETE' OR
 ROW(OLD.ipd_tariff_version_id,OLD.ipd_daily_tariff,OLD.ipd_currency_code,OLD.ipd_scope_branch_id,OLD.assigned_at,OLD.admission_id,OLD.bed_id)
 IS DISTINCT FROM ROW(NEW.ipd_tariff_version_id,NEW.ipd_daily_tariff,NEW.ipd_currency_code,NEW.ipd_scope_branch_id,NEW.assigned_at,NEW.admission_id,NEW.bed_id))
 THEN RAISE EXCEPTION 'Locked IPD occupancy tariff is immutable'; END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER immutable_ipd_assignment_tariff BEFORE UPDATE OR DELETE ON bed_assignments FOR EACH ROW EXECUTE FUNCTION protect_ipd_assignment_tariff();
CREATE FUNCTION ipd_reject_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'IPD financial history is append only'; END $$;
CREATE TRIGGER immutable_ipd_admission_pricing BEFORE UPDATE OR DELETE ON ipd_admission_pricing FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();

CREATE TABLE ipd_charge_sources (
 id UUID PRIMARY KEY, admission_id UUID NOT NULL REFERENCES admissions(id),
 source_key VARCHAR(150) NOT NULL, patient_charge_id UUID NOT NULL UNIQUE REFERENCES patient_charges(id),
 calculation JSONB NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), UNIQUE(admission_id,source_key)
);
CREATE TRIGGER immutable_ipd_charge_sources BEFORE UPDATE OR DELETE ON ipd_charge_sources FOR EACH ROW EXECUTE FUNCTION ipd_reject_mutation();
CREATE INDEX ix_ipd_assignments_timeline ON bed_assignments(admission_id,assigned_at);
CREATE INDEX ix_ipd_charge_admission ON patient_charges(admission_id);
