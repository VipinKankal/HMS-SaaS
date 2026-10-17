# HMS SaaS — Bugs, Errors & Fix Plan

**Audit date:** 2026-10-17
**Scope:** All confirmed defects found during the production audit, with exact evidence,
impact, remediation and verification steps. Items marked SUSPECTED could not be confirmed
against a running system and must be validated before/while fixing.

## Severity legend

| Sev | Meaning |
|---|---|
| **P0** | Blocks a core user workflow / feature is broken in production. Fix immediately. |
| **P1** | High impact — data integrity, security, or contract mismatch. Fix before release. |
| **P2** | Medium — correctness/performance/consistency risk. Fix in next sprint. |
| **P3** | Low — polish, robustness, observability. Backlog. |

## Counts

| Severity | Count |
|---|---|
| P0 | 27 (frontend contract breaks) + 1 (admin/portal placeholder UI) |
| P1 | 5 (RBAC permission gaps, hardcoded default password, billing tax-record nulls, method mismatches, invalid JPA mapping) |
| P2 | 6 |
| P3 | 5 |

---

# P0 — Core Frontend↔Backend Contract Breaks

**Finding P0-1** — 27 frontend API call sites target paths that **do not exist** on the backend.

Evidence: `_fe_frontend_only.txt`; full machine list in `HMS-SAAS-ALL-API-COVERAGE-MATRIX.csv`
(rows classified `FRONTEND_ONLY`).

| Frontend call | Verb | Declared in | Real backend equivalent |
|---|---|---|---|
| `/clinical-notes/draft` | POST | `services/opd.js` | `POST /api/v1/opd/visits/{visitId}/clinical-notes` |
| `/clinical-notes/finalize` | POST | `services/opd.js` | `POST /api/v1/clinical-notes/{noteId}/finalize` |
| `/diagnoses/search` | GET | `services/opd.js` | `GET /api/v1/diagnosis-masters...` (search) |
| `/opd-queue` | GET | `services/opd.js` | `GET /api/v1/opd/queue` |
| `/opd-queue/{token}/call` | POST | `services/opd.js` | `POST /api/v1/opd/queue/{id}/call` |
| `/opd-queue/{token}/start-consultation` | POST | `services/opd.js` | `POST /api/v1/opd/queue/{id}/start` |
| `/patientbilling/bills` | GET/POST | `services/billing.js` | `/api/v1/patient-bills` |
| `/patientbilling/bills/{id}` | GET | `services/billing.js` | `/api/v1/patient-bills/{id}` |
| `/patientbilling/bills/{billId}/payments` | POST | `services/billing.js` | `/api/v1/patient-payments` |
| `/patientbilling/refunds` | POST | `services/billing.js` | `/api/v1/patient-refunds` |
| `/radiology-orders` | GET | `services/radiology.js` | `/api/v1/radiology/orders` |
| `/radiology-orders/{id}` | GET | `services/radiology.js` | `/api/v1/radiology/orders/{id}` |
| `/radiology-orders/{orderId}/finalize` | POST | `services/radiology.js` | radiology order/report endpoints |
| `/radiology-orders/{orderId}/report` | POST | `services/radiology.js` | `POST /api/v1/radiology/reports` |
| `/radiology-orders/{orderId}/viewer` | POST | `services/radiology.js` | PACS study endpoints |
| `/lab-orders/{orderId}/collect-sample` | POST | `services/laboratory.js` | `/api/v1/lab-samples...` |
| `/lab-orders/{orderId}/results` | POST | `services/laboratory.js` | `/api/v1/lab-results...` |
| `/lab-orders/{orderId}/verify` | POST | `services/laboratory.js` | lab-results verify endpoint |
| `/lab-orders/{orderId}/finalize` | POST | `services/laboratory.js` | `/api/v1/lab-reports...` |
| `/appointments/available-slots` | GET | `services/appointment.js`, `services/doctor.js` | doctor-schedule slots endpoint |
| `/patients/{uhid}/timeline` | GET | `services/patient.js` | no direct endpoint (compose) |
| `/patients/duplicate-search` | GET | `services/patient.js` | `GET /api/v1/patients` w/ filters |
| `/rbac/roles` | GET | `modules/RoleManagement.jsx` | `GET /api/v1/roles` |
| `/saasbilling/subscriptions` | GET | `modules/SaaSBilling.jsx` | `GET /api/v1/subscriptions` |
| `/ipd/dashboard` | GET | `modules/IpdDashboard.jsx` | no backend aggregate endpoint |

**Impact:** patient billing, payments, refunds, radiology, OPD queue, laboratory workflow,
clinical notes, diagnosis search, role management, SaaS billing and IPD dashboard are all
**broken at runtime** (404). These are real, reachable pages.

