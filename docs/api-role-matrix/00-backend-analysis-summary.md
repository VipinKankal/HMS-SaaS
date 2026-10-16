# Backend Analysis Summary - HMS-SaaS

**Project:** HMS-SaaS (Hospital Management System, multi-tenant SaaS)
**Backend:** Spring Boot 3.x (Java 17+), Spring Data JPA, PostgreSQL, Flyway
**Analysis date:** 2026-10-16
**Source of truth:** Source code under `backend/src/main/java/com/hms` and migrations under `backend/src/main/resources/db/migration`

---

## 1. Backend Architecture

- **Framework:** Spring Boot 3.x, Spring Security, springdoc-openapi.
- **API style:** REST/JSON. Staff APIs return `ApiResponse<T>`; paged lists return `PageResponse<T>`.
- **Module layout:** Package-per-domain under `com.hms.*` (auth, company, rbac, user, organization, branch, patient, appointment, opd, clinical, laboratory, radiology, ipd, patientbilling, saasbilling, subscription, doctor, master, document, report, notification, patientportal, breakglass, audit, dicom, jobs, common).
- **Multi-tenancy:** Tenant context carries `companyId`, `organizationId`, `branchId` (see `AuthenticatedUser`).
- **OpenAPI docs:** `/v3/api-docs`, Swagger UI at `/api-docs`.
- **Idempotency:** `IdempotencyService` on selected mutation endpoints.
- **Scheduled jobs:** `com.hms.jobs.task` (token cleanup, subscription expiry, report export dispatch).

## 2. API Base Path

**`/api/v1`**

Evidence:
- `application.yml` → `springdoc.paths-to-match: /api/v1/**`
- `SecurityFoundationConfig` permitAll patterns: `/api/v1/auth/login`, `/api/v1/portal/**`, `/api/v1/webhooks/**`
- All controller `@RequestMapping` values begin with `/api/v1`.

## 3. Controller and Endpoint Counts (verified from code)

| Metric | Count |
|--------|-------|
| REST controllers | 81 |
| Unique endpoint mappings (verb + path, incl. dual-mapped aliases) | 454 |
| Controllers with dual base paths (alias mappings) | 7 (Lab*, Saas*, Pacs, etc.) |
| Endpoints with a permission/role enforced in the **service** layer | ~120 call sites |
| Endpoints covered only by authentication (no permission check found) | large remainder (see §7) |
| Controllers using wrappers (`ClinicalAccessService`, `DoctorAccessService`, `TenantAdministrationAccessService`, `PlatformAccessService`) | several |

> Note: 454 counts each verb+path mapping, including controllers that expose the same operation under two paths (e.g. `/api/v1/lab-orders` and `/api/v1/lab/orders`, `/api/v1/opd-visits` and `/api/v1/opd/visits`). The number of unique logical operations is lower.

## 4. Authentication Mechanism

| Aspect | Detail |
|--------|--------|
| Staff APIs | Stateless **JWT Bearer** access token (`JwtAccessTokenService`, `JwtIdentityService`, `HmsJwtAuthenticationConverter`) |
| Patient portal | **Opaque session token** for `/api/v1/portal/**` (bearer resolver returns null for portal paths; `PatientPortalAuthService` validates session) |
| Refresh | `RefreshTokenService` / `RefreshToken` entity |
| MFA | TOTP (`MfaService`, `TotpService`), configurable per-role |
| Password reset | Token-based (`PasswordResetService`, `PasswordResetToken`) |
| Webhooks | HMAC signature verification (`PaymentWebhookSignatureVerifier`) |
| Session policy | `STATELESS`; CSRF disabled; CORS via `CorsConfigurationSource` |
| Context | `RequestIdFilter`, `TenantContextFilter` (runs after bearer filter) |

### permitAll endpoints (unauthenticated at filter chain level)

`/actuator/health`, `/v3/api-docs*`, `/swagger-ui*`, `/api-docs`, `/api/v1/auth/login`, `/api/v1/auth/refresh`, `/api/v1/auth/forgot-password`, `/api/v1/auth/reset-password`, `/api/v1/portal/auth/login`, `/api/v1/portal/auth/refresh`, `/api/v1/portal/**`, `/api/v1/webhooks/**`.

All other `/api/v1/**` endpoints require a valid access token.

## 5. Role Implementation Status — VERIFIED

Roles are **data-driven** (`roles` table via `Role` entity), not Java enums. The Role entity fields: `code`, `name`, `description`, `scopeType` (e.g. `ORGANIZATION`), `systemRole`, `status`, `companyId`, `organizationId`.

