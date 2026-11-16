ALTER TABLE organizations
    ALTER COLUMN hospital_setup_status SET DEFAULT 'SETUP_PENDING';

UPDATE organizations
SET hospital_setup_status = 'SETUP_COMPLETED'
WHERE hospital_setup_status = 'COMPLETED'
   OR (hospital_setup_status IN ('PENDING_SETUP', 'SETUP_PENDING') AND EXISTS (
       SELECT 1 FROM branches b WHERE b.organization_id = organizations.id AND b.is_main_branch = TRUE
   ));

UPDATE organizations
SET hospital_setup_status = 'SETUP_PENDING'
WHERE hospital_setup_status = 'PENDING_SETUP';
