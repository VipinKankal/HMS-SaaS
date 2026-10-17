-- V33: Add uniqueness constraints to prevent races and enforce subscription scope
-- Fail loudly if duplicates exist; do not auto-deduplicate.

-- Roles: unique (organization_id, code) for org-scoped roles
CREATE UNIQUE INDEX IF NOT EXISTS uq_roles_organization_code
    ON roles (organization_id, code)
    WHERE organization_id IS NOT NULL;

-- User roles: only one active assignment per (user_id, role_id)
CREATE UNIQUE INDEX IF NOT EXISTS uq_user_roles_user_role_active
    ON user_roles (user_id, role_id)
    WHERE status = 'ACTIVE';

-- Subscriptions: per-branch (non-null branch_id) active/trial uniqueness
CREATE UNIQUE INDEX IF NOT EXISTS uq_subscriptions_organization_branch_active
    ON subscriptions (organization_id, branch_id)
    WHERE branch_id IS NOT NULL AND status IN ('TRIAL', 'ACTIVE');
