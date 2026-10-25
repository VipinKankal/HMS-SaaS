-- A platform operator is not a hospital user.  Keeping organization_id nullable
-- for this narrow account type prevents inventing a dummy hospital tenant.
ALTER TABLE users ALTER COLUMN organization_id DROP NOT NULL;
ALTER TABLE user_roles ALTER COLUMN organization_id DROP NOT NULL;

CREATE UNIQUE INDEX uq_roles_company_global_code
    ON roles (company_id, code)
    WHERE organization_id IS NULL AND company_id IS NOT NULL;