**Root cause:** frontend service layer was authored against an assumed API surface that
diverges from the backend's actual naming (`/patient-bills` not `/patientbilling/bills`,
`/roles` not `/rbac/roles`, `/lab-samples`+`/lab-results`+`/lab-reports` not `/lab-orders/*`, etc.).

**Fix:**
1. Regenerate/replace the frontend service methods to call the real paths (table above + CSV).
2. Add an integration check that fails CI when a frontend call path is absent from the
   generated OpenAPI (see process fix).
3. Where a backend aggregate is genuinely missing (`/ipd/dashboard`, `/patients/{uhid}/timeline`),
   either add the endpoint or compose client-side.

**Verification:** for each service, call the endpoint in Swagger UI and confirm 200; add a
contract test that loads `openapi.json` and asserts every frontend path exists.

---

**Finding P0-2** — 17 module/portal pages are **1-line placeholders** (empty stubs) plus a
near-empty Dashboard.

Evidence (line counts): `BranchManagement.jsx`, `DepartmentList.jsx`, `DocumentManager.jsx`,
`FeatureManagement.jsx`, `HospitalReports.jsx`, `Organization.jsx`, `Settings.jsx`,
`Dashboard.jsx` (10 lines), and ALL 10 `patient_portal/*.jsx` files (`PatientDashboard`,
`PatientAppointments`, `PatientBillingPortal`, `PatientPrescriptions`, `PatientDocuments`,
`PatientNotifications`, `PatientProfilePortal`, `PatientVisits`, `LaboratoryReportsPortal`,
`RadiologyReportsPortal`) — each 1 line.

**Impact:** admin surface and the entire patient portal are non-functional. Backend APIs
exist (`PatientPortalController`, `PortalResourceController`, org/branch/department/report
controllers) but have no UI.

**Fix:** implement these modules (or remove the routes if out of scope for the release).

---

# P1 — High Impact

## P1-1 RBAC permission catalog gaps — endpoints unreachable for every role except SUPER_ADMIN

**Evidence:** `TenantRoleProvisioner.java:57-82` (role→permission catalog) and Flyway
`V26__seed_permission_catalog.sql`, `V30__flow2_invitation_acceptance_and_staff_scoping.sql`.

Permissions **checked in code but never seeded** (so `requirePermission` always denies for
non-super-admins):

| Permission | Checked at (example) |
|---|---|
| `OPD_CREATE` | OPD visit creation |
| `OPD_UPDATE` | OPD visit update |
| `CONSULTATION_CREATE` | `ClinicalNoteService.java:63`, `ConsultationService.java:46`, `DiagnosisService.java:43`, `PrescriptionService.java:56` |
| `CONSULTATION_COMPLETE` | `OpdVisitService` status transition |
| `CONSULTATION_AMEND` | consultation amend |
| `IPD_BED_ASSIGN` | IPD bed assignment |
| `PATIENT_REFUND_VIEW` | patient refund read |
| `APPOINTMENT_TYPE_MANAGE` | appointment-type admin |
| `VISIT_TYPE_MANAGE` | visit-type admin |
| `LAB_RESULT_VERIFY` | `LabResultService.java:40` (verify lab result) |
| `BREAK_GLASS_REQUEST` | `BreakGlassService.java:32` (break-glass grant/revoke) |
| `DOCUMENT_VIEW` | `DocumentService.java:45` (list/get/download documents) |

Additionally, `HOSPITAL_OWNER` is granted `AUDIT_READ` (`TenantRoleProvisioner.java:61`) but
the audit query enforces `AUDIT_VIEW` (`AuditQueryService.java:32`); V30 later seeds
`AUDIT_VIEW` as a permission but **no role is granted it**. Result: audit logs are viewable
only by SUPER_ADMIN.

**Impact:** core clinical and facility operations (create OPD visit, create consultation /
note / diagnosis / prescription, assign bed) are denied to DOCTOR/RECEPTIONIST/etc. Only the
global SUPER_ADMIN bypass (`AuthorizationService.java:58`) works. This is a release blocker
for all non-super-admin users.

**Fix:** add the missing codes to a new Flyway migration (e.g. `V31__rbac_permission_gaps.sql`)
and grant them to the appropriate catalog roles (Doctor: `CONSULTATION_CREATE/COMPLETE/AMEND`,
`OPD_*`; Receptionist: `OPD_CREATE/UPDATE`; etc.); align `AUDIT_READ` vs `AUDIT_VIEW`.

**Verification:** fresh DB, log in as DOCTOR, create a consultation → expect 200/201 not 403.
Add a test asserting every `requirePermission("X")` literal exists in the `permissions` table.

## P1-2 Hardcoded default super-admin password in base config

