-- Phase 4: Step tracking and unified audit tables
-- Supports six operational timelines and unified platform audit

CREATE TABLE hospital_registration_steps (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    step_number INTEGER NOT NULL,
    step_name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_hospital_registration_steps
    ON hospital_registration_steps(organization_id, step_number);

CREATE INDEX IF NOT EXISTS ix_hospital_registration_steps_org
    ON hospital_registration_steps(organization_id, step_number);

CREATE TABLE branch_setup_steps (
    id UUID PRIMARY KEY,
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    step_number INTEGER NOT NULL,
    step_name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_branch_setup_steps
    ON branch_setup_steps(branch_id, step_number);

CREATE INDEX IF NOT EXISTS ix_branch_setup_steps_branch
    ON branch_setup_steps(branch_id, step_number);

CREATE TABLE unified_audit_events (
    id UUID PRIMARY KEY,
    correlation_id UUID NOT NULL,
    organization_id UUID,
    branch_id UUID,
    actor_id UUID,
    actor_role VARCHAR(50),
    action VARCHAR(100) NOT NULL,
    module VARCHAR(100) NOT NULL,
    entity_type VARCHAR(100),
    entity_id UUID,
    old_values JSONB,
    new_values JSONB,
    outcome VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_unified_audit_org
    ON unified_audit_events(organization_id, created_at DESC);

CREATE INDEX IF NOT EXISTS ix_unified_audit_branch
    ON unified_audit_events(branch_id, created_at DESC);

CREATE INDEX IF NOT EXISTS ix_unified_audit_correlation
    ON unified_audit_events(correlation_id);

CREATE INDEX IF NOT EXISTS ix_unified_audit_actor
    ON unified_audit_events(actor_id);
