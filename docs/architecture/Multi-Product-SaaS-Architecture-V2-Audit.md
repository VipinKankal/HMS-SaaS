# Multi-Product SaaS Architecture V2 — Read-Only Audit

**Audit date:** 2026-11-14  
**Scope:** `D:\HMS-SaaS` backend, frontend, security boundaries and migration inventory  
**Mode:** Read-only  
**Conclusion:** The repository has a strong HMS modular-monolith foundation, but the V2 multi-product boundary is not yet implemented. The largest approval blocker is role-catalog drift from the six-role HMS decision.

## Executive summary

| Area | Finding | Status |
| --- | --- | --- |
| Runtime shape | Spring Boot backend and React/Vite frontend already operate as a modular monolith | Aligned |
| Super Admin portal | Separate role area, layout, navigation and login route exist | Mostly aligned |
| HMS portal | Separate role layouts and tenant routes exist | Mostly aligned |
| Tenant routing | Hostname-based platform/tenant resolution exists on frontend and backend | Aligned |
| Tenant context | Backend validates platform identity versus tenant host and clears context per request | Aligned; needs continued regression coverage |
| HMS roles | Six approved roles are not yet the only roles accepted by backend code | Blocking gap |
| Product registry | No complete active multi-product registry boundary was found in the inspected structure | Not implemented |
| Future products | No active SCHOOL/POS/CRM/ERP workflows were found in the inspected paths | Aligned |
| Database safety | Flyway migrations and `ddl-auto: none` foundation exist | Aligned |
| Working tree | Repository contains extensive pre-existing staged/unstaged changes | Change-control risk |

## 1. Current structure observed

### Backend

The backend currently uses these top-level packages below `com.hms`:

- `modules/` for business capabilities such as patient, appointment, laboratory,
  radiology, branch, organization, billing, staff and subscription.
- `roles/` for role-specific areas, including `superadmin`, `hospitalowner`,
  `hospitaladmin` and `receptionist`.
- `security/` for JWT, RBAC and tenant context.
- `common/`, `config/` and `jobs/` for shared and infrastructure concerns.

This is a valid modular-monolith shape. It does not yet match the proposed
`platform/` and `products/hms/` package names, but package renaming is not required
to accept the logical architecture and should not happen without an approved move map.

### Frontend

The frontend has separate role areas under `frontend/src/roles`, including
`super-admin`, `hospital-owner`, `hospital-admin`, `receptionist`, `laboratory` and
`radiology`. `SuperAdminLayout` checks for `SUPER_ADMIN` and uses its own navigation;
Hospital Owner uses a separate layout and navigation. `HostnameAwareApp` restricts
platform and tenant routes by host type.

## 2. Security and tenancy findings

### Aligned foundations

- `TenantContextFilter` distinguishes a platform identity from a tenant identity.
- Platform identities require a `SUPER_ADMIN` role and no organization scope.
- Tenant requests must match the authenticated user's organization.
- Tenant context is cleared in a `finally` block, protecting pooled request threads.
- Frontend resolves the platform host separately from `{slug}.<tenant-base-domain>`.
- Tenant hosts call `/api/v1/auth/tenant-context` before rendering tenant routes.

### Remaining verification work

- Product context is not yet a first-class runtime context; current host resolution
  distinguishes platform versus hospital tenant, not HMS versus another product.
- The target JWT contract calls for product, organization and branch validation.
  Current evidence confirms identity/tenant checks, but a complete product-context
  claim and validation contract was not found in this audit.
- Route isolation is frontend-visible; every sensitive backend endpoint still needs
  endpoint-by-endpoint product, organization and branch test coverage.

## 3. Role-catalog drift — blocking finding

The target decision allows exactly these HMS roles:

`HOSPITAL_OWNER`, `HOSPITAL_ADMIN`, `RECEPTIONIST`, `DOCTOR`,
`LABORATORY_STAFF`, `RADIOLOGY_STAFF`.

The current `TenantRoleProvisioner` instead declares these assignable staff roles:

`DOCTOR`, `NURSE`, `RECEPTIONIST`, `LAB_TECHNICIAN`, `RADIOLOGIST`, `ACCOUNTANT`.

The same class also contains catalog definitions for `NURSE`, `LAB_TECHNICIAN`,
`RADIOLOGIST` and `ACCOUNTANT`. Separate services still reference legacy codes
including `LAB_STAFF` and `RADIOLOGY_TECHNICIAN`.

This means the current backend does not satisfy the “exactly six approved HMS roles”
rule. It also creates a naming mismatch between `LABORATORY_STAFF`/
`RADIOLOGY_STAFF` in the target architecture and legacy clinical role codes in code.

### Safe remediation required after approval

1. Produce a role-code compatibility and data inventory from the actual database.
2. Decide whether legacy role records are migrated, disabled, or mapped to the two
   approved staff roles.
3. Update provisioning, invitation validation, endpoint checks and tests together.
4. Add a regression test that rejects every role outside the six HMS roles for HMS
   assignment, while preserving platform-only `SUPER_ADMIN`.
5. Only then create a forward Flyway migration if existing persisted data requires it.

No role or database changes were made during this audit.

## 4. Portal and product boundary findings

The Super Admin and HMS experiences are separated at the frontend layout/navigation
level. The backend also has role-specific Super Admin controllers and hospital
workflow modules. However, the platform/product split remains a logical target rather
than a package-level boundary:

- platform capabilities are distributed across `roles/superadmin`, `security` and
  several `modules` packages;
- HMS capabilities are distributed across `modules` and role aggregators;
- a complete product registry and product-aware authorization boundary was not
  identified in the inspected structure.

This is acceptable for the current HMS-only phase. It becomes a required design task
before activating another product, not a reason to create empty future-product code
now.

## 5. Database and migration findings

- Flyway migrations are present under `backend/src/main/resources/db/migration`.
- The existing architecture documentation states that JPA schema generation is
  disabled and schema changes belong in new migrations.
- Migration history includes a prior removal of the company layer, consistent with
  the approved Organization → Branch hierarchy.
- Existing migrations include role/permission and Super Admin security history.

The audit did not connect to PostgreSQL, inspect applied migration metadata, or modify
any migration. A database-backed role inventory is still required before role
normalization.

## 6. Change-control risk

The working tree contains extensive pre-existing staged and unstaged changes across
backend, frontend and local verification artifacts. Those changes were not created or
modified by this audit. Any restructuring should use a separately identified branch or
commit boundary after the current work is reviewed.

## 7. Audit decision and next gate

**Architecture status:** Target blueprint accepted as documentation baseline.  
**Implementation status:** Not ready for broad restructuring.  
**Blocking item:** Resolve the HMS role catalog drift and approve the compatibility plan.

Recommended next step after this audit is a focused, read-only role/database contract
audit. It should map every persisted role code, provisioning path, invitation path,
controller guard and frontend route to the six-role decision. No migration should be
written until that map is approved.

