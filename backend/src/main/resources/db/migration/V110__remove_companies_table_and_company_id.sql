-- V110: Remove companies table and company_id column from all dependent tables
-- The company layer is removed; hierarchy becomes: SUPER_ADMIN -> Organization -> Branch

-- Step 1: Drop foreign key constraints referencing companies
ALTER TABLE organizations DROP CONSTRAINT IF EXISTS fk_organizations_company;
ALTER TABLE plans DROP CONSTRAINT IF EXISTS fk_plans_company;
ALTER TABLE add_on_plans DROP CONSTRAINT IF EXISTS add_on_plans_company_id_fkey;

-- Step 2: Drop unique constraints and indexes involving company_id
ALTER TABLE organizations DROP CONSTRAINT IF EXISTS uq_organizations_company_code;
ALTER TABLE plans DROP CONSTRAINT IF EXISTS uq_plans_company_code;
ALTER TABLE add_on_plans DROP CONSTRAINT IF EXISTS uq_add_on_plans_company_code;
DROP INDEX IF EXISTS ix_add_on_plans_company_status;
DROP INDEX IF EXISTS uq_roles_company_global_code;

-- Step 3: Drop company_id columns from dependent tables
ALTER TABLE organizations DROP COLUMN IF EXISTS company_id;
ALTER TABLE plans DROP COLUMN IF EXISTS company_id;
ALTER TABLE add_on_plans DROP COLUMN IF EXISTS company_id;
ALTER TABLE roles DROP COLUMN IF EXISTS company_id;
ALTER TABLE audit_logs DROP COLUMN IF EXISTS company_id;

-- Step 4: Add new unique constraints without company_id (platform-wide uniqueness)
ALTER TABLE organizations ADD CONSTRAINT uq_organizations_code UNIQUE (code);
ALTER TABLE plans ADD CONSTRAINT uq_plans_code UNIQUE (code);
ALTER TABLE add_on_plans ADD CONSTRAINT uq_add_on_plans_code UNIQUE (code);

-- Replacement indexes for status-based queries without company_id
CREATE INDEX IF NOT EXISTS ix_plans_status ON plans(status);
CREATE INDEX IF NOT EXISTS ix_add_on_plans_status ON add_on_plans(status);

-- Platform-scoped roles (organization_id IS NULL) need code uniqueness without company_id
CREATE UNIQUE INDEX IF NOT EXISTS uq_roles_platform_code
    ON roles (code)
    WHERE organization_id IS NULL;

-- Step 5: Drop companies table (only after all dependencies removed)
DROP TABLE IF EXISTS companies;
