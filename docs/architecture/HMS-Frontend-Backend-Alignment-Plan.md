# HMS Frontend–Backend Alignment Plan

## Architecture constraints

The active HMS product runs within a shared multi-product SaaS platform. Shared
platform responsibilities are authentication, sessions, product registry,
organization identity, subscription infrastructure, RBAC, and audit/monitoring.
HMS retains hospital, branch, clinical, and operational business rules.

Every protected workflow must enforce the same scope in the UI and API:

| Role | Allowed scope |
| --- | --- |
| `SUPER_ADMIN` | Authorized platform-wide management |
| `HOSPITAL_OWNER` | Their organization and authorized branches |
| `HOSPITAL_ADMIN` | Assigned branch only |
| Clinical and operational staff | Authorized branch and role-specific records |

## Delivery rules

- No routed production page may depend on synthetic records, local authorization, or demo APIs.
- Frontend authorization improves usability only; the backend remains authoritative.
- Every mutation must use the real API and refresh from the API after success.
- Database tests run only against an explicitly isolated PostgreSQL database.
- Preserve approved workflows, permissions, applied Flyway migrations, and existing user changes.

## Work plan

| ID | Workstream | Scope | Completion evidence | Status |
| --- | --- | --- | --- | --- |
| P0 | Shared platform contract | Session selection, API client, JWT refresh/logout, tenant and branch context, common errors | Focused client tests plus backend security/controller tests | In progress — route-aware shared session selection covered by focused tests; direct bearer-header callers remain under audit |
| P1 | Super Admin | Hospitals, branches, subscriptions, plans, platform notifications | Form/table/action contract tests; permission and refresh checks | In progress — hospital deletion, subscription loading/error/retry, branch registration, branch details, hospital details aggregation, and platform notifications are aligned; focused regression tests cover all completed slices |
| P2 | Hospital Owner | Branch requests, subscriptions, notifications, hospital-admin lifecycle | Owner and organization isolation tests; failed-save behavior | Pending |
| P3 | Hospital Admin | Staff, pending actions, audit, notifications | Assigned-branch access tests; workflow action tests | Pending |
| P4 | Laboratory and Radiology | Active routed pages and API adapters | No active demo-provider dependency; release/QC/branch tests | Pending |
| P5 | Shared UI controls | Inputs, forms, tables, pagination, reusable action controls | Loading/empty/error/retry and accessibility checks | Pending |
| P6 | Integrated verification | All completed workflows | Lint, focused tests, build, isolated API/database checks | Pending |

## Per-screen contract checklist

### Inputs and forms

- Required, format, enum, and range validation match the request DTO.
- Server failures (400, 401, 403, 404, 409, 500) show an actionable UI state.
- Submit is disabled while a mutation is pending; cancel and reset do not create data.
- Repeated clicks cannot create duplicate requests.

### Tables

- Visible columns map to actual response fields, including null and empty values.
- Search, filter, sort, and pagination send the supported query contract.
- Loading, empty, error, retry, and pagination states do not fabricate records.
- Rows remain constrained to the current authorized tenant and branch.

### Action buttons

- Buttons call existing endpoints with the DTO fields required by the backend.
- Destructive actions require explicit confirmation and update the UI only after API success.
- Permission controls are backed by API authorization; hidden/disabled UI is never treated as security.
- Icon-only actions have accessible labels and meaningful busy/error feedback.

## Execution order

1. Super Admin hospitals, branches, and subscriptions.
2. Hospital Owner branch requests, subscriptions, notifications, and admin workflow.
3. Hospital Admin staff, pending actions, audit, and notifications.
4. Laboratory and Radiology active routed pages.
5. Shared API client plus reusable tables, forms, inputs, and action buttons.

Shared platform contract defects discovered in any workstream are fixed first because
they affect all roles.

## Current P0 finding

`frontend/src/services/apiClient.js` previously bound the exported `apiFetch`
function to the `SUPER_ADMIN` session, while Hospital Owner and Hospital Admin pages
also imported that function. It now selects the corresponding session manager from
the active role route; focused tests prove the owner and admin bearer token is used.
Direct bearer-header callers remain an explicit audit item.

## Confirmed contract blocker

`frontend/src/roles/hospital-admin/pages/OnboardingAdminInvitationPage.jsx`
calls the following routes, which have no matching backend controller mapping:

- `GET /api/v1/hospital-admin/invitations/{invitationId}`
- `POST /api/v1/hospital-admin/invitations/{invitationId}/accept`
- `POST /api/v1/hospital-admin/replacements/{replacementId}/accept`
- `POST /api/v1/hospital-admin/emergency-recovery/{emergencyRecoveryId}/accept`

The page also creates a local `hms-hospital-admin-auth` object without an access
token. It must not be treated as a valid authenticated session. The existing real
staff-invitation API is token-based (`/api/v1/staff/invitations/validate` and
`/api/v1/staff/invitations/accept`), but its DTO and workflow cannot be assumed to
be equivalent to Hospital Admin replacement or emergency-recovery onboarding.
