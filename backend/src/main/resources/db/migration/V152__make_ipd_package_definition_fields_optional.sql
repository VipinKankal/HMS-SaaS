ALTER TABLE ipd_package_versions
    ALTER COLUMN room_category DROP NOT NULL,
    ALTER COLUMN included_days DROP NOT NULL,
    ALTER COLUMN coverage_start_rule DROP NOT NULL;
