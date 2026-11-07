ALTER TABLE branch_onboarding
    ADD COLUMN IF NOT EXISTS plan_recommendation_status VARCHAR(30) NOT NULL DEFAULT 'NONE';

UPDATE branch_onboarding
SET plan_recommendation_status = 'PENDING_OWNER_CONFIRMATION'
WHERE recommended_plan_id IS NOT NULL
  AND plan_recommendation_status = 'NONE';
