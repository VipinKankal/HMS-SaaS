-- Additive extension; users, role assignments and doctor_profiles remain authoritative.
CREATE TABLE staff_professional_details (
    user_id UUID PRIMARY KEY REFERENCES users(id),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    branch_id UUID NOT NULL REFERENCES branches(id),
    role_code VARCHAR(100) NOT NULL,
    details JSONB NOT NULL,
    registration_number VARCHAR(100),
    registration_authority VARCHAR(220),
    credential_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED'
        CHECK (credential_status IN ('UNVERIFIED', 'VERIFIED', 'REJECTED', 'NOT_APPLICABLE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((registration_number IS NULL) = (registration_authority IS NULL))
);
CREATE INDEX ix_staff_professional_scope ON staff_professional_details(organization_id, branch_id);
CREATE UNIQUE INDEX uq_staff_registration_authority
    ON staff_professional_details(organization_id, lower(registration_authority), lower(registration_number))
    WHERE registration_number IS NOT NULL;

CREATE TABLE staff_creation_requests (
    organization_id UUID NOT NULL REFERENCES organizations(id),
    request_key UUID NOT NULL,
    created_by UUID NOT NULL REFERENCES users(id),
    payload_hash VARCHAR(64) NOT NULL,
    response JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (organization_id, request_key)
);
