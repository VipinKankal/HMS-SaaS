-- Branch-scoped availability and reusable "Other" values. Existing catalog rows
-- remain untouched; these tables provide the explicit relationships required by
-- the Create Service workflow.
CREATE SEQUENCE IF NOT EXISTS service_master_code_seq;
SELECT setval('service_master_code_seq', COALESCE((SELECT max(substring(code from 4)::bigint)
    FROM service_masters WHERE code ~ '^SVC[0-9]+$'), 0) + 1, false);
CREATE TABLE IF NOT EXISTS branch_service_assignments (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    service_id UUID NOT NULL REFERENCES service_masters(id),
    availability_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (availability_status IN ('ACTIVE', 'INACTIVE')),
    assigned_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_branch_service_assignment UNIQUE (branch_id, service_id)
);
CREATE INDEX IF NOT EXISTS ix_branch_service_assignments_scope
    ON branch_service_assignments(organization_id, branch_id, availability_status);

CREATE TABLE IF NOT EXISTS branch_custom_options (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    field_key VARCHAR(100) NOT NULL,
    option_value VARCHAR(255) NOT NULL,
    normalized_value VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_branch_custom_option_value CHECK (length(btrim(option_value)) > 0),
    CONSTRAINT ck_branch_custom_option_normalized CHECK (length(btrim(normalized_value)) > 0),
    CONSTRAINT uq_branch_custom_option UNIQUE (branch_id, field_key, normalized_value)
);
CREATE INDEX IF NOT EXISTS ix_branch_custom_options_lookup
    ON branch_custom_options(organization_id, branch_id, field_key, status);

CREATE TABLE IF NOT EXISTS service_custom_option_selections (
    id UUID PRIMARY KEY,
    service_id UUID NOT NULL REFERENCES service_masters(id),
    custom_option_id UUID NOT NULL REFERENCES branch_custom_options(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_service_custom_option UNIQUE (service_id, custom_option_id)
);

CREATE TABLE IF NOT EXISTS ward_custom_option_selections (
    id UUID PRIMARY KEY,
    ward_id UUID NOT NULL REFERENCES wards(id),
    custom_option_id UUID NOT NULL REFERENCES branch_custom_options(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ward_custom_option UNIQUE (ward_id, custom_option_id)
);

CREATE TABLE IF NOT EXISTS room_custom_option_selections (
    id UUID PRIMARY KEY,
    room_id UUID NOT NULL REFERENCES rooms(id),
    custom_option_id UUID NOT NULL REFERENCES branch_custom_options(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_room_custom_option UNIQUE (room_id, custom_option_id)
);

CREATE TABLE IF NOT EXISTS bed_custom_option_selections (
    id UUID PRIMARY KEY,
    bed_id UUID NOT NULL REFERENCES beds(id),
    custom_option_id UUID NOT NULL REFERENCES branch_custom_options(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_bed_custom_option UNIQUE (bed_id, custom_option_id)
);
