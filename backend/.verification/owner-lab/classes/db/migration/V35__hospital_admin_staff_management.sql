-- V35: HOSPITAL_ADMIN Staff & Login Account Management backend.
-- Additive-only migration (no destructive change, no data reset). Concerns:
--
--  1. users.account_status: separates the authentication lifecycle
--     (PENDING_ACTIVATION / ACTIVE / SUSPENDED / DISABLED) from the employment status kept in
--     users.status (ACTIVE / INACTIVE). Existing rows default to ACTIVE so current accounts
--     keep working.
--  2. staff_invitations: branch-scoped one-time staff invitations (PENDING / SENT / ACCEPTED /
--     EXPIRED / FAILED / REVOKED). Only the SHA-256 digest of the bearer token is stored.
--  3. shift_definitions / staff_shifts: configurable duty shifts and staff duty assignments.
--  4. staff_onboarding_checklists: onboarding progress; some checkpoints are derived from
--     authoritative backend records, some are manual.
--  5. staff_document_metadata: staff-specific document categories, verification status and
--     expiry attached to the generic documents table.
--  6. Permissions HOSPITAL_ADMIN_DASHBOARD and STAFF_AUDIT_VIEW, seeded and linked to existing
--     HOSPITAL_ADMIN / HOSPITAL_OWNER organization roles so current tenants can use the new
--     dashboard and staff audit endpoints without re-provisioning.
--  7. STAFF_INVITATION email template for the notification pipeline.

-- ------------------------------------------------------------------ (1) account_status ----
ALTER TABLE users ADD COLUMN IF NOT EXISTS account_status VARCHAR(30);

UPDATE users SET account_status = 'ACTIVE' WHERE account_status IS NULL;

ALTER TABLE users ALTER COLUMN account_status SET DEFAULT 'ACTIVE';
ALTER TABLE users ALTER COLUMN account_status SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_users_account_status'
    ) THEN
        ALTER TABLE users
            ADD CONSTRAINT ck_users_account_status
            CHECK (account_status IN ('PENDING_ACTIVATION', 'ACTIVE', 'SUSPENDED', 'DISABLED'));
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS ix_users_account_status ON users (account_status);
CREATE INDEX IF NOT EXISTS ix_users_organization_account_status
    ON users (organization_id, account_status);

