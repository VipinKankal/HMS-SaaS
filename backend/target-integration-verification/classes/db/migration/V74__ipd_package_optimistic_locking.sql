-- V70 introduced IpdPackage as an optimistic-locking aggregate.  Existing
-- installations may already contain package rows, so add the required version
-- column as a forward-compatible, non-destructive schema correction.
ALTER TABLE ipd_packages
    ADD COLUMN IF NOT EXISTS row_version BIGINT NOT NULL DEFAULT 0;
