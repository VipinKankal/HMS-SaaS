# HMS SaaS Backend — Master Findings Register

## Finding ID Format
`{DOMAIN}-{SEVERITY}-{NNN}` where SEVERITY: C=Critical, H=High, M=Medium, L=Low, I=Informational

---

## Critical Findings (C)

| ID | Domain | Title | Evidence | Impact | Fix Required |
|----|--------|-------|----------|--------|--------------|
| AUTH-C-001 | auth | MFA privileged-role lockout when feature disabled | `MfaService.java:73-75,99-109`; `AuthService.java:124-134,170-177`; `application.yml:29` | HOSPITAL_ADMIN, COMPANY_ADMIN, SUPER_ADMIN cannot log in if `hms.security.mfa.enabled=false` (default) | Make `isPrivilegedRole` respect `enabled` flag; or default `enabled=true` for privileged roles |
| SEC-C-001 | rbac | PermissionController has zero authorization | `PermissionController.java:29-47`; `PermissionService.java:30-62` | Any authenticated user can enumerate all permissions | Add `requirePermission("ROLE_VIEW")` to list/get |
| SEC-C-002 | breakglass | Break-glass grants inert — no enforcement callers | `BreakGlassService.java:106-122` (no callers); `AuditQueryService.java` never checks grants | Emergency access grants no actual capability | Wire `requireActiveGrant` into `AuditQueryService.list()` for `AUDIT_READ` scope |
| SEC-C-003 | document | Document download (`/content`) accepts token only — no org/branch re-validation | `DocumentController.java:130-142`; `DocumentService.download():267-286` | Leaked token grants cross-tenant document access | Re-validate org/branch in `download()` before streaming |
| TENANT-C-001 | patient | `Patient.organization_id` nullable; sub-entities lack tenant columns | `Patient.java:22-23`; `PatientIdentifier/Contact/Consent/Vital` no org/branch | DB allows null tenant; isolation purely via FK traversal | Add `NOT NULL` + `organization_id`/`branch_id` to all patient sub-entities |
| TENANT-C-002 | appointment | `Appointment.organization_id` & `branch_id` nullable | `Appointment.java:19-23` | Same as above | Add `NOT NULL` constraints |
| TENANT-C-003 | opd | `OpdVisit.organization_id` & `branch_id` nullable | `OpdVisit.java:19-23` | Same as above | Add `NOT NULL` constraints |
| TENANT-C-004 | doctor | `DoctorProfile` has no tenant columns | `DoctorProfile.java` | Isolation only via User join | Add `organization_id`/`branch_id` denormalized |
| TENANT-C-005 | clinical | All clinical entities lack tenant columns | `Consultation/Diagnosis/Prescription/ClinicalNote` | Isolation only via OPD visit FK | Add denormalized tenant columns for defense-in-depth |

---

## High Findings (H)

| ID | Domain | Title | Evidence | Impact | Fix Required |
|----|--------|-------|----------|--------|--------------|
| AUTH-H-001 | auth | No permission seed data — all `requirePermission` checks fail on fresh DB | Grep: no seed/insert/CommandLineRunner for permissions | Fresh deployments unusable | Add permission seed migration (V26) |
| BILL-H-001 | patientbilling | `PatientChargeService.create()` missing `requirePermission("PATIENT_CHARGE_CREATE")` | `PatientChargeService.java:53-82` | Any org member can create charges | Add permission check |
| BILL-H-002 | saasbilling | SaasInvoice create lacks idempotency key | `SaasInvoiceController.java:58-68`; service has no natural key | Duplicate invoices on retry | Add client-provided idempotency key to service |
| SUB-H-001 | subscription | No expiry worker — subscriptions never auto-transition to EXPIRED | `SubscriptionAccessPolicy.java:10-18`; no worker found | Manual status changes required | Create scheduled job for expiry transitions |
| SUB-H-002 | subscription | No renewal workflow — no auto-invoice generation | `SubscriptionController` only manual endpoints | Manual renewal only | Implement renewal job + webhook integration |
| IPD-H-001 | ipd | IPD endpoints have zero permission checks | All IPD controllers delegate to services with only org checks | Any org member can admit/discharge/assign beds | Add `IPD_*` permissions + checks |
| LAB-H-001 | laboratory | Lab order/study detail endpoints lack branch checks | `LabOrderController`, `RadiologyOrderController`, `RadiologyStudyController` | Same-org different-branch users can access | Add branch validation in service getters |
| DICOM-H-001 | dicom | PACS integration is metadata-only stub | `HttpPacsClientTest` mocks all HTTP; no C-STORE SCP | No actual DICOM file receive/store | Clarify if PACS bridge external or implement DIMSE |

---

## Medium Findings (M)

