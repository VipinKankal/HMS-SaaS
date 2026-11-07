-- V28: Support organization-level (single-branch) subscriptions in addition to branch-level.
--
-- A subscription with a NULL branch_id applies to the whole organization (hospital) and is
-- used when a hospital is configured with a single branch. A subscription with a non-null
-- branch_id continues to apply to exactly one branch and is used when a hospital has
-- multiple branches. Existing rows all carry a branch_id, so this change is backward
-- compatible and preserves current data and billing behaviour.

ALTER TABLE subscriptions ALTER COLUMN branch_id DROP NOT NULL;

-- Fast lookup of an organization-wide subscription (branch_id IS NULL).
CREATE INDEX ix_subscriptions_organization_branch_null
    ON subscriptions (organization_id)
    WHERE branch_id IS NULL;

-- An organization may hold at most one live organization-wide subscription.
CREATE UNIQUE INDEX uq_subscriptions_organization_active_scope
    ON subscriptions (organization_id)
    WHERE branch_id IS NULL AND status IN ('TRIAL', 'ACTIVE');
