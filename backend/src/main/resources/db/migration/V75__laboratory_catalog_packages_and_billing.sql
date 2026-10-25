CREATE TABLE lab_test_categories (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id),
 name VARCHAR(100) NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
 created_by UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CONSTRAINT uq_lab_test_category_name UNIQUE (organization_id, name),
 CONSTRAINT chk_lab_test_category_status CHECK(status IN ('ACTIVE','INACTIVE'))
);
CREATE TABLE lab_billing_units (
 id UUID PRIMARY KEY, code VARCHAR(30) NOT NULL UNIQUE, label VARCHAR(80) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE', CONSTRAINT chk_lab_billing_unit_status CHECK(status IN ('ACTIVE','INACTIVE'))
);
INSERT INTO lab_billing_units(id,code,label) VALUES
 (gen_random_uuid(),'TEST','Per test'),(gen_random_uuid(),'PANEL','Per panel'),(gen_random_uuid(),'SAMPLE','Per sample')
 ON CONFLICT(code) DO NOTHING;
ALTER TABLE lab_test_masters ADD COLUMN category_id UUID REFERENCES lab_test_categories(id);
ALTER TABLE lab_test_masters ADD COLUMN billing_unit_id UUID REFERENCES lab_billing_units(id);
ALTER TABLE lab_test_masters ADD COLUMN turnaround_hours NUMERIC(8,2);
ALTER TABLE lab_test_masters ADD COLUMN preparation_instructions TEXT;
ALTER TABLE lab_test_masters ADD COLUMN created_by UUID REFERENCES users(id);
ALTER TABLE lab_test_masters ADD COLUMN updated_by UUID REFERENCES users(id);
CREATE INDEX ix_lab_test_categories_org_status ON lab_test_categories(organization_id,status);

CREATE TABLE lab_packages (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id), code VARCHAR(50) NOT NULL,
 name VARCHAR(200) NOT NULL, description TEXT, catalog_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
 current_composition_version INTEGER NOT NULL DEFAULT 1, created_by UUID NOT NULL REFERENCES users(id),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_by UUID REFERENCES users(id), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CONSTRAINT uq_lab_package_org_code UNIQUE(organization_id,code),
 CONSTRAINT chk_lab_package_status CHECK(catalog_status IN ('ACTIVE','INACTIVE')),
 CONSTRAINT chk_lab_package_version CHECK(current_composition_version>0)
);
CREATE TABLE lab_package_composition_versions (
 id UUID PRIMARY KEY, package_id UUID NOT NULL REFERENCES lab_packages(id), version_number INTEGER NOT NULL CHECK(version_number>0),
 created_by UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CONSTRAINT uq_lab_package_composition_version UNIQUE(package_id,version_number)
);
CREATE TABLE lab_package_composition_items (
 composition_version_id UUID NOT NULL REFERENCES lab_package_composition_versions(id),
 test_id UUID NOT NULL REFERENCES lab_test_masters(id), test_code_snapshot VARCHAR(100) NOT NULL,
 test_name_snapshot VARCHAR(200) NOT NULL, PRIMARY KEY(composition_version_id,test_id)
);
CREATE TABLE lab_package_events(event_key VARCHAR(250) PRIMARY KEY, created_at TIMESTAMPTZ NOT NULL DEFAULT now());

ALTER TABLE patient_charges ADD COLUMN laboratory_order_item_id UUID REFERENCES lab_order_items(id);
ALTER TABLE patient_charges ADD COLUMN laboratory_pricing_version_id UUID REFERENCES service_price_versions(id);
CREATE UNIQUE INDEX uq_patient_charge_lab_order_item ON patient_charges(laboratory_order_item_id)
 WHERE laboratory_order_item_id IS NOT NULL;
ALTER TABLE patient_bill_items ADD COLUMN laboratory_order_item_id UUID REFERENCES lab_order_items(id);
CREATE UNIQUE INDEX uq_patient_bill_item_lab_order_item ON patient_bill_items(laboratory_order_item_id)
 WHERE laboratory_order_item_id IS NOT NULL;
CREATE TABLE lab_billing_service_links (
 test_id UUID NOT NULL REFERENCES lab_test_masters(id), branch_id UUID NOT NULL REFERENCES branches(id),
 service_id UUID NOT NULL UNIQUE REFERENCES service_masters(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 PRIMARY KEY(test_id,branch_id)
);