**Evidence:** `application.yml:39` — `password: ${HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD:vishu@123}`.
Bootstrap is disabled by default (`line 37: enabled: false`) but this property is inherited by
**all profiles including prod**, and `PlatformBootstrapRunner.java:53` consumes it. If an
operator enables bootstrap without overriding the env var, a publicly-known super-admin is created.

**Impact:** potential full-platform compromise (super-admin can bypass all RBAC and tenant scoping).

**Fix:** remove the default value (`password: ${HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD:}`) and make
the runner **fail fast** if bootstrap is enabled but the password is blank/weak. Keep bootstrap
disabled in prod (`HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED=false`).

**Verification:** start with `HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED=true` and no password → app must
refuse to start.

## P1-3 Patient bill tax records persisted with NULL foreign keys

**Evidence:** `PatientBillService.java:174-185` builds `PatientTaxRecord` and sets
`taxRecord.setPatientBillId(bill.getId())` / `setPatientBillItemId(item.getId())` **before**
`repository.save(bill)` (line 200) and `itemRepository.saveAll(items)` (line 204). At that point
`bill.getId()` and `item.getId()` are **null** (UUIDs are generated on persist). Records are
then saved at line 205 with null FKs, and are also **omitted from the API response**.

**Impact:** orphaned/incorrect tax audit rows; tax reporting and bill reproduction are unreliable.

**Fix:** save the bill and items first, back-fill `patientBillId`/`patientBillItemId` on each
`PatientTaxRecord`, then `saveAll(taxRecords)`; include tax records in the response. Matches the
pattern already used for discount records (lines 207+).

**Verification:** create a bill with a taxable service and `taxRate>0`; assert
`patient_tax_records.patient_bill_id IS NOT NULL` and equals the bill id.

## P1-4 HTTP method mismatches between frontend and backend

**Evidence:** `_fe_method_mismatch.txt`.

