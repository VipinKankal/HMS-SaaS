CREATE SEQUENCE ipd_package_category_code_seq;

CREATE TABLE ipd_package_categories (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    code VARCHAR(50) NOT NULL,
    name VARCHAR(50) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ,
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_ipd_package_category_branch_code UNIQUE (branch_id, code),
    CONSTRAINT ck_ipd_package_category_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE UNIQUE INDEX uq_ipd_package_category_branch_name
    ON ipd_package_categories (organization_id, branch_id, lower(name))
    WHERE deleted_at IS NULL;

INSERT INTO ipd_package_categories (
    id, organization_id, branch_id, code, name, status, created_by, created_at, updated_at
)
SELECT
    gen_random_uuid(),
    p.organization_id,
    p.branch_id,
    'IPC' || lpad(nextval('ipd_package_category_code_seq')::text, 3, '0'),
    min(v.category),
    CASE WHEN bool_or(p.deleted_at IS NULL AND p.catalog_status = 'ACTIVE'
        AND p.current_version = v.version_number) THEN 'ACTIVE' ELSE 'INACTIVE' END,
    (array_agg(p.created_by))[1],
    min(v.created_at),
    now()
FROM ipd_package_versions v
JOIN ipd_packages p ON p.id = v.package_id
GROUP BY p.organization_id, p.branch_id, lower(v.category);

ALTER TABLE ipd_package_versions
    ADD COLUMN package_category_id UUID;

UPDATE ipd_package_versions v
SET package_category_id = c.id
FROM ipd_packages p, ipd_package_categories c
WHERE p.id = v.package_id
  AND c.organization_id = p.organization_id
  AND c.branch_id = p.branch_id
  AND lower(c.name) = lower(v.category);

ALTER TABLE ipd_package_versions
    ALTER COLUMN package_category_id SET NOT NULL,
    ADD CONSTRAINT fk_ipd_package_version_category
        FOREIGN KEY (package_category_id) REFERENCES ipd_package_categories(id);

CREATE INDEX ix_ipd_package_categories_branch_status
    ON ipd_package_categories (organization_id, branch_id, status)
    WHERE deleted_at IS NULL;
CREATE INDEX ix_ipd_package_versions_category
    ON ipd_package_versions (package_category_id);