**No `INSERT INTO roles` statements exist in any Flyway migration** (searched all `V*.sql`). Only V26 seeds permissions. Therefore role codes are created at runtime (bootstrap/seed scripts outside the migration set, or manually).

### Role codes actually referenced in Java code

The only role string literals used in authorization checks are:

- `SUPER_ADMIN` — `requireRole` / `requireAnyRole` in `DiagnosisMasterService`, `GenderMasterService`, `BloodGroupMasterService`, `RoleService`, `UserRoleService`, `PlatformAccessService`
- `COMPANY_ADMIN` — `requireAnyRole("SUPER_ADMIN","COMPANY_ADMIN")` in all `Saas*Service` classes, `PlatformAccessService`, `UserRoleService`

`application.yml` additionally lists MFA-required roles: `SUPER_ADMIN,COMPANY_ADMIN,HOSPITAL_OWNER,HOSPITAL_ADMIN` (the latter two are not used anywhere in code).

### Verification against the 10 proposed roles

| Proposed role | Role code in backend? | Evidence |
|---------------|----------------------|----------|
| SUPER_ADMIN | YES (hardcoded literal) | `requireRole("SUPER_ADMIN")` etc. |
| COMPANY_ADMIN | YES (hardcoded literal) | `requireAnyRole("SUPER_ADMIN","COMPANY_ADMIN")` |
| ORGANIZATION_ADMIN | NOT FOUND | No literal; role is data-driven only |
| BRANCH_ADMIN | NOT FOUND | No literal; role is data-driven only |
| DOCTOR | Partial | Only as permission prefix `DOCTOR_*`; no `requireRole("DOCTOR")` |
| RECEPTIONIST | NOT FOUND | No literal |
| LAB_TECHNICIAN | NOT FOUND | Only `LAB_*` permissions |
| RADIOLOGIST | NOT FOUND | Only `RADIOLOGY_*` permissions |
| ACCOUNTANT | NOT FOUND | Only billing permissions |
| PATIENT | Separate portal auth | No staff role; patient identity via portal session |

> **Conclusion:** Only `SUPER_ADMIN` and `COMPANY_ADMIN` are confirmed role codes. All other proposed roles would have to be created as `roles` rows and granted permissions; they are **PROPOSED/UNKNOWN** rather than implemented.

## 6. Permission Catalog — VERIFIED

Two sources:

**(A) Seeded catalog — `V26__seed_permission_catalog.sql`** (77 rows, idempotent `ON CONFLICT (code) DO NOTHING`):

`OPD_VIEW`, `PATIENT_CHARGE_CREATE`, `PATIENT_CHARGE_UPDATE`, `PATIENT_CHARGE_DELETE`, `PATIENT_IDENTIFIER_VIEW/CREATE/UPDATE`, `PATIENT_CONSENT_VIEW/CREATE/UPDATE`, `PATIENT_VITAL_VIEW/CREATE/UPDATE`, `APPOINTMENT_VIEW/CREATE/UPDATE/CANCEL/CHECK_IN/COMPLETE`, `DOCTOR_VIEW`, `DOCTOR_PROFILE_VIEW`, `DOCTOR_SCHEDULE_VIEW/CREATE/UPDATE`, `CLINICAL_CONSULTATION_VIEW`, `CLINICAL_DIAGNOSIS_VIEW`, `CLINICAL_PRESCRIPTION_VIEW`, `CLINICAL_NOTE_VIEW`, `IPD_ADMISSION_VIEW/CREATE/UPDATE`, `IPD_BED_ALLOCATE`, `IPD_BED_TRANSFER`, `IPD_BED_RELEASE`, `IPD_DISCHARGE`, `LAB_ORDER_VIEW/CREATE`, `LAB_RESULT_VIEW`, `RADIOLOGY_ORDER_VIEW/CREATE`, `RADIOLOGY_REPORT_VIEW`, `PACS_STUDY_CREATE`, `PACS_STUDY_SYNC`, `PACS_VIEW`, `PACS_HEALTH_VIEW`, `DOCUMENT_UPLOAD`, `DOCUMENT_DOWNLOAD`, `USER_CREATE/UPDATE/DISABLE/UNLOCK`, `ROLE_VIEW/CREATE/UPDATE/DELETE`, `PERMISSION_VIEW/ASSIGN`, `ORGANIZATION_VIEW/CREATE/UPDATE`, `BRANCH_VIEW/CREATE/UPDATE`, `SAAS_INVOICE_CREATE/UPDATE/CANCEL`, `SUBSCRIPTION_VIEW/CANCEL/RENEW`, `NOTIFICATION_VIEW/SEND`, `REPORT_QUERY`, `REPORT_EXPORT`, `BREAK_GLASS_GRANT`, `AUDIT_READ`.

