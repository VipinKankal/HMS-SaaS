-- V76: Laboratory package pricing, discount and tax configuration foundation.
-- Forward-only. Does not modify V73/V74/V75 or any historical production data.

CREATE TABLE lab_package_prices (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id),
 package_id UUID NOT NULL REFERENCES lab_packages(id),
 composition_version_id UUID NOT NULL REFERENCES lab_package_composition_versions(id),
 branch_id UUID REFERENCES branches(id),
 package_price NUMERIC(19,4) NOT NULL CHECK(package_price>=0),
 mrp NUMERIC(19,4) CHECK(mrp>=0),
 hospital_selling_price NUMERIC(19,4) CHECK(hospital_selling_price>=0),
 effective_from TIMESTAMPTZ NOT NULL, reason VARCHAR(500) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED', version_number INTEGER NOT NULL CHECK(version_number>0),
  created_by UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT chk_lab_package_price_status CHECK(status IN ('PUBLISHED','SCHEDULED'))
);
-- PostgreSQL does not allow expressions inside a table UNIQUE constraint; use an expression index.
CREATE UNIQUE INDEX uq_lab_package_price ON lab_package_prices
 (organization_id, package_id, composition_version_id, COALESCE(branch_id,'00000000-0000-0000-0000-000000000000'::uuid), version_number);
CREATE INDEX ix_lab_package_price_effective ON lab_package_prices(package_id, composition_version_id, effective_from);

CREATE TABLE lab_discounts (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id),
 name VARCHAR(200) NOT NULL, kind VARCHAR(20) NOT NULL CHECK(kind IN ('PERCENTAGE','FIXED')),
 value NUMERIC(19,4) NOT NULL CHECK(value>=0),
 eligible_type VARCHAR(20) NOT NULL CHECK(eligible_type IN ('TEST','PACKAGE')),
 eligible_id UUID NOT NULL, branch_id UUID REFERENCES branches(id),
 effective_from TIMESTAMPTZ NOT NULL, effective_until TIMESTAMPTZ,
 reason VARCHAR(500), status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
 created_by UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CONSTRAINT chk_lab_discount_status CHECK(status IN ('DRAFT','ACTIVE','EXPIRED')),
 CONSTRAINT chk_lab_discount_percentage CHECK(kind<>'PERCENTAGE' OR value<=100)
);
CREATE INDEX ix_lab_discount_eligible ON lab_discounts(eligible_type, eligible_id, status);

CREATE TABLE lab_tax_rules (
 id UUID PRIMARY KEY, organization_id UUID NOT NULL REFERENCES organizations(id),
 rule_name VARCHAR(200) NOT NULL, service_category VARCHAR(200) NOT NULL,
 applicable_rate NUMERIC(19,4) NOT NULL CHECK(applicable_rate>=0),
 effective_from TIMESTAMPTZ NOT NULL, branch_id UUID REFERENCES branches(id),
 exemption_classification VARCHAR(100), version INTEGER NOT NULL DEFAULT 1,
 status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
 created_by UUID NOT NULL REFERENCES users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CONSTRAINT chk_lab_tax_rule_status CHECK(status IN ('DRAFT','VERIFIED','PUBLISHED','RETIRED'))
);
CREATE INDEX ix_lab_tax_rule_category ON lab_tax_rules(service_category, status);

CREATE TABLE laboratory_notification_dedup (
 event_key VARCHAR(250) PRIMARY KEY, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Permission catalog additions for laboratory package/pricing/discount/tax administration.
INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), v.code, v.name, v.module, v.action, v.status, NOW()
FROM (VALUES
 ('LAB_PACKAGE_CREATE','Create Laboratory Package','LABORATORY','CREATE','ACTIVE'),
 ('LAB_PACKAGE_UPDATE','Update Laboratory Package','LABORATORY','UPDATE','ACTIVE'),
 ('LAB_PACKAGE_DELETE','Deactivate Laboratory Package','LABORATORY','DELETE','ACTIVE'),
 ('LAB_PACKAGE_COMPOSITION_MANAGE','Manage Laboratory Package Composition','LABORATORY','MANAGE','ACTIVE'),
 ('LAB_PACKAGE_PRICE_SET','Set Laboratory Package Price','LABORATORY','PRICE_SET','ACTIVE'),
 ('LAB_PACKAGE_PRICE_PUBLISH','Publish Laboratory Package Price','LABORATORY','PRICE_PUBLISH','ACTIVE'),
 ('LAB_TEST_PRICE_SET','Set Laboratory Test Price','LABORATORY','PRICE_SET','ACTIVE'),
 ('LAB_TEST_PRICE_PUBLISH','Publish Laboratory Test Price','LABORATORY','PRICE_PUBLISH','ACTIVE'),
 ('LAB_BULK_PRICING','Perform Laboratory Bulk Pricing','LABORATORY','BULK_PRICING','ACTIVE'),
 ('LAB_DISCOUNT_MANAGE','Manage Laboratory Discount Configuration','LABORATORY','MANAGE','ACTIVE'),
 ('LAB_TAX_CONFIGURE','Configure Laboratory Tax Rule','LABORATORY','CONFIGURE','ACTIVE'),
 ('LAB_PRICING_ANALYTICS_VIEW','View Laboratory Pricing Analytics','LABORATORY','VIEW','ACTIVE'),
 ('LAB_NOTIFICATION_VIEW','View Laboratory Pricing Notifications','LABORATORY','VIEW','ACTIVE')
) AS v(code, name, module, action, status)
ON CONFLICT (code) DO NOTHING;
