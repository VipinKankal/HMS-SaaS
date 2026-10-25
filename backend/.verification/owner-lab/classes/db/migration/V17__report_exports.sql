-- Reporting and asynchronous exports (spec 42, 56, 58).
-- A report export is a durable job entry: the request commits a PENDING row atomically with the
-- request, then a tenant-preserving background worker renders one of the authorized, paginated
-- reports to an object-storage file with controlled short-lived access. The database stores only
-- metadata and the server-generated storage key; the file bytes never live in the database.

CREATE TABLE report_exports (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID,
    report_code VARCHAR(80) NOT NULL,
    status VARCHAR(30) NOT NULL,
    parameters JSONB,
    row_count INTEGER,
    file_name VARCHAR(255),
    mime_type VARCHAR(150),
    file_size BIGINT,
    storage_provider VARCHAR(100),
    storage_key VARCHAR(1000),
    checksum VARCHAR(128),
    error_message TEXT,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    requested_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ
);

-- Dispatch poller: find PENDING exports that are due for rendering.
CREATE INDEX idx_report_exports_dispatch
    ON report_exports (status, created_at);

-- Tenant-scoped listing.
CREATE INDEX idx_report_exports_organization
    ON report_exports (organization_id, created_at DESC);