**(B) Permission codes actually demanded by `requirePermission()` in code** (string literals + constants):

`OPD_VIEW`, `OPD_CREATE`, `OPD_UPDATE`, `VISIT_TYPE_MANAGE`, `APPOINTMENT_VIEW`, `APPOINTMENT_CREATE`, `APPOINTMENT_UPDATE`, `APPOINTMENT_CANCEL`, `APPOINTMENT_TYPE_MANAGE`, `CONSULTATION_CREATE`, `CONSULTATION_COMPLETE`, `CONSULTATION_AMEND`, `IPD_ADMISSION_CREATE`, `IPD_ADMISSION_UPDATE`, `IPD_BED_ASSIGN`, `IPD_BED_TRANSFER`, `IPD_BED_RELEASE`, `LAB_RESULT_VIEW`, `LAB_RESULT_ENTER`, `LAB_RESULT_VERIFY`, `LAB_RESULT_FINALIZE`, `LAB_RESULT_AMEND`, `RADIOLOGY_ORDER_CREATE`, `RADIOLOGY_REPORT_FINALIZE`, `RADIOLOGY_REPORT_AMEND`, `PACS_STUDY_CREATE`, `PACS_STUDY_SYNC`, `PACS_VIEW`, `PACS_HEALTH_VIEW`, `PATIENT_BILL_VIEW`, `PATIENT_BILL_CREATE`, `PATIENT_CHARGE_CREATE`, `PATIENT_PAYMENT_VIEW`, `PATIENT_PAYMENT_CREATE`, `PATIENT_REFUND_VIEW`, `PATIENT_REFUND_REQUEST`, `PATIENT_REFUND_APPROVE`, `PATIENT_REFUND_PROCESS`, `DOCUMENT_VIEW`, `DOCUMENT_UPLOAD`, `DOCUMENT_DELETE`, `DOCUMENT_DOWNLOAD`, `ROLE_VIEW`, `ROLE_CREATE`, `ROLE_UPDATE`, `ROLE_REMOVE`, `ROLE_ASSIGN`, `ORGANIZATION_VIEW`, `ORGANIZATION_UPDATE`, `AUDIT_VIEW`, `BREAK_GLASS_REQUEST`, `REPORT_VIEW`, `REPORT_EXPORT`, `REPORT_DOWNLOAD`.

### ⚠️ Seed-vs-code drift (critical)

These permission codes are **required by code but NOT seeded** by V26 (so `requirePermission` always throws 403 unless inserted manually):

`OPD_CREATE`, `OPD_UPDATE`, `VISIT_TYPE_MANAGE`, `APPOINTMENT_TYPE_MANAGE`, `CONSULTATION_CREATE`, `CONSULTATION_COMPLETE`, `CONSULTATION_AMEND`, `IPD_BED_ASSIGN` (seed has `IPD_BED_ALLOCATE`), `AUDIT_VIEW` (seed has `AUDIT_READ`), `ROLE_REMOVE` (seed has `ROLE_DELETE`), `PATIENT_BILL_VIEW`, `PATIENT_BILL_CREATE`, `PATIENT_PAYMENT_VIEW`, `PATIENT_PAYMENT_CREATE`, `PATIENT_REFUND_VIEW`, `PATIENT_REFUND_REQUEST`, `PATIENT_REFUND_APPROVE`, `PATIENT_REFUND_PROCESS`, `DOCUMENT_VIEW`, `DOCUMENT_DELETE`, `LAB_RESULT_ENTER`, `LAB_RESULT_VERIFY`, `LAB_RESULT_FINALIZE`, `LAB_RESULT_AMEND`, `RADIOLOGY_REPORT_FINALIZE`, `RADIOLOGY_REPORT_AMEND`, `BREAK_GLASS_REQUEST` (seed has `BREAK_GLASS_GRANT`), `REPORT_VIEW` (seed has `REPORT_QUERY`), `REPORT_DOWNLOAD` (seed lacks it).

Conversely, seeded-but-unused codes: `PATIENT_CHARGE_UPDATE/DELETE`, `PATIENT_IDENTIFIER_*`, `PATIENT_CONSENT_*`, `PATIENT_VITAL_*`, `DOCTOR_*`, `CLINICAL_*_VIEW`, `IPD_ADMISSION_VIEW`, `IPD_BED_ALLOCATE`, `IPD_DISCHARGE`, `LAB_ORDER_*`, `RADIOLOGY_ORDER_VIEW`, `RADIOLOGY_REPORT_VIEW`, `USER_*`, `PERMISSION_*`, `SAAS_*`, `SUBSCRIPTION_*`, `NOTIFICATION_*`, `REPORT_QUERY`, `AUDIT_READ`, `ORGANIZATION_CREATE`, `BRANCH_CREATE`, `BREAK_GLASS_GRANT`.

