-- Branch setup subscriptions now start their billing period on the assigned
-- Hospital Admin's first successful login after the owner invitation is sent.
UPDATE subscriptions s
SET activation_workflow = 'HOSPITAL_PROVISIONING_ADMIN_LOGIN'
FROM branch_onboarding bo
WHERE bo.subscription_id = s.id
  AND s.status = 'PENDING'
  AND s.activation_workflow IS NULL
  AND bo.onboarding_status <> 'INCOMPLETE';
