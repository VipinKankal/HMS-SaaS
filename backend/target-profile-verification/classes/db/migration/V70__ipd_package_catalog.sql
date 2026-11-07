-- Branch scoped IPD catalog definitions. Revisions are immutable snapshots; status
-- transitions are tracked on the catalog row and do not affect patient billing.
CREATE TABLE ipd_packages (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    code VARCHAR(50) NOT NULL,
    current_version INTEGER NOT NULL DEFAULT 1,
    catalog_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ipd_packages_branch_code UNIQUE (branch_id, code),
    CONSTRAINT ck_ipd_packages_status CHECK (catalog_status IN ('DRAFT','ACTIVE','INACTIVE')),
    CONSTRAINT ck_ipd_packages_version CHECK (current_version > 0)
);

CREATE TABLE ipd_package_versions (
    id UUID PRIMARY KEY,
    package_id UUID NOT NULL REFERENCES ipd_packages(id),
    version_number INTEGER NOT NULL,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(50) NOT NULL,
    department_id UUID NOT NULL REFERENCES departments(id),
    description VARCHAR(2000) NOT NULL,
    room_category VARCHAR(100) NOT NULL,
    bed_category VARCHAR(100),
    included_days INTEGER NOT NULL,
    coverage_start_rule VARCHAR(100) NOT NULL,
    accommodation_notes VARCHAR(2000),
    clinical_eligibility_notes VARCHAR(2000),
    exclusions TEXT NOT NULL DEFAULT '',
    additional_charges_notes VARCHAR(2000),
    internal_notes VARCHAR(2000),
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ipd_package_version UNIQUE (package_id, version_number),
    CONSTRAINT ck_ipd_package_days CHECK (included_days > 0)
);

CREATE TABLE ipd_package_version_services (
    id UUID PRIMARY KEY,
    package_version_id UUID NOT NULL REFERENCES ipd_package_versions(id),
    service_type VARCHAR(40) NOT NULL,
    service_id UUID NOT NULL,
    service_name VARCHAR(250) NOT NULL,
    quantity INTEGER NOT NULL,
    coverage_notes VARCHAR(1000),
    service_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_ipd_package_service UNIQUE (package_version_id, service_type, service_id),
    CONSTRAINT ck_ipd_package_service_quantity CHECK (quantity > 0)
);

CREATE INDEX ix_ipd_packages_branch_status ON ipd_packages(branch_id, catalog_status);
CREATE INDEX ix_ipd_package_versions_package ON ipd_package_versions(package_id, version_number DESC);
