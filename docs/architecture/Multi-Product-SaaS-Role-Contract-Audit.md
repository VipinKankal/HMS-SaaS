# Multi-Product SaaS V2 — HMS Role Contract Audit

**Date:** 2026-11-14  
**Mode:** Read-only  
**Decision under review:** `SUPER_ADMIN` is platform-only; HMS has exactly six approved roles.

## Result

The current role contract is **not yet compatible** with the V2 decision. The
repository has the correct platform/HMS role concepts in many places, but the backend
still provisions and authorizes additional legacy roles. A direct rename would be
unsafe because invitations, staff onboarding, clinical guards, tests and persisted
role rows all depend on these codes.

## Approved role contract

| Scope | Approved codes |
| --- | --- |
| Platform | `SUPER_ADMIN` |
| HMS | `HOSPITAL_OWNER`, `HOSPITAL_ADMIN`, `RECEPTIONIST`, `DOCTOR`, `LABORATORY_STAFF`, `RADIOLOGY_STAFF` |

The following must not be newly assigned to HMS users:

`NURSE`, `LAB_TECHNICIAN`, `RADIOLOGIST`, `ACCOUNTANT`, `LAB_STAFF`,
`RADIOLOGY_TECHNICIAN`, `COMPANY_ADMIN`.

## Evidence map

### Backend role provisioning

`backend/src/main/java/com/hms/security/rbac/service/TenantRoleProvisioner.java`

- `STAFF_ROLE_CODES` currently allows `NURSE`, `LAB_TECHNICIAN`, `RADIOLOGIST`
  and `ACCOUNTANT`.
- The catalog defines those roles and creates organization-scoped role rows on
  demand through `ensureRole`.
- `SUPER_ADMIN`, `HOSPITAL_OWNER` and `HOSPITAL_ADMIN` are treated as privileged,
  which is consistent with the platform/product separation.

### Staff onboarding and role change

The following services delegate role acceptance to `TenantRoleProvisioner` and will
inherit its current legacy-role behavior:

- `modules/staff/service/StaffOnboardingService.java`
- `modules/staff/service/StaffRoleChangeService.java`
- `modules/user/service/UserAdminService.java`
- `modules/staff/service/StaffInvitationService.java`

This is the primary enforcement point for the six-role decision.

### Legacy authorization references

The read-only search found references to:

- `LAB_STAFF` in laboratory, pricing and IPD authorization paths.
- `LAB_TECHNICIAN` in laboratory and IPD authorization paths.
- `RADIOLOGIST` in radiology, pricing and staff professional-details paths.
- `RADIOLOGY_TECHNICIAN` in IPD package coverage.
- `ACCOUNTANT` in the role catalog and staff integration tests.

These references must be mapped deliberately to `LABORATORY_STAFF` or
`RADIOLOGY_STAFF`; they cannot be replaced mechanically without checking the
permission semantics of each endpoint.

### Frontend role surfaces

Frontend route and session support exists for the approved clinical surfaces:

- Super Admin: `/super-admin`
- Hospital Owner: `/hospital-owner`
- Hospital Admin: `/hospital-admin`
- Doctor: `/doctor`
- Receptionist: `/receptionist`
- Laboratory: `/laboratory`
- Radiology: `/radiology`

`HostnameAwareApp` correctly keeps platform routes on the platform host and hospital
routes on tenant hosts. The frontend therefore has the expected portal separation,
but route presence alone does not prevent a legacy backend role from receiving a JWT.

## Database contract

The role schema is generic rather than restricted by a database check constraint:

- `roles` contains `organization_id`, `code`, `scope_type`, `system_role` and status.
- `user_roles` links users to roles and can carry branch assignment.
- Role uniqueness is enforced for organization-scoped roles by the V33 unique index.
- Invitation and staff tables persist a free-form `role_code` (`VARCHAR(100)`).

This flexible schema supports the current system, but it means the six-role rule is
currently an application contract, not a database-enforced invariant. A read-only
inventory was subsequently run against the available `hms_fresh` PostgreSQL container
on 2026-11-14.

### Verified isolated database inventory

The inventory returned:

- one active platform `SUPER_ADMIN` role and one active platform assignment;
- one active organization-scoped `HOSPITAL_OWNER` role and one active assignment;
- no persisted laboratory, radiology, receptionist, doctor or hospital-admin role
  rows in this database yet;
- no legacy role rows or legacy role assignments;
- no staff professional-detail rows;
- only `HOSPITAL_OWNER` invitation rows, with accepted, pending and revoked states;
- no `SUPER_ADMIN` assignment carrying organization or branch scope.

This confirms that the isolated database is clean enough for a future role-contract
implementation, but it does not prove that another environment or historical tenant
database has the same data. The inventory output contains organization identifiers
only; no patient or clinical records were queried.

## Compatibility inventory required before implementation

Before changing code or migrations, collect from the isolated target database:

1. Every distinct `roles.code`, scope, organization and status.
2. Every active `user_roles` assignment grouped by role and branch.
3. Pending invitation role codes.
4. Staff professional-detail role codes.
5. Any audit or notification records whose behavior depends on a legacy code.
6. Existing global `SUPER_ADMIN` rows and organization ownership rows.

The inventory must be exported as a review artifact; do not mutate or deduplicate rows
as part of the inventory.

## Recommended migration strategy after approval

1. Define an explicit compatibility map, for example:
   - `LAB_TECHNICIAN` and `LAB_STAFF` → `LABORATORY_STAFF`
   - `RADIOLOGIST` and `RADIOLOGY_TECHNICIAN` → `RADIOLOGY_STAFF`
   - `NURSE` and `ACCOUNTANT` → decision required; no automatic mapping is assumed
2. Update backend authorization checks and provisioning to use only the approved
   contract.
3. Decide whether legacy role rows are disabled, mapped, or retained as historical
   records; preserve audit history.
4. Add a forward Flyway migration only after the data inventory and mapping are
   approved.
5. Add backend regression tests for role assignment, invitation acceptance, branch
   scope and platform-role isolation.
6. Add frontend route/session tests proving legacy roles cannot enter an approved HMS
   portal unless an explicit compatibility policy says so.

## Gate decision

**Architecture:** accepted as target documentation.  
**Role contract:** not ready for implementation.  
**Database migration:** blocked pending isolated role inventory and mapping approval.  
**Safe next action:** produce the role inventory query/report only; do not update
`TenantRoleProvisioner`, authorization guards or Flyway yet.

