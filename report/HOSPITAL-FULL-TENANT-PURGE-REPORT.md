# Full Tenant Purge Assessment

## Status: BLOCKED SAFELY — no live tenant data deleted

## Dependency findings

The database has direct `organizations` foreign keys from branches, subscriptions, hospital-owner invitations, staff invitations, usage records, shifts, admissions, tasks, and alerts. The selected directory inventory also contains tenant audit logs and notifications. Indirect branch/user/patient/document dependencies must be treated as retention-sensitive because their relationships are not all direct `organization_id` foreign keys.

Current populated direct tenant data across the selected directory: 7 branches, 6 subscriptions, 17 hospital-owner invitations, 16 notifications, and 33 audit logs. Patient, appointment, clinical, billing, laboratory, radiology, document, and tenant user tables were zero in the direct inventory.

## Why complete purge is blocked

There is no reviewed retention policy permitting audit-log and notification-history destruction, and no durable cleanup workflow for external document/blob/PACS resources. A database transaction cannot guarantee rollback of external deletion. Therefore a complete tenant purge cannot be safely implemented as an automatic cascade.

## Implemented safeguards

- `DELETE /api/v1/organizations/{id}` is SUPER_ADMIN-only and requires `ORGANIZATION_DELETE`.
- The DELETE body must contain the exact selected organization name; the service validates it server-side.
- PostgreSQL foreign keys remain active. Retained/dependent records cause a conflict and transaction rollback.
- No `TRUNCATE CASCADE`, disabled constraints, or cross-tenant user deletion is used.
- The UI requires typed-name confirmation, prevents repeat submissions, and refreshes only after backend success.
- Unsupported methods are returned as HTTP 405.

## Backup

Verified restorable backup: `D:\HMS-SaaS\backups\hms_saas_pre_hospital_deletion_20261019_112816.dump` (274,584 bytes; 568 archive entries).

## Changed files

- `OrganizationPermanentDeleteRequest.java`
- `OrganizationController.java`
- `OrganizationService.java`
- `TenantAdministrationAccessService.java`
- `GlobalExceptionHandler.java`
- `frontend/src/services/organization.js`
- `frontend/.super-admin-source/frontend/src/pages/super-admin/Hospitals.jsx`

## Verification

Backend compilation passed. No live deletion test was performed, by design. The Super Admin UI must be rebuilt/restarted from its own frontend directory before its current browser instance loads the changed confirmation request.

## Required next step

Before a true full purge can proceed, obtain a signed retention decision covering audit logs, notifications, invitations, and external document/PACS resources; then implement and test a dedicated durable external-cleanup workflow with disposable tenant fixtures.
