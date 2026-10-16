# 03 - COMPANY_ADMIN API List

**Role code:** `COMPANY_ADMIN` — **IMPLEMENTED** (hardcoded literal; appears in `requireAnyRole`).

**Evaluation:** `requireAnyRole("SUPER_ADMIN","COMPANY_ADMIN")` (Saas* services, `PlatformAccessService.requireAdministrator`, `UserRoleService`). COMPANY_ADMIN does **not** satisfy `requireRole("SUPER_ADMIN")` and does not bypass `requirePermission`.

Legend: **ALLOW** = role check passes; **PROPOSED** = needs granted permission; **UNKNOWN** = service not swept.

## A. Endpoints ALLOW by role (verified)

| Method | Path | Mechanism |
|--------|------|-----------|
| GET/POST/PUT/PATCH | /api/v1/saas-invoices**, /api/v1/saas/invoices** | requireAnyRole SUPER_ADMIN,COMPANY_ADMIN |
| GET/POST | /api/v1/saas-payments**, /api/v1/saas/payments** | requireAnyRole |
| GET | /api/v1/saas-receipts**, /api/v1/saas-invoices/{invoiceId}/receipts | requireAnyRole |
| GET/POST | /api/v1/saas/refunds**, approve, process | requireAnyRole |
| GET/POST/PUT/PATCH | /api/v1/saas-coupons**, /api/v1/saas/coupons** | requireAnyRole |
| GET | /api/v1/saas/reports/* | requireAnyRole |
| POST | /api/v1/users/{userId}/roles (assigning a non-super role) | allowed subject to ROLE_ASSIGN permission and role-scope rules |

## B. Endpoints requiring granted permissions (PROPOSED)

Typical tenant-administration grant set for COMPANY_ADMIN:

| Area | Endpoints | Permission(s) needed |
|------|-----------|----------------------|
| Organization | GET/POST/PUT/PATCH /api/v1/organizations** | ORGANIZATION_VIEW / ORGANIZATION_CREATE / ORGANIZATION_UPDATE |
| Branches | GET/POST/PUT/PATCH /api/v1/branches** | BRANCH_VIEW / BRANCH_CREATE / BRANCH_UPDATE |
| Users | /api/v1/users** | USER_CREATE / USER_UPDATE / USER_DISABLE / USER_UNLOCK |
| Roles | /api/v1/roles** | ROLE_VIEW / ROLE_CREATE / ROLE_UPDATE / ROLE_ASSIGN |
| Permissions | /api/v1/permissions** | ROLE_VIEW |
| Holidays / Settings | /api/v1/holidays**, /organizations/{id}/settings, /branches/{id}/settings | ORGANIZATION_VIEW / ORGANIZATION_UPDATE |
| Subscriptions/Plans/Features | /api/v1/subscriptions**, /plans**, /features** | (UNKNOWN; seed SUBSCRIPTION_VIEW/CANCEL/RENEW, SAAS_INVOICE_*) |
| Audit | /api/v1/audit-logs | AUDIT_VIEW (seed AUDIT_READ — drift) |

## C. Business role mapping

- **Scope:** company-wide. Expected to administer organizations/branches/users within own company (enforced by service-layer tenant scoping — not verified).
- **Confirmed:** role string YES; permission grant set UNKNOWN.

## D. Notes / gaps

- COMPANY_ADMIN **cannot** satisfy `requireRole("SUPER_ADMIN")` → cannot create/modify system roles or org-less roles.
- COMPANY_ADMIN **cannot** manage platform master data (gender/blood-group/diagnosis-master) because those require `requireRole("SUPER_ADMIN")`.
- COMPANY_ADMIN access to clinical/financial data depends entirely on granted permissions.
