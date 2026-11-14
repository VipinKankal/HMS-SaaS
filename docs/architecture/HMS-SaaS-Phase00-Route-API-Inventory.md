# HMS SaaS Phase 00 Route and API Inventory

Status: `PARTIAL` — static route, caller and controller matching is complete for
the first discovery slice; semantic DTO, permission and persistence matching is
still pending.

Reviewed: 2026-11-11

## Safety boundary

This inventory was read-only for application behavior. No frontend source,
backend source, database data, Flyway migration or GitHub configuration was
changed. Existing staged and unstaged changes were preserved.

## Route surface observed

The primary route assembly is [sections.jsx](../../frontend/src/routes/sections.jsx).
The static route declarations include:

- Super Admin hospitals, branches, plans, subscriptions, branch requests,
  notifications, system health and profile routes.
- Hospital Owner organization, branches, subscriptions, admins, reports,
  alerts, operations, pricing, profile and dynamic module routes.
- Hospital Admin dashboard, onboarding, staff, invitations, access, shifts,
  documents, checklists, audit, notifications and detail/action routes.
- Receptionist dashboard, patients, registration, appointments, scheduling,
  queue, billing, IPD and handover routes.
- Laboratory worklist, samples, result entry, reports, notifications and
  profile routes.
- Radiology dashboard, requests, image upload, QC, completed studies and
  notification routes.
- Doctor dashboard, appointments, patients, consultations, lab/radiology,
  templates, history and profile routes.

The route declarations are static evidence only. They do not prove that every
screen is backed by a real API or that backend authorization matches the UI.

## API transport inventory

### Expected shared transport

- Super Admin and most Owner pages use `apiFetch` from
  [apiClient.js](../../frontend/src/services/apiClient.js).
- Clinical and operational role services use `roleApiFetch` from
  [roleApiClient.js](../../frontend/src/services/roleApiClient.js).
- Session refresh and retry behavior is centralized in
  [sessionManager.js](../../frontend/src/services/sessionManager.js).

### Direct-caller findings

| Severity | Location | Observation | Classification |
| --- | --- | --- | --- |
| P0 audit | [PendingTasksReviewPage.jsx](../../frontend/src/roles/hospital-admin/pages/pending-tasks/PendingTasksReviewPage.jsx) | Direct `fetch` sends a manually read local-storage bearer token for list and review mutations | Confirmed shared-transport bypass; permission and retry behavior require focused audit |
| P0 audit | [BranchOperationsPage.jsx](../../frontend/src/roles/hospital-admin/pages/pending-tasks/BranchOperationsPage.jsx) | Direct `fetch` sends a manually read local-storage bearer token | Confirmed shared-transport bypass; branch scope and error handling require focused audit |
| P0 blocker | [OnboardingAdminInvitationPage.jsx](../../frontend/src/roles/hospital-admin/pages/OnboardingAdminInvitationPage.jsx) | Direct invitation fetch reads `hms-hospital-admin-auth`; login writes a local object without an access token | Confirmed invalid local-auth flow; already recorded in the master alignment plan |
| P1 audit | [ownerPortalClient.js](../../frontend/src/roles/hospital-owner/services/ownerPortalClient.js) | Axios client constructs its own `Authorization` header | Explicit adapter exception; must be compared with the shared session manager before any consolidation |
| Exception candidate | [SuperAdminForgotPasswordPage.jsx](../../frontend/src/roles/super-admin/pages/SuperAdminForgotPasswordPage.jsx) | Public forgot-password request uses direct `fetch` | Likely public-auth exception; verify error and timeout behavior, not automatically a defect |

No direct caller was changed during this pass.

## Demo-provider findings on routed pages

| Route family | Evidence | Current classification |
| --- | --- | --- |
| Receptionist | [ReceptionistLayout.jsx](../../frontend/src/roles/receptionist/ReceptionistLayout.jsx) mounts `DemoProvider`; routed pages consume `useDemo` and role-local mock/seed modules | P1/P2 contract blocker: real API migration and persistence proof pending |
| Laboratory | [LaboratoryLayout.jsx](../../frontend/src/roles/laboratory/LaboratoryLayout.jsx) mounts `LaboratoryDemoProvider`; worklist, samples, result and report pages consume the demo context | P1 contract blocker until each active page is proven API-backed |
| Radiology | [RadiologyLayout.jsx](../../frontend/src/roles/radiology/RadiologyLayout.jsx) mounts `RadiologyDemoProvider`; dashboard, request, upload, QC and completed-study pages consume the demo context | P1 contract blocker until each active page is proven API-backed |

The repository also contains real role API services for these areas. Their
existence does not prove that routed pages use them; caller migration must be
verified page by page.

## Confirmed frontend/backend mismatch

The frontend page [OnboardingAdminInvitationPage.jsx](../../frontend/src/roles/hospital-admin/pages/OnboardingAdminInvitationPage.jsx)
constructs these routes:

- `GET /api/v1/hospital-admin/invitations/{invitationId}`
- `POST /api/v1/hospital-admin/invitations/{invitationId}/accept`
- `POST /api/v1/hospital-admin/replacements/{replacementId}/accept`
- `POST /api/v1/hospital-admin/emergency-recovery/{emergencyRecoveryId}/accept`

Static backend search found staff invitation mappings in
[StaffController.java](../../backend/src/main/java/com/hms/modules/staff/controller/StaffController.java)
and the owner invitation mapping in
[HospitalOwnerInvitationController.java](../../backend/src/main/java/com/hms/modules/invitation/controller/HospitalOwnerInvitationController.java),
but no controller mapping for the four Hospital Admin onboarding paths above.
This remains a confirmed blocker. It must not be solved by inventing a backend
endpoint or by treating local storage as authenticated access.

## Real API service evidence

The following service families already contain real API adapters and should be
used as the comparison baseline during later phases:

- Laboratory: [laboratoryApiService.js](../../frontend/src/roles/laboratory/services/laboratoryApiService.js)
- Radiology: [radiologyApiService.js](../../frontend/src/roles/radiology/services/radiologyApiService.js)
- Receptionist: [receptionistApiService.js](../../frontend/src/roles/receptionist/services/receptionistApiService.js)
- Owner: [ownerBackendApi.js](../../frontend/src/roles/hospital-owner/services/ownerBackendApi.js)
- Shared auth/client: [apiClient.js](../../frontend/src/services/apiClient.js) and [roleApiClient.js](../../frontend/src/services/roleApiClient.js)

Backend controller mappings are present for many of these families, including
laboratory orders/samples/results, radiology studies/reports/PACS, receptionist
patients/appointments/IPD, owner subscriptions/invitations and shared
notifications. Exact DTO, HTTP status, permission and persistence matching is
not yet complete.

## Phase 00 conclusions

1. The route surface is broad and role-separated, but route existence is not
   equivalent to contract completion.
2. Direct bearer-header callers are a shared P0 audit item because they can
   diverge from route-aware session selection and common error handling.
3. Receptionist, Laboratory and Radiology active routes still require a
   caller-by-caller demo-provider audit before Phase 10 can pass.
4. Hospital Admin onboarding remains blocked by an actual missing backend
   contract and invalid local-auth behavior.
5. No implementation change is approved from this inventory alone.

## Next discovery slice

- Build the unique screen-to-endpoint matrix for Super Admin first, then Owner
  and Hospital Admin according to the roadmap priority.
- Match request payloads, response fields, status codes, permission annotations
  and refresh behavior for each mutation.
- Produce a separate evidence-backed change list before implementing any fix.

