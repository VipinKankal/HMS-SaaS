# HMS SaaS Complete Notification Event Inventory

Audit and implementation update: 2026-10-23

This inventory consolidates the previous source audit with the two added in-app transition events. It records only transitions found in the local application. A missing notification publisher is not treated as permission to invent a new business event.

## Implemented events

| Classification | Event and source | Trigger / eligibility | Recipient and scope | Channel / navigation | Deduplication and evidence |
|---|---|---|---|---|---|
| ALREADY_IMPLEMENTED | `OWNER_INVITATION_ISSUED` — `HospitalOwnerInvitationService` | Existing authorized owner provisioning invitation issue | Invitation email recipient; organization and optional branch | Email; invitation token route | Invitation record and single-use token; existing invitation tests |
| ALREADY_IMPLEMENTED | `STAFF_INVITATION_ISSUED` — `StaffInvitationService.issue` | Staff invitation persisted and queued | Staff email; organization and required branch | Email; invitation token route | Invitation status and single-use token; staff integration coverage |
| ALREADY_IMPLEMENTED | `PASSWORD_RESET_REQUEST` — `PasswordResetService` | Valid password reset request persisted | Account email | Email; reset token route | Existing token expiry/single-use behavior |
| IMPLEMENTED | `STAFF_INVITATION_ACCEPTED` — `StaffInvitationService.accept` | Invitation row locked, identity/token validated, account activated and invitation transitioned to ACCEPTED | Exact original inviter (`createdBy`); same organization and branch | In-app; staff invitation/directory context | Invitation's single-use status guard; added integration assertion |
| IMPLEMENTED | `BRANCH_SUBSCRIPTION_STARTED` — `SubscriptionActivationRequestService` | First successful qualifying Hospital Admin login commits the subscription start transition | Exact branch request owner (`BranchOnboarding.createdBy`); organization and branch | In-app; owner subscription page | Existing lock/status/current-period guards make the start transition once-only; publisher runs in the same transaction and materializes after commit |
| ALREADY_IMPLEMENTED, separate domain feed | `OWNER_BRANCH_ONBOARDING_ACTION` — owner onboarding APIs | Server-derived branch visit, recommendation, approval and invitation eligibility state | Authenticated owner, own organization/branches | Action Center `/hospital-owner/alerts` | Underlying onboarding state is authoritative. This is not duplicated into the generic Inbox. |

## Discovered candidates and disposition

| Classification | Candidate | Current local evidence | Why no generic publisher was added |
|---|---|---|---|
| NEEDS_BUSINESS_APPROVAL | Branch request, visit scheduled/completed, plan decision, invitation available | Existing owner action feed and Super Admin branch management expose these state transitions | The action feed is already authoritative and actionable. A second generic Inbox row could duplicate tasks; event visibility/count policy must be agreed first. |
| NEEDS_BUSINESS_APPROVAL | Appointment booking/reschedule/cancel/doctor assignment | Appointment service transitions exist | Recipient policy, notification copy/privacy, priority, and deep-link contract need confirmation. |
| NEEDS_BUSINESS_APPROVAL | OPD queue / receptionist task changes | Queue and worklist state exists | Must define which transitions are actionable and avoid polling/status noise. |
| NEEDS_BUSINESS_APPROVAL | IPD admission, transfer, discharge, bed cleaning/availability | Operational state exists in separate modules | Recipient and clinical/billing authorization boundaries need explicit event mapping. |
| NEEDS_BUSINESS_APPROVAL | Lab/radiology order, result and final report | Clinical workflow modules exist | Must distinguish draft from final/released results; no approved patient/doctor delivery policy or deep link was found. |
| NEEDS_BUSINESS_APPROVAL | Billing, payment, refund, SaaS renewal/expiry | Financial transitions/schedulers exist | Must preserve finance permissions and define recipient, timing and duplicate policy. No notification-triggered verification or billing changes were made. |
| NEEDS_BUSINESS_APPROVAL | Staff role/access/shift changes and admin handover | Staff/account management transitions exist | Need the approved user-facing transition list and recipient rules; no generic event was inferred from every update. |
| NOT_APPLICABLE | Patient notification shell | No authenticated patient dashboard route was found in the current frontend router | Do not expose patient notifications without an implemented authenticated route and matching backend policy. |

## Architecture and limitations

The central `NotificationEventPublisher` raises events from business services. `NotificationEventListener` persists the notification before business transaction commit and schedules delivery after commit; rollback drops the event. In-app events use the existing notification table, recipient, organization and branch columns and existing clear/read state. No new schema or retention policy was required for the added events.

The repository has no generic idempotency key or trusted deep-link field. For the added events, source state transitions already have single-use/row-lock guards. Other candidate events remain unimplemented until recipient and event identity rules are established. Existing authenticated role shells share the same Bell/Inbox; Owner onboarding actions remain separately authoritative to avoid duplicate actionable prompts.
