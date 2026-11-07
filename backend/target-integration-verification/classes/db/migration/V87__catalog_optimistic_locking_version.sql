-- Add version column for optimistic locking on bulk update operations.
ALTER TABLE lab_test_masters ADD COLUMN version INTEGER NOT NULL DEFAULT 1;
ALTER TABLE radiology_procedures ADD COLUMN version INTEGER NOT NULL DEFAULT 1;
