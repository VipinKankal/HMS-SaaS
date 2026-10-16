# 05 - BRANCH_ADMIN API List

**Role code:** `BRANCH_ADMIN` — **NOT IMPLEMENTED** (no literal; no seed). Status: **PROPOSED**.

**Evaluation model if implemented:** permissions scoped to one `branchId`. `AuthorizationService.requireBranchId()` exists but is unused; branch scoping must be enforced in services.

## Proposed permission grant

| Area | Endpoints | Proposed permission |
|------|-----------|---------------------|
| Branch settings | GET/PUT /api/v1/branches/{branchId}/settings | BRANCH_VIEW / BRANCH_UPDATE |
| Branch (own) | GET /api/v1/branches/{id} | BRANCH_VIEW |
| Users (branch-scoped) | /api/v1/users/{userId}/branches/{branchId} (add/remove), GET /users | USER_UPDATE |
| Appointments | /api/v1/appointments** | APPOINTMENT_VIEW / CREATE / UPDATE / CANCEL |
| OPD | /api/v1/opd-visits**, /opd/queue**, /visit-types** | OPD_VIEW / OPD_CREATE / OPD_UPDATE / VISIT_TYPE_MANAGE |
| Patients | /api/v1/patients** | (no code — gap) |
| Doctors | /api/v1/doctors**, schedules, blocked-slots, leaves | DOCTOR_VIEW / DOCTOR_SCHEDULE_* |
| IPD | /api/v1/admissions**, beds/rooms/wards | IPD_ADMISSION_* / IPD_BED_* |
| Billing | /api/v1/patient-bills**, /patient-payments**, /patient-receipts** | PATIENT_BILL_VIEW / PATIENT_PAYMENT_VIEW / PATIENT_REFUND_REQUEST |
| Reports | /api/v1/reports/** | REPORT_VIEW |

## Status per endpoint

- **ALLOW:** none (not implemented).
- **PROPOSED:** above, contingent on permissions + branch-scope enforcement.
- **DENY:** platform (SUPER_ADMIN) master data, Saas* billing, company/organization administration.
- **UNKNOWN:** all services lacking checks.

## Gaps

1. No role literal; branch scoping not enforced (requireBranchId unused).
2. Branch-scoped user management endpoints (`/users/{userId}/branches/{branchId}`) have no permission check — any authenticated user can add/remove branch assignments today.
