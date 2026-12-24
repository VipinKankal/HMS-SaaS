CREATE TABLE consultation_investigations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    consultation_id UUID NOT NULL REFERENCES consultations(id) ON DELETE CASCADE,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    name VARCHAR(200) NOT NULL,
    modality VARCHAR(20) NOT NULL,
    source VARCHAR(20) NOT NULL,
    catalog_item_id UUID,
    notes TEXT,
    catalog_requested BOOLEAN NOT NULL DEFAULT FALSE,
    catalog_request_status VARCHAR(20) NOT NULL DEFAULT 'NONE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_consultation_investigations_name
        CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_consultation_investigations_modality
        CHECK (modality IN ('LAB', 'RADIOLOGY')),
    CONSTRAINT ck_consultation_investigations_source
        CHECK (source IN ('IN_HOUSE', 'EXTERNAL', 'CUSTOM')),
    CONSTRAINT ck_consultation_investigations_catalog_item
        CHECK ((source = 'IN_HOUSE' AND catalog_item_id IS NOT NULL)
            OR (source IN ('EXTERNAL', 'CUSTOM') AND catalog_item_id IS NULL)),
    CONSTRAINT ck_consultation_investigations_catalog_request
        CHECK ((catalog_requested AND catalog_request_status IN ('PENDING', 'APPROVED', 'REJECTED'))
            OR (NOT catalog_requested AND catalog_request_status = 'NONE'))
);

CREATE INDEX idx_consultation_investigations_consultation
    ON consultation_investigations (consultation_id, created_at, id);

CREATE INDEX idx_consultation_investigations_tenant
    ON consultation_investigations (organization_id, branch_id);
