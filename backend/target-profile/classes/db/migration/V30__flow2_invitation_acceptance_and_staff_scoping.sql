-- FLOW-02: Hospital Owner, Administrator Invitation & Staff Account Management.
-- Additive-only migration (no data reset). Three concerns:
--
--  1. Permission catalog gaps: V26 seeded USER_CREATE/UPDATE/DISABLE/UNLOCK and the
--     ROLE_*/PERMISSION_* codes but omitted USER_VIEW (read of the directory), ROLE_ASSIGN
--     and ROLE_REMOVE (used by UserRoleService.assign/remove), plus AUDIT_VIEW (the code
--     checks AUDIT_READ but the frontend route guard checks AUDIT_VIEW). Without these a
--     fresh DB denies every directory read / role assignment.
--  2. hospital_owner_invitations.branch_id: an administrator invitation must target a
--     specific branch so the accepting admin is scoped to it. Owner invitations leave it
--     NULL (the owner is org-wide). FK ON DELETE RESTRICT keeps a branch from being dropped
--     while an invitation still references it.
--  3. HOSPITAL_ADMIN_INVITATION email template, mirroring V29's owner template.

-- ---------------------------------------------------------------- (1) permissions ----
INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), v.code, v.name, v.module, v.action, v.status, NOW()
FROM (VALUES
    ('USER_VIEW',   'View User',     'USER', 'VIEW',   'ACTIVE'),
    ('ROLE_ASSIGN', 'Assign Role',   'RBAC', 'ASSIGN', 'ACTIVE'),
    ('ROLE_REMOVE', 'Remove Role',   'RBAC', 'REMOVE', 'ACTIVE'),
    ('AUDIT_VIEW',  'View Audit Log','AUDIT','VIEW',   'ACTIVE')
) AS v(code, name, module, action, status)
ON CONFLICT (code) DO NOTHING;

-- ------------------------------------------- (2) branch-scoped invitation target ----
ALTER TABLE hospital_owner_invitations
    ADD COLUMN IF NOT EXISTS branch_id UUID;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_hospital_owner_invitations_branch_id'
    ) THEN
        ALTER TABLE hospital_owner_invitations
            ADD CONSTRAINT fk_hospital_owner_invitations_branch_id
            FOREIGN KEY (branch_id) REFERENCES branches (id)
            ON DELETE RESTRICT ON UPDATE RESTRICT NOT DEFERRABLE;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS ix_hospital_owner_invitations_branch_id
    ON hospital_owner_invitations (branch_id);

-- -------------------------------------------- (3) administrator invite template ----
INSERT INTO notification_templates (
    id, organization_id, code, channel, subject_template, body_template,
    language_code, status, created_at, updated_at
) VALUES (
    'b2e3d4c5-6f7a-4b8c-9d0e-1f2a3b4c5d6e', NULL, 'HOSPITAL_ADMIN_INVITATION', 'EMAIL',
    'You have been invited to join {{organizationName}}',
    'Hello, you have been invited to join {{organizationName}} as a hospital administrator. Use the link below within the next {{expiresInDays}} days to accept the invitation and set up your account. If you were not expecting this invitation, you can safely ignore this email. {{inviteUrl}}',
    'en', 'ACTIVE', now(), now()
) ON CONFLICT (id) DO NOTHING;
