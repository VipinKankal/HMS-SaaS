# 14 - Authorization & Security Audit

Scope: authentication/authorization posture of the HMS-SaaS backend as observed from source on 2026-10-16. Findings are evidence-based (file/line where possible).

## 1. Authentication posture

| Control | Status | Evidence |
|---------|--------|----------|
| Staff auth = stateless JWT bearer | OK | `SecurityFoundationConfig` oauth2ResourceServer(jwt) |
| Portal auth = opaque session | OK (by design) | portal bearer resolver returns null; `PatientPortalAuthService` |
| CSRF disabled | Acceptable for token API | `csrf.disable()` |
| Session policy STATELESS | OK | `SessionCreationPolicy.STATELESS` |
| CORS origin validation | OK | `CorsConfigurationSource` + `HMS_SECURITY_CORS_ALLOWED_ORIGINS` |
| Rate limiting | Global only | `application.yml` (100 req / 60 s) |
| Request id / tracing | OK | `RequestIdFilter`, `X-Request-Id` |
| MFA | Available | TOTP; required roles configured (`SUPER_ADMIN,COMPANY_ADMIN,HOSPITAL_OWNER,HOSPITAL_ADMIN`) — the last two roles are unused in code |
| Refresh token rotation | Present | `RefreshTokenService`, V19 migration |
| Password reset tokens | Present | `PasswordResetService`, V18 |

## 2. Authorization posture — the core issue

**Method security is enabled but unused declaratively.** `@EnableMethodSecurity` is set; **no `@PreAuthorize`/`@Secured`/`@RolesAllowed` exist** anywhere. All authorization is imperative, inside services, via `AuthorizationService.requirePermission/requireRole`.

Consequences:
- Enforcement depends on every service author remembering to call `require*`.
- Controllers can appear protected in descriptions while the service performs no check.

### Coverage measurement

- Total endpoints: **454**.
- `require*` call sites found: **~120** (147 matched lines, several are helper definitions/conditionals).
- Therefore a **large fraction of endpoints have no permission/role check** and are protected by **authentication only**. Confirmed examples of services with **no** `require*` call:
  - Patient CRUD/contacts/identifiers/consents/vitals (`PatientService`, `PatientContactService`, `PatientIdentifierService`, `PatientConsentService`, `PatientVitalService`)
  - Organization/Branch/Company CRUD (`OrganizationService`, `BranchService`, `CompanyService`)
  - User management (`UserService`) and role assignment side effects beyond `Role_ASSIGN`
  - Subscription/Plan/Feature (`SubscriptionService`, `PlanService`, `FeatureService`, `PlanFeatureService`)
  - Notification (`NotificationService`)
  - IPD inventory (`WardService`, `RoomService`, `BedService`, `AdmissionTypeService`), `DischargeService`
  - Billing masters (`PaymentMethodService`, `RefundMethodService`), `PatientReceiptService`
  - Doctor (`DoctorProfileService`, `DoctorFeeService`, `DoctorLeaveService`, `DoctorBlockedSlotService`)
  - Lab (`LabOrderService`, `LabSampleService`, `LabReportService`, `LabTestMasterService`, `SampleTypeService`)
  - Radiology study/procedure/modality services
  - Master data reads (`ServiceMasterService`, `DepartmentService`, gender/blood-group reads)

## 3. Permission seed drift (High)

`V26__seed_permission_catalog.sql` seeds 77 permissions, but code demands codes that are **not seeded** (and vice-versa). Because `requirePermission` throws `ACCESS_DENIED` when the permission is absent, these actions **always fail on a fresh DB**:

Missing-from-seed but required: `OPD_CREATE`, `OPD_UPDATE`, `VISIT_TYPE_MANAGE`, `APPOINTMENT_TYPE_MANAGE`, `CONSULTATION_CREATE/COMPLETE/AMEND`, `PATIENT_BILL_VIEW/CREATE`, `PATIENT_PAYMENT_VIEW/CREATE`, `PATIENT_REFUND_VIEW/REQUEST/APPROVE/PROCESS`, `DOCUMENT_VIEW`, `DOCUMENT_DELETE`, `LAB_RESULT_ENTER/VERIFY/FINALIZE/AMEND`, `RADIOLOGY_REPORT_FINALIZE/AMEND`, `REPORT_VIEW`, `REPORT_DOWNLOAD`, `AUDIT_VIEW`, `BREAK_GLASS_REQUEST`, `IPD_BED_ASSIGN`, `ROLE_REMOVE`.

