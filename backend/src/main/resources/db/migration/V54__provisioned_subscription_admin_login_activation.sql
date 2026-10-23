ALTER TABLE subscriptions
    ADD COLUMN activation_workflow VARCHAR(40);

COMMENT ON COLUMN subscriptions.activation_workflow IS
    'Identifies subscriptions created by the Super Admin hospital provisioning flow for first Hospital Admin login activation.';

-- Backfill existing provisioned hospitals: their initial subscription is associated with the
-- org-wide Hospital Owner invitation and has no branch-onboarding payment workflow.
UPDATE subscriptions s
SET activation_workflow = 'HOSPITAL_PROVISIONING_ADMIN_LOGIN'
WHERE s.status = 'PENDING'
  AND s.activation_workflow IS NULL
  AND EXISTS (
      SELECT 1
      FROM hospital_owner_invitations i
      WHERE i.organization_id = s.organization_id
        AND i.role_code = 'HOSPITAL_OWNER'
        AND i.branch_id IS NULL
  )
  AND NOT EXISTS (
      SELECT 1
      FROM branch_onboarding bo
      WHERE bo.subscription_id = s.id
  );
