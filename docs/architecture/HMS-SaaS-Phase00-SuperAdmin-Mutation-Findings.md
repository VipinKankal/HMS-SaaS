# HMS SaaS Phase 00 Super Admin Mutation Findings

Reviewed: 2026-11-11

## Confirmed finding SA-001 — hospital edit DTO mismatch

### Expected

`PUT /api/v1/organizations/{id}` must receive the backend
`OrganizationRequest` contract and preserve required organization state.

### Actual

The edit branch in [CreateHospitalPage.jsx](../../frontend/src/roles/super-admin/pages/hospitals/CreateHospitalPage.jsx)
uses the same `buildPayload()` as registration. It sends fields such as
`hospitalName`, `hospitalType`, `officialEmail`, `contactNumber`, `address` and
owner-specific fields.

The backend [OrganizationController.java](../../backend/src/main/java/com/hms/modules/organization/controller/OrganizationController.java)
binds the edit request to `OrganizationRequest`, whose contract requires
`name`, `email`, `timezone`, `currencyCode` and `status`, and uses organization
field names such as `phone`, `addressLine1` and `postalCode`.

### Root cause evidence

- Frontend edit URL and shared payload builder: `CreateHospitalPage.jsx`.
- Backend edit mapping: `OrganizationController.update(...)`.
- Backend required DTO fields: `OrganizationRequest.java`.
- Registration uses a different valid contract at
  `/api/v1/super-admin/hospital-registrations`, which explains why the same
  payload is valid for create but not for edit.

### Risk

An edit submission can fail server-side validation or omit organization fields.
This is a real contract defect, not a cosmetic issue. No database mutation was
attempted during this audit.

### Minimal fix proposal

Use separate payload builders:

1. Keep the existing registration payload for
   `/api/v1/super-admin/hospital-registrations`.
2. Map edit values to `OrganizationRequest` names and preserve the loaded
   organization `status`, `timezone` and `currencyCode` instead of inventing
   values.
3. Add a focused request-body regression test for create versus edit.
4. Verify 400 validation handling, successful reload and persistence through a
   safe API/integration test environment.

The loaded response DTO confirms that `status`, `timezone`, `currencyCode`,
`email`, `phone`, `addressLine1` and `postalCode` are available. The frontend
now uses a separate edit payload builder and maps the loaded response fields to
the edit form.

## Other mutation checks

| Area | Result | Evidence needed |
| --- | --- | --- |
| Hospital permanent delete | Request field `organizationName` matches backend DTO | Existing focused test plus 403/409 and persistence proof |
| Hospital registration | Request field names and `Idempotency-Key` match dedicated backend controller | Registration response/reload and duplicate-key proof |
| Branch registration | Dedicated endpoint exists and idempotency header is sent | Branch DTO/action/state transition comparison |
| Standard plan create/update | Frontend fields broadly match `PlanRequest` | Exact null/default behavior and status transition test |
| Add-on create/update | Dedicated endpoint exists and frontend sends full update shape | Required `category`, `entitlement`, `billing` regression test |
| Subscription lifecycle | Endpoint families exist for activate/cancel/plan/add-on actions | State-machine and refresh/persistence proof |
| Notifications | Read/clear endpoints exist | Authoritative unread-count and pagination verification |

## Safety and status

- Application source was modified only for the confirmed SA-001 contract fix.
- No database or Flyway command was executed.
- No test was weakened or skipped.
- Focused payload regression: `2 passed`.
- Related hospital regression: `3 passed`.
- Targeted ESLint: `0 errors, 0 warnings`.
- Status: `FIXED AND FOCUSED-VERIFIED`.

