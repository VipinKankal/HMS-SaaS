-- V25: Supporting indexes for subscription entitlement lookups (TD-004).
--
-- The TD-004 index audit was performed against a real PostgreSQL 14 schema built
-- from migrations V1..V24. It found that `subscriptions` carried only its
-- primary-key index, even though the entitlement gate queries it on every
-- branch-feature-checked request via:
--   * findFirstByBranchIdAndStatusIn(branchId, statuses)
--   * findByBranchIdAndStatus(branchId, status)
--   * findFirstByOrganizationIdAndBranchIdAndStatusInOrderByStartAtDesc(...)
--   * findFirstByOrganizationIdAndStatusIn(organizationId, statuses)
--   * findByOrganizationId / findByOrganizationIdAndStatus (paged)
--
-- These leading indexes keep those lookups off sequential scans as the table
-- grows. They are intentionally declared here rather than as unique
-- constraints, and are registered in the foundation index allowlist enforced by
-- DatabaseFoundationIntegrationTests.

CREATE INDEX ix_subscriptions_organization_status
    ON subscriptions (organization_id, status);

CREATE INDEX ix_subscriptions_branch_status
    ON subscriptions (branch_id, status);
