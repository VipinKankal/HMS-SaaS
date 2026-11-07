-- Materialize outstanding owner onboarding actions that predate durable notification
-- publishing. Existing notification rows (including rows hidden by a clear cursor) are
-- intentionally left untouched so a cleared item is never resurrected.

INSERT INTO notifications (
    id, organization_id, branch_id, user_id, event_type, channel, title, body,
    status, attempt_count, max_attempts, sent_at, created_at, updated_at
)
SELECT gen_random_uuid(), bo.organization_id, bo.branch_id, bo.created_by,
       'BRANCH_PLAN_RECOMMENDED', 'IN_APP', 'Plan recommendation',
       'A plan recommendation is ready for ' || bo.branch_name_snapshot || '. Review it in Branches.',
       'SENT', 0, 3, bo.updated_at, bo.updated_at, bo.updated_at
FROM branch_onboarding bo
WHERE bo.created_by IS NOT NULL
  AND bo.recommended_plan_id IS NOT NULL
  AND bo.plan_recommendation_status = 'PENDING_OWNER_CONFIRMATION'
  AND bo.onboarding_status <> 'COMPLETED'
  AND bo.status NOT IN ('REJECTED', 'CANCELLED', 'ACCEPTED')
  AND bo.client_interest_status = 'INTERESTED'
  AND EXISTS (SELECT 1 FROM users u WHERE u.id = bo.created_by AND u.organization_id = bo.organization_id)
  AND NOT EXISTS (
      SELECT 1 FROM notifications n
      WHERE n.organization_id = bo.organization_id
        AND n.branch_id = bo.branch_id
        AND n.user_id = bo.created_by
        AND n.event_type = 'BRANCH_PLAN_RECOMMENDED'
  );

INSERT INTO notifications (
    id, organization_id, branch_id, user_id, event_type, channel, title, body,
    status, attempt_count, max_attempts, sent_at, created_at, updated_at
)
SELECT gen_random_uuid(), bo.organization_id, bo.branch_id, bo.created_by,
       'BRANCH_ADMIN_INVITE_AVAILABLE', 'IN_APP', 'Hospital Admin invitation available',
       'You can invite a Hospital Admin for ' || bo.branch_name_snapshot || '.',
       'SENT', 0, 3, bo.updated_at, bo.updated_at, bo.updated_at
FROM branch_onboarding bo
WHERE bo.created_by IS NOT NULL
  AND bo.invitation_id IS NULL
  AND bo.status IN ('APPROVED', 'ACTIVATED', 'INVITED', 'ACCEPTED')
  AND bo.client_interest_status = 'INTERESTED'
  AND (bo.onboarding_status = 'IN_PROGRESS'
       OR (bo.invitation_id IS NOT NULL AND bo.onboarding_status = 'COMPLETED'))
  AND (bo.reviewed_at IS NOT NULL OR bo.payment_verified_at IS NOT NULL OR bo.activated_at IS NOT NULL)
  AND (bo.visit_required = FALSE OR bo.visit_status = 'COMPLETED')
  AND EXISTS (SELECT 1 FROM users u WHERE u.id = bo.created_by AND u.organization_id = bo.organization_id)
  AND NOT EXISTS (
      SELECT 1 FROM notifications n
      WHERE n.organization_id = bo.organization_id
        AND n.branch_id = bo.branch_id
        AND n.user_id = bo.created_by
        AND n.event_type = 'BRANCH_ADMIN_INVITE_AVAILABLE'
  );
