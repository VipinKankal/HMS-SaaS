# Notification Condition Mapping

Audit date: 2026-10-23

This mapping records implemented rules found in the code. It does not enable new business notifications.

| Event source | Trigger / eligibility | Recipient resolution | Inbox visibility / handling |
|---|---|---|---|
| Hospital owner invitation service | Invitation delivery record created; provisioning's payment-gated intent path explicitly does not send email before eligibility | Invitation email, organization and optional branch; no user ID until account exists | EMAIL delivery only; excluded from in-app inbox. |
| Staff invitation service | Deliverable invitation created | Target invitation email and branch | EMAIL delivery only; excluded from in-app inbox. |
| Password reset service | Valid reset request creates a time-limited token | Target user ID and email | EMAIL delivery only; excluded from in-app inbox. Reset delivery does not itself reset credentials. |
| Owner branch onboarding API | State reflects visit required/scheduled/in progress/completed, pending recommendation, invitation eligibility or first admin login | Authenticated organization owner via owner-scoped endpoints | Rendered as actionable role workflow on Owner Alerts; completed/ineligible/resolved items are filtered according to onboarding status. Invitation eligibility uses backend `invitationEligible` / locked state and completed-visit requirement. |
| Generic in-app event row | Persisted by transaction event listener only when producer publishes an event | User ID or recipient-free organization/branch broadcast | Eligible `IN_APP` rows only; scheduled time must be due; delivery state must not be failed/cancelled; read remains visible; clear cursor excludes prior rows. |

## Eligibility vs visibility

- **Event eligibility:** domain services publish at the state transition; GET inbox requests do not create notifications.
- **Recipient resolution:** producer-provided user/email and branch are persisted; inbox access is additionally constrained by the authenticated organization and principal branch.
- **Inbox state:** `read_at` changes unread count but keeps the row in history. Clear advances a per-user/per-branch cursor without deleting source data. Scheduled future and email-only deliveries are excluded from the in-app inbox.
- **Broadcast semantics:** only recipient-free `IN_APP` rows are treated as organization/branch broadcasts. Email-addressed rows with a null `user_id` are not broadcast to all users.

## Role-wise business rules found vs requested catalogue

| Role | Implemented evidence | Not found in current publisher inventory |
|---|---|---|
| SUPER_ADMIN | Shared inbox can display authorized in-app rows. | Payment evidence/verification, onboarding exception, renewal/expiry and branch verification notification publishers were not found. Current approved onboarding workflow uses owner-scoped branch APIs and does not require owner payment proof before invitation eligibility. |
| HOSPITAL_OWNER | Owner alert API and onboarding-derived visit, recommendation, invitation and subscription-start action messages; invitation eligibility is backend-driven. | These derived action messages are not all generic notification rows and their read override is not persisted in PostgreSQL. |
| HOSPITAL_ADMIN | Staff invitation delivery event exists. | Invitation accepted, activation, account access, duty/shift and handover in-app event publishers were not found in the notification module call-site audit. |
| RECEPTIONIST | Shared inbox is available in its authenticated layout. | Appointment, queue, admission, discharge and admin-task event publishers were not found. |
| DOCTOR | Shared inbox is available through StaffHome doctor dashboard route. | Assigned appointment, queue, finalized lab/radiology report and consultation task publishers were not found. |
| LAB / RADIOLOGY | No distinct dashboard shell exists in the current router; these roles use StaffHome. | Order, assignment, processing and finalization in-app publishers were not found. |
| PATIENT | No authenticated patient dashboard route exists in the current router. | Appointment, follow-up and report-availability in-app publishers were not found. |

## Suppression / exclusion conditions

- Tenant and branch authorization are security rules and remain enforced.
- `notification_inbox_state.cleared_before` is recipient-specific user choice, not business-event suppression.
- Future scheduled notices wait for their scheduled time; cancelled/failed and email-only rows do not appear in the in-app inbox.
- Owner workflow suppresses stale payment alerts when invitation eligibility exists, avoids offering duplicate branch admin invites, and keeps completed/activated/first-admin-login workflows from appearing as pending actions. These are preserved.
- No arbitrary notification-type exclusions were added to generic inbox rendering.