## 7. Critical Security Gaps

1. **Authorization is imperative, not declarative.** No `@PreAuthorize`/`@Secured`/`@RolesAllowed` anywhere despite `@EnableMethodSecurity`. Checks live in service methods via `AuthorizationService.requirePermission()`.
2. **Large unverified surface.** Only ~120 `require*` call sites exist across 454 endpoints → many endpoints are protected by **authentication only**. Examples of services with no `require*` call found: `PatientService`, `PatientContactService`, `PatientIdentifierService`, `PatientConsentService`, `PatientVitalService`, `OrganizationService`, `BranchService`, `CompanyService`, `UserService`, `SubscriptionService`, `PlanService`, `FeatureService`, `NotificationService`, `WardService`, `RoomService`, `BedService`, `AdmissionTypeService`, `PaymentMethodService`, `RefundMethodService`, `DoctorProfileService` (profile CRUD), `DoctorFeeService`, `DoctorLeaveService`, `DoctorBlockedSlotService`, `LabOrderService`, `LabSampleService`, `RadiologyOrderService` reads, `RadiologyStudyService`, master-data services, `DischargeService`.
3. **Permission seed drift** (§6) makes several guarded endpoints effectively unreachable (always 403) and undermines the model: a permission must exist *and* be granted.
4. **Missing object-level (BOLA) checks** are not visible at the controller layer; whether services enforce tenant/patient ownership was not fully verified.
5. **Portal + webhook paths are permitAll**; security relies on in-controller session/HMAC validation.
6. **`PATIENT` role has no staff-API representation** — isolation depends entirely on `PatientPortalAuthService` binding the session to one patient.
7. **`requireOrganizationMatch` is available but rarely used** (no call sites found in the sweep), so cross-organization access to resources keyed by UUID relies on service-layer query scoping.
8. **Master/billing platform endpoints** (`Saas*`, subscriptions/plans/features) gate on `requireAnyRole("SUPER_ADMIN","COMPANY_ADMIN")`, but the controller descriptions claim tenant scoping and subscription feature checks that are not visible in code.

## 8. Assumptions and Unresolved Questions

1. Role codes other than `SUPER_ADMIN`/`COMPANY_ADMIN` are unconfirmed (data-driven; no seed).
2. The actual grants (`role_permissions`) are not seeded in migrations → the effective permission set per role at runtime is unknown.
3. Service-layer tenant/ownership scoping not exhaustively verified for all ~454 endpoints.
4. `AUDIT_READ`/`AUDIT_VIEW`, `REPORT_QUERY`/`REPORT_VIEW`, `BREAK_GLASS_GRANT`/`BREAK_GLASS_REQUEST`, `IPD_BED_ALLOCATE`/`IPD_BED_ASSIGN`, `ROLE_DELETE`/`ROLE_REMOVE` naming must be reconciled before any RBAC matrix can be enforced.
5. Whether `/api/v1/reports/*` uses `REPORT_VIEW/EXPORT/DOWNLOAD` (from `ReportPermissions`) exclusively is confirmed for report services, but other report-like endpoints (SaasReport) use `requireAnyRole`.

## 9. Modules Inspected

All 81 controllers were enumerated and all endpoint mappings extracted. All authorization call sites (`requirePermission`, `requireAnyPermission`, `requireRole`, `requireAnyRole`) were extracted (147 lines). RBAC entities (`Role`, `Permission`, `RolePermission`, `UserRole`), `AuthorizationService`, `ReportPermissions`, `PlatformAccessService`, `TenantAdministrationAccessService`, `SecurityFoundationConfig`, and `application.yml` were read. Flyway migrations were enumerated and V26 was read in full.

**Not fully inspected:** every service implementation class (only authorization-relevant lines were swept), repository query scoping, and non-migration seed/bootstrap scripts.

## 10. Key File Locations

- `backend/src/main/java/com/hms/common/config/SecurityFoundationConfig.java`
- `backend/src/main/java/com/hms/common/security/AuthorizationService.java`
- `backend/src/main/java/com/hms/common/security/AuthenticatedUser.java`
- `backend/src/main/java/com/hms/common/security/PlatformAccessService.java`
- `backend/src/main/java/com/hms/common/security/TenantAdministrationAccessService.java`
- `backend/src/main/java/com/hms/report/security/ReportPermissions.java`
- `backend/src/main/java/com/hms/rbac/entity/{Role,Permission,RolePermission,UserRole}.java`
- `backend/src/main/resources/db/migration/V26__seed_permission_catalog.sql`
- `backend/src/main/resources/application.yml`
