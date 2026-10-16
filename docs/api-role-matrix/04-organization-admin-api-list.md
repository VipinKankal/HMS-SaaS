# 04 - ORGANIZATION_ADMIN API List

**Role code:** `ORGANIZATION_ADMIN` — **NOT IMPLEMENTED** (no literal in code; no DB seed found). Status: **PROPOSED**.

**Evaluation model if implemented:** by granting permissions (and, if desired, a dedicated role literal) scoped to one `organizationId`. `AuthorizationService.requireOrganizationMatch(organizationId)` exists to enforce this but has **no call sites** in the current code — so organization scoping must be added/enforced by services.

## Proposed permission grant

| Area | Endpoints | Proposed permission |
|------|-----------|---------------------|
| Organization (own) | GET /api/v1/organizations/{id} | ORGANIZATION_VIEW |
| Branches | GET/POST/PUT/PATCH /api/v1/branches** | BRANCH_VIEW / BRANCH_CREATE / BRANCH_UPDATE |
| Users (org-scoped) | GET/POST/PUT/PATCH /api/v1/users** | USER_CREATE / USER_UPDATE / USER_DISABLE / USER_UNLOCK |
| Roles (org-scoped) | GET/POST/PUT /api/v1/roles** | ROLE_VIEW / ROLE_CREATE / ROLE_UPDATE / ROLE_ASSIGN |
| Holidays / Settings | /api/v1/holidays**, /organizations/{id}/settings, /branches/{id}/settings | ORGANIZATION_VIEW / ORGANIZATION_UPDATE |
| Patients | /api/v1/patients** | (no permission code defined — gap) |
| Appointments | /api/v1/appointments**, /appointment-types** | APPOINTMENT_VIEW / APPOINTMENT_CREATE / APPOINTMENT_UPDATE / APPOINTMENT_CANCEL |
| OPD | /api/v1/opd-visits**, /visit-types** | OPD_VIEW / OPD_CREATE / OPD_UPDATE / VISIT_TYPE_MANAGE |
| Doctors | /api/v1/doctors** | DOCTOR_VIEW / DOCTOR_SCHEDULE_* (seeded) |
| IPD | /api/v1/admissions**, wards/rooms/beds | IPD_ADMISSION_* / IPD_BED_* |
| Reports | /api/v1/reports/** | REPORT_VIEW / REPORT_EXPORT |

## Status per endpoint

- **ALLOW:** none (role not implemented).
- **PROPOSED:** all of the above, conditional on granting permissions and adding organization-scope enforcement.
- **DENY:** platform endpoints requiring `requireRole("SUPER_ADMIN")` (gender/blood-group/diagnosis-master) and all `Saas*` billing endpoints (role literally `SUPER_ADMIN`/`COMPANY_ADMIN`).
- **UNKNOWN:** services without any check (see inventory) — currently every authenticated user can call them regardless of organization.

## Gaps

1. Role does not exist as a code → any `requireRole("ORGANIZATION_ADMIN")` would not exist; access can currently only be expressed via permissions.
2. `requireOrganizationMatch` unused → organization isolation is not enforced generically.
3. Most patient/OPD/IPD services do not call `requirePermission` → must be hardened before this role can be safely scoped.
