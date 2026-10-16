# 02 - SUPER_ADMIN API List

**Role code:** `SUPER_ADMIN` — **IMPLEMENTED** (hardcoded literal in code; no DB seed required for the code path).

**How access is evaluated:** `AuthorizationService.requireRole("SUPER_ADMIN")` and `requireAnyRole("SUPER_ADMIN","COMPANY_ADMIN")`. There is **no wildcard** — a `SUPER_ADMIN` still fails `requirePermission("X")` unless permission `X` is present in the token. Therefore SUPER_ADMIN's real reach = (role-guarded endpoints) + (permissions granted to the SUPER_ADMIN role in `role_permissions`).

Legend: **ALLOW** = role check passes for SUPER_ADMIN specifically; **PROPOSED** = requires granting the listed permission (not verified as seeded/granted); **DENY** = blocked by a check SUPER_ADMIN does not satisfy (rare); **UNKNOWN** = owning service not swept.

## A. Endpoints ALLOW by role (verified)

| Method | Path | Mechanism |
|--------|------|-----------|
| POST | /api/v1/diagnosis-masters | requireRole SUPER_ADMIN |
| PUT | /api/v1/diagnosis-masters/{id} | requireRole SUPER_ADMIN |
| POST | /api/v1/gender-masters | requireRole SUPER_ADMIN |
| PUT | /api/v1/gender-masters/{id} | requireRole SUPER_ADMIN |
| POST | /api/v1/blood-group-masters | requireRole SUPER_ADMIN |
| PUT | /api/v1/blood-group-masters/{id} | requireRole SUPER_ADMIN |
| POST/PUT/DELETE | /api/v1/roles... (when target role is system/org-less or scope ≠ ORGANIZATION) | requireRole SUPER_ADMIN (conditional, RoleService) |
| POST | /api/v1/users/{userId}/roles (when target role is SUPER_ADMIN/COMPANY_ADMIN) | requireRole SUPER_ADMIN |
| any | All `Saas*` invoice/payment/receipt/refund/coupon/report endpoints | requireAnyRole SUPER_ADMIN,COMPANY_ADMIN |

## B. Endpoints requiring granted permissions (PROPOSED: grant the full catalog to SUPER_ADMIN)

| Method | Path | Permission needed |
|--------|------|-------------------|
| GET | /api/v1/roles, /roles/{id}, /roles/{id}/permissions | ROLE_VIEW |
| POST | /api/v1/roles | ROLE_CREATE |
| PUT | /api/v1/roles/{id} | ROLE_UPDATE |
| DELETE | /api/v1/roles/{id} | ROLE_REMOVE *(not seeded — see drift)* |
| PUT | /api/v1/roles/{id}/permissions | ROLE_ASSIGN |
| GET | /api/v1/permissions[/{id}] | ROLE_VIEW |
| GET | /api/v1/users... | (UNKNOWN; seed USER_VIEW absent) |
| POST/PUT/PATCH | /api/v1/users... | USER_CREATE / USER_UPDATE / USER_DISABLE / USER_UNLOCK |
| GET | /api/v1/audit-logs | AUDIT_VIEW *(seed has AUDIT_READ — drift)* |
| GET | /api/v1/companies, /organizations, /branches | (UNKNOWN; seed ORGANIZATION_VIEW/BRANCH_VIEW) |
| POST | /api/v1/security/break-glass | BREAK_GLASS_REQUEST *(seed has BREAK_GLASS_GRANT — drift)* |
| GET | /api/v1/reports/** | REPORT_VIEW / REPORT_EXPORT / REPORT_DOWNLOAD *(seed has REPORT_QUERY — drift)* |
| GET | /api/v1/plans, /features, /subscriptions | (UNKNOWN) |
| — | Rest of catalog (all clinical, lab, radiology, IPD, billing permissions) | PROPOSED |

## C. Business role mapping

- **Status:** ALLOW (role) for platform/tenant administration and master data; PROPOSED (all permissions) for universal access.
- **Scope:** system-wide (no `organizationId`/`branchId` required).
- **Confirmed:** Yes for role strings; **the effective permission set is UNKNOWN** because `role_permissions` are not seeded.

## D. Notes / gaps

- SUPER_ADMIN is the only role that can create/modify system roles and org-less roles (`RoleService`).
- SUPER_ADMIN does **not** automatically bypass `requirePermission`. A seed/bootstrap step must grant permissions to make SUPER_ADMIN effective.
- No endpoint denies SUPER_ADMIN explicitly.
