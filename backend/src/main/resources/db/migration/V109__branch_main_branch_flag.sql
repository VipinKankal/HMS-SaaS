-- Phase 1: Main branch designation for branch registration.
-- A hospital may designate exactly one branch as its Main Branch; the partial unique index
-- enforces this at the database level so a duplicate Main Branch can never be persisted.
ALTER TABLE branches ADD COLUMN IF NOT EXISTS is_main_branch BOOLEAN NOT NULL DEFAULT FALSE;

CREATE UNIQUE INDEX IF NOT EXISTS uq_branches_organization_main_branch
    ON branches (organization_id)
    WHERE is_main_branch = TRUE;