| Frontend | Verb | Backend offers |
|---|---|---|
| `/appointments/{id}` | `PATCH` | GET, PUT only |
| `/patients/{uhid}` | `PATCH` | GET, PUT only |
| `/clinical-notes/{visitId}` | `GET` | PUT only (note: param is `visitId`; backend's read path differs) |

**Impact:** update appointment / update patient / read clinical note → 405 Method Not Allowed.

**Fix:** either change the frontend to `PUT` (and correct path/param), or add `PATCH` aliases
on the backend. For clinical notes, call the real read endpoint for a visit.

**Verification:** hit each path with the corrected verb → 200.

## P1-5 Invalid JPA `mappedBy` mapping on `Patient`

**Evidence:** `patient/entity/Patient.java:64-68`
```java
@OneToMany(mappedBy = "patientId")
private List<PatientContact> contacts;

@OneToMany(mappedBy = "patientId")
private List<PatientIdentifier> identifiers;
```
`PatientContact.patientId` (`PatientContact.java:19-20`) and `PatientIdentifier.patientId` are
plain `@Column(name="patient_id") private UUID patientId;` — i.e. a **basic column, not a
`@ManyToOne` association**. JPA requires `mappedBy` to name an association attribute on the
owning side; pointing it at a scalar `UUID` field is invalid. Hibernate raises
`AnnotationException: mappedBy reference an unknown target entity property` when the mapping is
processed.

**Impact:** the persistence unit cannot initialize once past datasource/Flyway setup (startup
failure), and the `contacts`/`identifiers` collections are unusable. SUSPECTED to be the *next*
startup failure after the current DB-connection issue is resolved.

**Fix:** make the owning side an association
(`@ManyToOne @JoinColumn(name="patient_id") private Patient patient;` on
`PatientContact`/`PatientIdentifier`, and `mappedBy = "patient"` on `Patient`), or drop the
`@OneToMany` collections if not needed and query by `patientId` instead.

**Verification:** boot the application with a live DB; confirm the context starts and that
`patient.getContacts()` populates.

---

# P2 — Medium

## P2-1 N+1 queries
- `PatientBillService.list` — 3 extra queries per bill.
- `UserAdminService.list` — 4 extra queries per user.
- `BranchMapper` — lazy `organization` load per branch.
- `AccessContextService` — lazy access checks per call.
**Impact:** latency and DB load scale linearly with page size. **Fix:** fetch-join projections
or batch `IN` queries; enable Hibernate `@BatchSize`. **Verify:** SQL statement count tests.

## P2-2 Find-or-create races without DB unique constraints
`TenantRoleProvisioner.ensureRole` / `ensureRoleAssignment` use read-then-write with no unique
constraint on `roles(organization_id, code)` or `user_roles(user_id, role_id, status)`. Two
concurrent invitations/acceptances can create duplicate roles/assignments.
**Fix:** add unique indexes + handle `DataIntegrityViolationException` with retry/read. **Verify:**
concurrency test.

## P2-3 Duplicate/conflicting CORS configuration
`BusinessWebConfiguration.java:14-20` registers `allowedOrigins("http://localhost:5173","...5174")`
with `allowCredentials(true)` and `allowedHeaders("*")`, separate from the hardened
`SecurityFoundationConfig` CORS source. `allowedHeaders("*")` + credentials is spec-problematic
and the localhost origins are unsafe defaults.
**Fix:** keep a single CORS definition driven by `hms.security.cors.allowed-origins`; drop the
duplicate.

## P2-4 Branch boundary not enforced on radiology mutations
Radiology mutation paths validate organization but not the caller's branch, unlike other domains.
**Impact:** cross-branch write within the same org. **Fix:** add `requireBranch`-style checks.

## P2-5 Unverified subscription branch-scope rule (see Database report)
The documented rule ("single branch = organization-level subscription; multiple branches =
per-branch subscriptions") is **not enforced**: `SubscriptionService.create` (lines 84-123)
accepts a null `branchId` (org-wide) regardless of how many branches exist and never counts
branches. Only an org-wide partial unique index exists in the DB.
**Fix:** enforce in `SubscriptionService.create` (count active branches; reject org-wide
subscription when >1 branch, reject branch subscription when 1 branch) + matching DB constraint.

## P2-6 Backend integration test suite cannot load context (connection exhaustion)
**Evidence:** `_backend_test.log` — **761 tests run, 0 failures, 14 errors, BUILD FAILURE**.
Root cause: `org.postgresql.util.PSQLException: FATAL: sorry, too many clients already` during
`flywayInitializer` for `PaymentCallbackIntegrationTests` and `PortalSecurityIntegrationTests`.
**Impact:** CI is red; integration coverage is not actually executed.
**Fix:** cap Hikari pool for the test profile, share a single context (`@DirtiesContext` policy),
raise container `max_connections`, or reuse the datasource across test classes.

---

# P3 — Low

- **P3-1** `GlobalExceptionHandler` has no `IllegalArgumentException` handler → falls through to
  the `Exception` catch-all (`GlobalExceptionHandler.java:155`) returning 500 instead of 400.
- **P3-2** Unbounded `List`-returning endpoints (no pagination) — memory/latency risk.
- **P3-3** DELETE handlers return 200 with a body instead of 204.
- **P3-4** Missing `@Valid` on some request DTOs (e.g. notification templates, bed release reason)
  and constraint-less DTO fields.
- **P3-5** Frontend route guards are dead code: `components/auth/RouteGuards.jsx` defines
  `PermissionRoute`/`FeatureRoute`/`BranchAccessRoute` but they are never imported by
  `router.jsx`; `meta.permission` is used 0 times → per-route authorization is not enforced
  client-side (server-side enforcement still applies). Also no React error boundaries; session in
  memory only (full logout on reload).

---

# Build / Test Results (actual)

| Check | Result |
|---|---|
| Backend compile (`mvn compile`) | PASS |
| Backend tests (`mvn test`) | **FAIL — 761 run, 0 failures, 14 errors** (context load / DB connections) |
| Frontend lint (`eslint .`) | PASS, 1 warning (`react-refresh/only-export-components`, `routes/router.jsx:17`) |
| Frontend build (`vite build`) | PASS |
| Frontend unit tests (`vitest run`) | 12 / 12 PASS |
| E2E (Playwright/Cypress) | **None configured** |

> No backend test is reported as passing that errored; the 747 non-erroring tests did pass.

---

# Top-10 Fix Plan (recommended order)

1. **P0-1** Rewire the 27 broken frontend service calls to real backend paths (billing, radiology,
   OPD queue, laboratory, clinical notes, diagnoses, roles, subscriptions). *(unblocks most features)*
2. **P1-1** Add missing RBAC permissions + grant to catalog roles; align AUDIT_READ/VIEW.
3. **P1-2** Remove hardcoded super-admin password; fail fast on blank when bootstrap enabled.
4. **P1-3** Fix tax-record FK back-fill in `PatientBillService.create`.
5. **P1-4 / P1-5** Fix the 4 method mismatches and the invalid `Patient` `mappedBy` mapping.
6. **P0-2** Implement or remove the 17 placeholder admin/portal pages.
7. **P2-6** Stabilize the backend test harness (connection pool / context reuse) to get CI green.
8. **P2-2 / P2-5** Add DB unique constraints and enforce the subscription branch rule.
9. **P2-1** Resolve N+1 queries.
10. **Process** Add a CI contract test: every frontend API path must exist in the generated
    OpenAPI; and a CI test that every `requirePermission("X")` literal is in the `permissions` table.