| ID | Domain | Title | Evidence | Impact | Fix Required |
|----|--------|-------|----------|--------|--------------|
| AUTH-M-001 | auth | `UserService.changePassword` tokenVersion bump unverified | `AuthService.java:204-211`; `UserServiceTest.java:79-93` | Access tokens may not invalidate on password change | Add test asserting tokenVersion increment |
| AUTH-M-002 | auth | `MfaService.isMfaRequiredForUser` incomplete (always false for privileged) | `MfaService.java:78-94` | Dead code, misleading | Remove or implement |
| AUTH-M-003 | auth | `MfaService.recoveryCodeService` non-final field after constructor | `MfaService.java:61,66` | Code style inconsistency | Move field declaration before constructor |
| RBAC-M-001 | rbac | `RoleService.list()` for SUPER_ADMIN returns all roles cross-org (intended) | `RoleService.java:74-77` | Low sensitivity but verbose | Document as intended |
| RBAC-M-002 | rbac | No permission on `RoleController` delete endpoint | `RoleController.java:74`; service has `ROLE_REMOVE` | Controller doesn't check, service does | Add permission check in controller |
| TENANT-M-001 | patient | No branch scoping on Patient domain | `Patient` entity lacks `branch_id` | Multi-branch orgs cannot isolate patients | Add `branch_id` to Patient + sub-entities |
| TENANT-M-002 | appointment | `AppointmentType.branch_id` nullable | Referenced in `AppointmentService.validateBooking()` line 217 | Global types across branches | Make NOT NULL or document |
| TENANT-M-003 | clinical | `PrescriptionService.update()` deletes ALL items then recreates | `PrescriptionService.java:105-112` | Audit trail broken for items; race on concurrent updates | Implement diff-based update |
| TENANT-M-004 | opd | Raw SQL for appointment status update in `OpdVisitService.create()` | `OpdVisitService.java:103` | Bypasses audit/state machine | Use repository + state machine |
| CONC-M-001 | ipd | BedAssignmentRepository missing pessimistic lock | `BedAssignmentService.java:66,83` | Race on concurrent transfer | Add `findForUpdate` to repository |
| CONC-M-002 | saasbilling | Coupon usage count non-atomic | `SaasInvoiceService.java:397-417` | Concurrent invoices can exceed maxTotalUsages | Use `FOR UPDATE` on coupon or atomic increment |
| BILL-M-001 | patientbilling | Overpayment prevention only service-layer | `PatientPaymentService.java:249-260` | Race if two payments commit concurrently | Add DB check constraint or serialize per-patient |
| BILL-M-002 | saasbilling | No idempotency on SaasRefund create | `SaasRefundController.java` | Duplicate refunds on retry | Add idempotency header |
| SUB-M-001 | subscription | FeatureEnforcementInterceptor hardcoded 3 modules | `FeatureEnforcementInterceptor.java:18-21` | New modules require code change | Make feature-module map configurable |
| SUB-M-002 | subscription | Subscription trial→active auto-transition missing | No worker found | Manual transition required | Add scheduled job |
| ORG-M-001 | organization | Non-admin list returns single org only | `OrganizationService.java:57-63` | COMPANY_ADMIN cannot list all orgs in company | Add company-scoped list for COMPANY_ADMIN |
| BRANCH-M-001 | branch | Non-admin list returns single org only | `BranchService.java:62-67` | Same as above | Add company-scoped list |
| DOC-M-001 | document | No MIME type / file size validation | `DocumentService.decode():347-356` only base64 | Malicious uploads possible | Add whitelist + max size config |
| DOC-M-002 | document | No document version purge/archive policy | `DocumentVersion` no retention | Unbounded growth | Add retention config + cleanup job |
| AUDIT-M-001 | audit | Audit query requires branch context — org admins 403 | `AuditQueryService.java:24-26` | Org/platform admins cannot read audit | Add org-wide query path for admins |
| AUDIT-M-002 | audit | `LoginAuditLog` not exposed via API | `LoginAuditLogRepository.java:7-8` | Login/refresh/MFA events invisible | Add controller + service |

---

## Low Findings (L)

