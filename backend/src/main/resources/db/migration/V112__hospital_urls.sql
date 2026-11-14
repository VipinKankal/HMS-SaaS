-- Phase 1: Private Hospital URL lifecycle tables
-- Supports RESERVED -> ACTIVE -> LOCKED status transitions
-- Locking blocks portal access without deleting URL or hospital data

CREATE TABLE hospital_urls (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    url_slug VARCHAR(100) NOT NULL UNIQUE,
    full_url VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'RESERVED',
    reserved_at TIMESTAMPTZ,
    activated_at TIMESTAMPTZ,
    locked_at TIMESTAMPTZ,
    unlocked_at TIMESTAMPTZ,
    locked_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_hospital_urls_organization
    ON hospital_urls(organization_id);

CREATE INDEX IF NOT EXISTS ix_hospital_urls_status
    ON hospital_urls(status);

CREATE INDEX IF NOT EXISTS ix_hospital_urls_slug
    ON hospital_urls(url_slug);

CREATE TABLE hospital_url_history (
    id UUID PRIMARY KEY,
    hospital_url_id UUID NOT NULL REFERENCES hospital_urls(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    old_status VARCHAR(20),
    new_status VARCHAR(20),
    actor_id UUID,
    actor_role VARCHAR(50),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_hospital_url_history_url_id
    ON hospital_url_history(hospital_url_id);

CREATE INDEX IF NOT EXISTS ix_hospital_url_history_created_at
    ON hospital_url_history(created_at DESC);
