# Hospital Delete 409 Root-Cause Fix

## Root cause

The prior delete path called `OrganizationRepository.delete()` while `branches` still referenced the organization. PostgreSQL correctly rejected it with `fk_branches_organization` / SQLState `23001`.

## Fix

Added `HospitalPermanentDeletionService` and routed `DELETE /api/v1/organizations/{id}` through it. The service:

- requires SUPER_ADMIN and `ORGANIZATION_DELETE`;
- validates the selected UUID and server-side typed hospital-name confirmation;
- checks retained tenant categories before any mutation;
- returns `409 HOSPITAL_DELETION_RETENTION_BLOCKED` with a safe actionable category list when audit logs, notifications, invitations, subscriptions, documents, or patients exist;
- deletes eligible branches before deleting the organization only when no blockers exist;
- runs transactionally, so any failure rolls back.

The affected organization has dependency-sensitive records, so it will now receive a structured retention blocker rather than a raw branch foreign-key failure. No parent delete is attempted while blocked.

## Changed files

- `backend/src/main/java/com/hms/organization/service/HospitalPermanentDeletionService.java`
- `backend/src/main/java/com/hms/organization/controller/OrganizationController.java`

## Verification

`mvn -q -DskipTests compile` passed. No live organization was deleted. Restart the running backend to load the compiled endpoint before retesting from the UI.

## Retention restriction

Audit logs, notification history, invitations, subscriptions, documents/external references, and patient data remain review-required. They are intentionally not deleted automatically.