| ID | Domain | Title | Evidence | Fix Required |
|----|--------|-------|----------|--------------|
| AUTH-L-001 | auth | Logout revokes ALL sessions (not just current) | `AuthService.java:195-202` | Document or add single-session logout |
| PATIENT-L-001 | patient | No re-activate patient endpoint (archive only) | `PatientService.java:116-125` | Add re-activate transition |
| PATIENT-L-002 | patient | `PatientVital.recordedBy` not validated | `PatientVitalService.java:74-78` | Validate against current user |
| APPT-L-001 | appointment | List allows cross-branch doctor/patient filter | `AppointmentService.list()` line 75 | Validate filter IDs belong to branch |
| DOCTOR-L-001 | doctor | No schedule overlap validation | `DoctorScheduleService` | Add overlap check on create/update |
| DOCTOR-L-002 | doctor | `DoctorAccessService.requireDoctor()` fetches User separately (N+1) | `DoctorAccessService.java:32-35` | Join fetch User |
| OPD-L-001 | opd | `OpdQueueController.getQueue()` accepts branchId but overrides | `OpdQueueService.java:37-39` | Remove param or use it |
| CLINICAL-L-001 | clinical | `ClinicalNote.createByVisit` bypasses consultation linkage | `ClinicalNoteController.java:58-65` | Require consultationId or document |
| CLINICAL-L-002 | clinical | Amendment doesn't set `amendedAt` on original note | `ClinicalNoteService.java:119-145` | Set `amendedAt` on original |
| DOC-L-001 | document | Duplicate download endpoints (POST + GET) | `DocumentController.java:106-120` | Remove one |
| NOTIF-L-001 | notification | `markAllRead` is org-wide, not user-scoped | `NotificationService.java:143-151` | Scope to current user |
| NOTIF-L-002 | notification | No idempotency key on create | `NotificationService.java:77-89` | Add idempotency key |
| REPORT-L-001 | report | `HMS_REPORT_ACCESS_SECRET` defaults blank → random per JVM | `application.yml:69`; `ReportExportTokenService.java:32-39` | Require in prod config |
| REPORT-L-002 | report | No retry for failed exports | `ReportExportService.java:165-194` | Add retry with backoff |
| JOBS-L-001 | jobs | No distributed scheduler lock on any job | `SubscriptionExpiryJob`, `TokenCleanupJob` | Add ShedLock or DB advisory lock |
| MASTER-L-001 | master | Gender/BloodGroup writes guarded by SUPER_ADMIN role | `GenderMasterService.java:56,67` | Document as intended |

---

## Informational / Accepted Risks (I)

| ID | Domain | Title | Evidence | Decision |
|----|--------|-------|----------|----------|
| PERF-I-001 | subscription | Entitlement caching deferred (PERF-003) | `SubscriptionService.java:152-172` | Accepted: security-sensitive, no measured bottleneck |
| SEC-I-001 | auth | Forced password rotation deferred (MISSING-005) | `UserService.java` | Accepted: product decision required |
| TD-I-001 | all | Large service classes (TD-002) | `PatientBillService` (311), `AuthService` (291) | Accepted: cohesive, tested, refactor risk |
| TD-I-002 | all | Direct repository access in services (TD-003) | Various services | Accepted: idiomatic for layered Spring |

---

## Fixed Findings (from prior session)

| Original ID | Domain | Title | Status |
|-------------|--------|-------|--------|
| SEC-001/002/003 | clinical/patient | BOLA/IDOR in GET/DELETE endpoints | FIXED & VERIFIED |
| SEC-004 | auth | Missing org scoping in password reset | FIXED & VERIFIED |
| SEC-005 | auth | CORS misconfiguration | FIXED & VERIFIED |
| SEC-006 | auth | Privileged MFA bypass on refresh | FIXED & VERIFIED |
| SEC-007 | auth | Password reset token version mismatch | VERIFIED NO DEFECT |
| BUG-004 | auth | User status not checked in refresh | FIXED & VERIFIED |
| BUG-005 | auth | MFA code not cleared after failed | FIXED & VERIFIED |
| USER-AUTHZ-001 | user | UserAdminService zero authorization | FIXED & VERIFIED |
| DB-SCHEMA-DRIFT | db | 7 missing columns (V24) | FIXED & VERIFIED |
| ENTITLEMENT-GATE-001 | subscription | Feature gates bypassed (package prefix) | FIXED & VERIFIED |
| MFA-DISABLE-001 | auth | MFA disable FK violation | FIXED & VERIFIED |
| PAYMENT-GATEWAY-OVERPAY | billing | Overpayment in webhook | FIXED & VERIFIED |
| PAYMENT-FAILED-REUSE | billing | Failed payment reusable | FIXED & VERIFIED |
| TD-004 | db | Missing subscription indexes (V25) | FIXED & VERIFIED |
| TD-005 | auth | Hardcoded JWT TTL | FIXED & VERIFIED |
| MISSING-001 | auth | No password policy | FIXED & VERIFIED |
| MISSING-002 | user | No account unlock endpoint | FIXED & VERIFIED |
| PERF-002 | billing | Charge retrieval without pagination | FIXED & VERIFIED |
| MISSING-003 | clinical | Missing soft-delete validation | FALSE POSITIVE |
| MISSING-004 | all | No API rate limiting | FALSE POSITIVE |
| PERF-001 | auth | N+1 in AccessContextService | FALSE POSITIVE |
| BUG-001/002 | clinical | Duplicate endpoint mappings | FALSE POSITIVE |
| BUG-003 | clinical | Diagnosis delete returns null | FALSE POSITIVE |

---

## Summary Counts

| Category | Count |
|----------|-------|
| Critical (C) | 7 |
| High (H) | 9 |
| Medium (M) | 25 |
| Low (L) | 16 |
| Informational/Accepted (I) | 4 |
| Previously Fixed | 20 |
| Previously False Positive | 7 |
| Previously Deferred | 4 |

**Total Active Findings**: 61 (7C + 9H + 25M + 16L + 4I)
**Critical/High Priority for Release**: 16