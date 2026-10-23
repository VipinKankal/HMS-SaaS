# Missing Notification Events Implemented

Date: 2026-10-23

## Added events

### Staff invitation accepted

- Source: `StaffInvitationService.accept`.
- Trigger: after token/email/organization checks succeed, account activation completes, and invitation state is saved as `ACCEPTED`.
- Recipient: invitation creator ID, unless absent or identical to the accepted user.
- Scope: invitation organization and branch.
- Event code: `STAFF_INVITATION_ACCEPTED`.
- Copy: identifies that a staff invitation was accepted for the branch; does not expose email, token, password or clinical data.
- Delivery: existing in-app notification event pipeline; it is committed with the business transition and retried using existing delivery behavior.
- Duplicate prevention: acceptance is single-use under the existing invitation row lock/status guard.
- Test: staff management integration asserts one notification for the stored inviter and branch.

### Subscription started

- Source: `SubscriptionActivationRequestService` first-login activation branches.
- Trigger: the existing guarded transition sets the subscription start/current period and completes linked onboarding.
- Recipient: exact request owner from `BranchOnboarding.createdBy`.
- Scope: onboarding organization and branch.
- Event code: `BRANCH_SUBSCRIPTION_STARTED`.
- Copy: confirms the first Hospital Admin login started the branch subscription.
- Delivery: existing in-app event pipeline in the same transaction; no notification is emitted if no onboarding owner exists.
- Duplicate prevention: existing pessimistic lock plus pending/current-period checks ensure only the transition that starts the subscription emits the event.
- Test status: backend notification suite passed; no dedicated activation integration assertion was added in this update.

## Preserved behavior

No appointment, queue, IPD, lab/radiology, billing, refund, renewal, user-role, shift, or patient event was emitted. Those require recipient, privacy, urgency and deep-link decisions. No subscription calculations, payment verification, approval gates, or clinical/billing permissions were changed. The owner onboarding Action Center remains the authoritative place for pending branch tasks, avoiding duplicate invitation prompts in the generic Inbox.
