-- FLOW-01: hospital owner invitation.
-- A super administrator onboards a hospital and sends the prospective owner a one-time
-- invitation link. Only the SHA-256 digest of the bearer token is persisted; the raw token
-- is embedded in the invitation URL and delivered through the notification pipeline, mirroring
-- the password-reset pattern (V18). Acceptance / owner onboarding is a separate flow and is
-- intentionally not implemented here.

CREATE TABLE hospital_owner_invitations (
    id UUID NOT NULL,
    organization_id UUID NOT NULL,
    email VARCHAR(255) NOT NULL,
    role_code VARCHAR(100),
    token_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT pk_hospital_owner_invitations PRIMARY KEY (id),
    CONSTRAINT uq_hospital_owner_invitations_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_hospital_owner_invitations_organization_id FOREIGN KEY (organization_id)
        REFERENCES organizations (id) ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE
);

CREATE INDEX ix_hospital_owner_invitations_organization_status
    ON hospital_owner_invitations (organization_id, status);

-- Global (organization-agnostic) email template used by the invitation flow.
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'a1d2c3b4-5e6f-4a7b-8c9d-0e1f2a3b4c5d', NULL, 'HOSPITAL_OWNER_INVITATION', 'EMAIL',
    'You have been invited to manage {{organizationName}}',
    'Hello, you have been invited as an owner of {{organizationName}}. Use the link below within the next {{expiresInDays}} days to accept the invitation. If you were not expecting this invitation, you can safely ignore this email. {{inviteUrl}}',
    'en', 'ACTIVE', now(), now()
);