-- ----------------------------------------------------------- (2) staff_invitations ----
CREATE TABLE IF NOT EXISTS staff_invitations (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    user_id UUID,
    email VARCHAR(255) NOT NULL,
    role_code VARCHAR(100) NOT NULL,
    department_id UUID,
    token_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    resend_count INTEGER NOT NULL DEFAULT 0,
    last_sent_at TIMESTAMPTZ,
    created_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_staff_invitations_status'
    ) THEN
        ALTER TABLE staff_invitations
            ADD CONSTRAINT ck_staff_invitations_status
            CHECK (status IN ('PENDING', 'SENT', 'ACCEPTED', 'EXPIRED', 'FAILED', 'REVOKED'));
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_invitations_organization'
    ) THEN
        ALTER TABLE staff_invitations
            ADD CONSTRAINT fk_staff_invitations_organization
            FOREIGN KEY (organization_id) REFERENCES organizations (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_invitations_branch'
    ) THEN
        ALTER TABLE staff_invitations
            ADD CONSTRAINT fk_staff_invitations_branch
            FOREIGN KEY (branch_id) REFERENCES branches (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_invitations_user'
    ) THEN
        ALTER TABLE staff_invitations
            ADD CONSTRAINT fk_staff_invitations_user
            FOREIGN KEY (user_id) REFERENCES users (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_staff_invitations_token_hash ON staff_invitations (token_hash);
CREATE INDEX IF NOT EXISTS ix_staff_invitations_org_status
    ON staff_invitations (organization_id, status);
CREATE INDEX IF NOT EXISTS ix_staff_invitations_branch_status
    ON staff_invitations (branch_id, status);
CREATE INDEX IF NOT EXISTS ix_staff_invitations_org_email_status
    ON staff_invitations (organization_id, email, status);

-- --------------------------------------------------------- (3) shift scheduling ----
CREATE TABLE IF NOT EXISTS shift_definitions (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    start_time VARCHAR(5) NOT NULL,
    end_time VARCHAR(5) NOT NULL,
    crosses_midnight BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_shift_definitions_organization'
    ) THEN
        ALTER TABLE shift_definitions
            ADD CONSTRAINT fk_shift_definitions_organization
            FOREIGN KEY (organization_id) REFERENCES organizations (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_shift_definitions_branch'
    ) THEN
        ALTER TABLE shift_definitions
            ADD CONSTRAINT fk_shift_definitions_branch
            FOREIGN KEY (branch_id) REFERENCES branches (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_shift_definitions_branch_code
    ON shift_definitions (branch_id, code);

CREATE TABLE IF NOT EXISTS staff_shifts (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    user_id UUID NOT NULL,
    shift_definition_id UUID NOT NULL,
    shift_date DATE NOT NULL,
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
    notes TEXT,
    created_by UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_shifts_organization'
    ) THEN
        ALTER TABLE staff_shifts
            ADD CONSTRAINT fk_staff_shifts_organization
            FOREIGN KEY (organization_id) REFERENCES organizations (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_shifts_branch'
    ) THEN
        ALTER TABLE staff_shifts
            ADD CONSTRAINT fk_staff_shifts_branch
            FOREIGN KEY (branch_id) REFERENCES branches (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_shifts_user'
    ) THEN
        ALTER TABLE staff_shifts
            ADD CONSTRAINT fk_staff_shifts_user
            FOREIGN KEY (user_id) REFERENCES users (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_shifts_definition'
    ) THEN
        ALTER TABLE staff_shifts
            ADD CONSTRAINT fk_staff_shifts_definition
            FOREIGN KEY (shift_definition_id) REFERENCES shift_definitions (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS ix_staff_shifts_branch_date ON staff_shifts (branch_id, shift_date);
CREATE INDEX IF NOT EXISTS ix_staff_shifts_user_date ON staff_shifts (user_id, shift_date);
CREATE UNIQUE INDEX IF NOT EXISTS ux_staff_shifts_user_date_definition
    ON staff_shifts (user_id, shift_date, shift_definition_id);

-- ------------------------------------------------ (4) onboarding checklists ----
CREATE TABLE IF NOT EXISTS staff_onboarding_checklists (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    user_id UUID NOT NULL,
    profile_created BOOLEAN NOT NULL DEFAULT TRUE,
    role_assigned BOOLEAN NOT NULL DEFAULT FALSE,
    invitation_accepted BOOLEAN NOT NULL DEFAULT FALSE,
    account_activated BOOLEAN NOT NULL DEFAULT FALSE,
    documents_verified BOOLEAN NOT NULL DEFAULT FALSE,
    orientation_completed BOOLEAN NOT NULL DEFAULT FALSE,
    orientation_completed_by UUID,
    orientation_completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_checklists_user'
    ) THEN
        ALTER TABLE staff_onboarding_checklists
            ADD CONSTRAINT fk_staff_checklists_user
            FOREIGN KEY (user_id) REFERENCES users (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_staff_checklists_user
    ON staff_onboarding_checklists (user_id);
CREATE INDEX IF NOT EXISTS ix_staff_checklists_branch
    ON staff_onboarding_checklists (branch_id);

-- --------------------------------------------- (5) staff document metadata ----
CREATE TABLE IF NOT EXISTS staff_document_metadata (
    id UUID PRIMARY KEY,
    document_id UUID NOT NULL,
    organization_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    user_id UUID NOT NULL,
    category VARCHAR(50) NOT NULL,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    verified_by UUID,
    verified_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_staff_document_metadata_category'
    ) THEN
        ALTER TABLE staff_document_metadata
            ADD CONSTRAINT ck_staff_document_metadata_category
            CHECK (category IN ('QUALIFICATION', 'PROFESSIONAL_LICENSE',
                                'JOINING_DOCUMENT', 'IDENTITY_VERIFICATION', 'OTHER'));
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_staff_document_metadata_verification'
    ) THEN
        ALTER TABLE staff_document_metadata
            ADD CONSTRAINT ck_staff_document_metadata_verification
            CHECK (verification_status IN ('UNVERIFIED', 'VERIFIED', 'REJECTED', 'EXPIRED'));
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_document_metadata_document'
    ) THEN
        ALTER TABLE staff_document_metadata
            ADD CONSTRAINT fk_staff_document_metadata_document
            FOREIGN KEY (document_id) REFERENCES documents (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_staff_document_metadata_user'
    ) THEN
        ALTER TABLE staff_document_metadata
            ADD CONSTRAINT fk_staff_document_metadata_user
            FOREIGN KEY (user_id) REFERENCES users (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_staff_document_metadata_document
    ON staff_document_metadata (document_id);
CREATE INDEX IF NOT EXISTS ix_staff_document_metadata_user
    ON staff_document_metadata (user_id);
CREATE INDEX IF NOT EXISTS ix_staff_document_metadata_branch_status
    ON staff_document_metadata (branch_id, verification_status);

-- ------------------------------------------------------- (6) new permissions ----
INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), v.code, v.name, v.module, v.action, v.status, NOW()
FROM (VALUES
    ('HOSPITAL_ADMIN_DASHBOARD', 'View Hospital Admin Dashboard', 'STAFF', 'VIEW',   'ACTIVE'),
    ('STAFF_AUDIT_VIEW',         'View Staff Audit History',      'STAFF', 'VIEW',   'ACTIVE')
) AS v(code, name, module, action, status)
ON CONFLICT (code) DO NOTHING;

-- Link the new permissions to every existing HOSPITAL_ADMIN / HOSPITAL_OWNER organization role
-- so current tenants can use the new endpoints without waiting for role re-provisioning. The
-- document permissions are included so hospital administrators can manage staff document records
-- through the existing document subsystem.
INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
JOIN permissions p ON p.code IN (
        'HOSPITAL_ADMIN_DASHBOARD', 'STAFF_AUDIT_VIEW',
        'DOCUMENT_VIEW', 'DOCUMENT_UPLOAD', 'DOCUMENT_DOWNLOAD', 'DOCUMENT_DELETE')
WHERE r.code IN ('HOSPITAL_ADMIN', 'HOSPITAL_OWNER')
  AND r.status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

-- --------------------------------------------------- (7) staff invitation template ----
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'c3f4e5d6-7a8b-4c9d-8e1f-2a3b4c5d6e7f', NULL, 'STAFF_INVITATION', 'EMAIL',
    'You have been invited to join {{organizationName}}',
    'Hello, you have been invited to join {{organizationName}} as staff. Use the link below within the next {{expiresInDays}} days to accept the invitation, set your password and activate your account. If you were not expecting this invitation, you can safely ignore this email. {{inviteUrl}}',
    'en', 'ACTIVE', now(), now()
) ON CONFLICT (id) DO NOTHING;