Seeded but never enforced (dead entries): `PATIENT_CHARGE_UPDATE/DELETE`, `PATIENT_IDENTIFIER_*`, `PATIENT_CONSENT_*`, `PATIENT_VITAL_*`, `DOCTOR_*`, `CLINICAL_*_VIEW`, `IPD_ADMISSION_VIEW`, `IPD_BED_ALLOCATE`, `IPD_DISCHARGE`, `LAB_ORDER_VIEW/CREATE`, `RADIOLOGY_ORDER_VIEW`, `RADIOLOGY_REPORT_VIEW`, `USER_*`, `PERMISSION_*`, `SAAS_INVOICE_*`, `SUBSCRIPTION_*`, `NOTIFICATION_VIEW/SEND`, `REPORT_QUERY`, `AUDIT_READ`, `ORGANIZATION_CREATE`, `BRANCH_CREATE`, `BREAK_GLASS_GRANT`.

**Impact:** controls are either non-functional (fail-closed) or illusory (seed implies control that code does not enforce). Either way the intended RBAC is not operable.

## 4. Object-level authorization (BOLA/IDOR) (High)

- `AuthorizationService.requireOrganizationMatch(UUID)` exists but has **no call sites**.
- `requireBranchId()` exists but is unused.
- Controllers accept raw UUIDs (`/organizations/{id}`, `/branches/{id}`, `/admissions/{id}`, `/documents/{documentId}`, `/patient-bills/{id}`, `/patients/{patientId}`) without visible ownership checks.
- Whether services scope queries by tenant/patient was not exhaustively verified; the absence of a standard helper strongly suggests inconsistent enforcement.

**Impact:** a user in one organization/branch may read or mutate another's data if service queries are not scoped.

## 5. Portal authorization (High)

- `/api/v1/portal/**` is permitAll at the filter chain; all security rests on `PatientPortalAuthService`.
- Portal list endpoints (`/portal/bills`, `/portal/lab-reports`, `/portal/dicom`, …) must filter strictly by the session's patient id. This could not be verified from controllers.
- No MFA/step-up documented for portal; global rate limit only.

## 6. Webhook authorization (Medium)

- `/api/v1/webhooks/**` permitAll; security relies on HMAC-SHA256 (`PaymentWebhookSignatureVerifier`).
- Confirm constant-time comparison and replay protection (V13 introduces callback uniqueness, V14 durable idempotency — good signs).

## 7. CSRF / session (Low)

- CSRF disabled — fine for bearer tokens, but ensure no cookie-based auth is added later.

## 8. Tenant context (Medium)

- `TenantContextFilter` establishes context from JWT; `AuthenticatedUser` exposes company/organization/branch. Enforcement in queries is not guaranteed (see §4).

## 9. Audit (Medium)

- `AuditQueryService` requires `AUDIT_VIEW` (**not seeded** — drift). V11 makes audit append-only (good).
- Break-glass exists (`BREAK_GLASS_REQUEST`), but active-grant listing and revoke endpoints lack checks.

## 10. Findings summary

| ID | Severity | Finding |
|----|----------|---------|
| AZ-01 | High | No declarative authorization; ~330 endpoints without a permission check (auth-only) |
| AZ-02 | High | Permission seed/code drift → guarded endpoints fail-closed or are unenforced |
| AZ-03 | High | Object-level authorization not enforced generically (`requireOrganizationMatch` unused) |
| AZ-04 | High | Portal is permitAll; isolation depends entirely on service-level patient binding (unverified) |
| AZ-05 | Medium | `requireBranchId`/branch scoping unused |
| AZ-06 | Medium | Seeded-but-unused permissions create false sense of control |
| AZ-07 | Medium | Webhook HMAC/replay semantics unverified (idempotency tables exist) |
| AZ-08 | Medium | Audit access guarded by an unseeded permission |
| AZ-09 | Low | MFA-required roles config references non-existent roles (`HOSPITAL_OWNER`, `HOSPITAL_ADMIN`) |
| AZ-10 | Low | No wildcard super-permission; SUPER_ADMIN is not universally effective without grants |
| AZ-11 | Info | Global-only rate limiting; no per-endpoint policies |

## 11. Recommendations (documentation only — no code changed)

1. Reconcile permission codes between V26 and code (single source of truth); add a startup check that fails if a `requirePermission` code is not in the catalog.
2. Seed role codes and default `role_permissions` for the 10 roles; document the intended grants (see 12-role-permission-matrix.md).
3. Introduce declarative guards (`@PreAuthorize`) or a controller-advice that maps endpoints→permissions, so enforcement is centrally auditable.
4. Adopt `requireOrganizationMatch`/`requireBranchId` uniformly; add patient-ownership assertions in patient-scoped services.
5. Add explicit permission codes for patient CRUD, receipts, organizations/branches/companies CRUD, subscriptions/plans/features, notifications send.
6. Verify portal service methods filter by session patient; add regression tests.
7. Separate refund REQUEST vs APPROVE/PROCESS grants to enforce segregation of duties.
8. Remove or wire up the unused seeded permissions; remove the unused MFA roles.
