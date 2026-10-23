# Backend Business Event Audit

Audit date: 2026-10-23  
Scope: local repository only; no remote source or database reset used.

## Coverage and method

The backend contains **29 domain module directories** under `backend/src/main/java/com/hms/modules` and **137 `@Service` source files** across modules and role packages. The notification pipeline and business entry points for invitations, password reset, branch onboarding, subscriptions, appointments, OPD/IPD, staff, patient billing, laboratory, radiology, documents, and patient portal were searched and reviewed. The remaining modules were searched for notification publisher call sites and relevant event/status vocabulary. This is source-code discovery, not a claim that every method in all 137 services received line-by-line review.

## Actual event sources found

| Domain | Successful action / method | Existing transition or trigger | Actor and recipient | Notification evidence / restrictions |
|---|---|---|---|---|
| Hospital owner invitation | `HospitalOwnerInvitationService` invitation issuance (publisher call near `issue`) | Invitation is issued after existing provisioning eligibility | System/operator → invitation email | Publishes EMAIL to the invitation address, organization and optional branch. Payment-gated provisioning intent does not send early. No in-app row. |
| Staff onboarding | `StaffInvitationService.issue` / delivery path | Deliverable staff invitation is created | Authorized inviter → invitation email | Publishes EMAIL, branch scoped. Acceptance is single-use; no in-app acceptance event found. |
| Account security | `PasswordResetService` reset request | Valid reset token persisted | Requesting account → account email | Publishes `PASSWORD_RESET_REQUEST` EMAIL. Token remains time-limited and single use. No sensitive reset token in inbox. |
| Branch onboarding | Owner onboarding/branch services and `OwnerDashboardService` alerts | Existing request, visit, plan recommendation, invite eligibility and first-admin-login state | Owner and authorized Super Admin actions | Action feed is domain/API-derived, not generic notifications. Existing workflow/status rules preserved. |
| Appointments | `AppointmentService.create`, `update`, `updateStatus`, `confirm`, `checkIn`, `cancel`, `noShow`, `complete` | Existing appointment operations/status transitions | Patient, doctor, receptionist according to assignment/relationship | No notification publisher call found at these methods. Candidate events require approved recipient/content rules. |
| OPD / queue | `OpdVisitService.create`, `updateStatus`; `OpdQueueService.call`, `start` | Existing visit and queue changes | Assigned clinician and authorized desk users | No notification publisher call found. Queue may be high-volume; urgent/actionable thresholds need product approval. |
| IPD | IPD services and admission/bed/discharge entry points | Existing admission, transfer, bed, discharge transitions | Care team and authorized operations users | No notification publisher call found in notification pipeline. Clinical content must be minimized. |
| Laboratory | `LabOrderService.create`, `updateStatus` | Existing lab order and status change | Authorized lab role / ordering clinician | No notification publisher call found. Final-result notification needs verified release state and patient authorization. |
| Radiology / DICOM | `RadiologyOrderService.create`, `advanceStatus`; `RadiologyStudyService.schedule`, `start`, `complete`; `RadiologyReportService.finalize`, `amend`; PACS webhook | Existing order/study/report transitions | Authorized radiology role / ordering clinician | No notification publisher call found. Do not expose report contents in generic notifications. |
| Patient billing | `PatientPaymentService.create`, `completeFromGateway`; `PatientRefundService.request`, `approve`, `process` | Existing payment/refund workflow | Patient, billing and authorized approver as current policy allows | No notification publisher call found. No new approval gates added. |
| SaaS subscription/payment | `SubscriptionService`, `SaasPaymentService`, invoice services | Existing SaaS subscription, invoice and payment status transitions | Super Admin / hospital owner per existing access | No generic notification publisher call found for payment/renewal. Owner branch action feed covers only existing onboarding state. Do not change subscription start/approval lifecycle. |
| Staff access and shifts | `StaffAccessService`, `StaffRoleChangeService`, staff invitation methods | Account status/role/invitation changes | Hospital Admin and affected staff | Invitation email exists; no generic in-app event publisher found for access, shift or handover events. |

## Workflow and security boundaries

- Business service operations remain the source of truth. Notifications are not generated on inbox GET.
- Existing approved branch approval, payment verification and subscription start rules were not altered.
- The generic notification service derives tenant/user/branch identity from the authenticated principal for inbox operations. Cross-user list access is now denied even to a Super Admin; administration does not imply access to another user’s private inbox.
- Direct notifications retain row-level `read_at`; shared recipient-free broadcasts use `notification_user_read_state` so one recipient's read action cannot affect another recipient.
- Owner onboarding alerts remain on their existing owner-scoped API and action page. They are not silently converted into generic events.
- Do not create notifications containing clinical details. Any future clinical notification must use a minimal message and an authorized destination.

## Conflicts / unrelated inconsistencies

The requested event catalogue is broader than current publishers. The repository has valid business transitions with no corresponding notification producer. Adding those events is not automatically safe: recipient resolution, urgency thresholds, patient consent, event deduplication and expected notification volume require a product/business decision. No business behavior was changed to fill this gap.

