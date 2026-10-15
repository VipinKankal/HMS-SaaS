# HMS SaaS — Current Implementation and Remaining Work Audit

Audit date: 2026-10-10

## Scope and classification

Compared the current repository to Documents 01–04, 06–08, the database implementation status, the V8 preflight, and the consolidated database/backend decision package. Documents 02 and 03 are the primary database/backend specifications; the master specification sets project-wide authority and priority. Existing specifications and owner decision records were not changed.

Statuses mean:

- **Complete & verified:** the stated bounded requirement has implementation evidence and a passing test or direct catalog/source verification.
- **Implemented—verification pending:** code exists, but coverage or runtime evidence does not establish the requirement end to end.
- **Pending implementation:** no production implementation was found.
- **Blocked by owner decision:** implementation depends on a business/security policy the sources leave open.
- **Blocked by environment:** evidence requires access to a named external/persistent environment that was unavailable or expressly out of scope.

“Complete” applies only to the bounded item listed, not to the whole specification or release.

## Repository evidence

- Backend: 254 main Java files, 103 `@Entity` classes, and 103 Spring Data repository interfaces.
- Static table-name parity check against Document 02: all 103 canonical names have exactly one `@Entity` table mapping and a repository for that entity; no missing, extra, or unmapped entity/repository pair was found. This proves source-level name coverage, not full Hibernate type/constraint compatibility or tenant-safe query behavior.
- Production HTTP API: no controller classes or HTTP route annotations were found. The `@RestControllerAdvice` is common exception handling, not a business API. Test-only controller endpoints are not product APIs.
- Business services: one `@Service` was found (`JwtAccessTokenService`); no domain workflow services were found.
- Main Java package inventory includes appointment, audit, auth, branch, clinical, common, company, DICOM, doctor, document, IPD, laboratory, master, notification, OPD, organization, patient, patient billing, patient portal, radiology, RBAC, SaaS billing, subscription, and user. Package presence is not implementation evidence.
- `frontend/` exists but contains no files.
- Seven test classes exist: application/security foundation, JWT access-token and key configuration, password encoder, DoctorSchedule mapping, database foundation, and subscription state transitions. The database test uses a disposable PostgreSQL Testcontainer.

## Feature inventory by specification module

The statuses below describe product behavior, not package/entity presence. `Implemented` and `tested` are limited to the named evidence; no module is certified complete end to end.

| Feature slice | Status | Evidence / dependency |
|---|---|---|
| Build, common errors, request IDs, JWT primitives, password hashing | **Tested** | Existing application/security tests; foundation only. |
| Database migrations and JPA mappings | **Tested** | V1–V8 and Hibernate validation on disposable PostgreSQL; persistent targets remain uninspected. |
| Authentication, credential change, refresh, logout, lockout | **Blocked by owner decision** | Identity, lifecycle, lockout and revocation questions in P0 packet. |
| Company, organization, branch, branch selection | **Blocked by owner decision** | Tenant context, authority, branch membership, lifecycle and endpoint DTO contracts are incomplete. |
| RBAC and permission/resource authorization | **Blocked by owner decision** | Permission grants, freshness, resource ownership, feature enforcement and role scopes unresolved. |
| Subscription state transition policy | **Implemented and tested** | Source-defined state graph and 409 mapping only; no persisted workflow/API. |
| Subscription provisioning, feature entitlement, SaaS administration | **Blocked by owner decision** | Tenant/branch scope, role access, renewal/eligibility, lifecycle and billing decisions. |
| Internal user/role/department management | **Blocked by owner decision** | Depends on identity, tenant scope, RBAC, branch assignment and audit policy. |
| Master catalogs | **Pending implementation** | Persistence models exist; no production CRUD APIs/services or query-specific authorization. |
| Patients and patient portal identity | **Blocked by owner decision** | Organization ownership, identity matching, branch access and portal authentication/ownership. |
| Doctors and schedules | **Pending implementation** | Mapping verified; doctor-to-user uniqueness/scope and branch/timezone policy plus APIs/workflows remain. |
| Appointments and numbering | **Blocked by owner decision** | Branch/timezone, slot overlap, cancellation states, number allocation and concurrency predicates. |
| OPD, queues, vitals | **Blocked by owner decision** | Tenant/branch scope, walk-in and lifecycle/audit behavior need approved contracts. |
| Clinical notes, diagnoses, prescriptions | **Blocked by owner decision** | Clinical lifecycle, amendment, authorization, retention and historical snapshot policy. |
| IPD, beds, transfer, discharge | **Blocked by owner decision** | Active-assignment predicate, concurrency and retention/deletion behavior. |
| Laboratory orders, samples, results | **Blocked by owner decision** | Result state/amendment, verification authorities, audit and retention. |
| Radiology orders and reports | **Blocked by owner decision** | Authorization, report finalization/amendment and retention; no APIs/services. |
| DICOM/PACS | **Blocked by environment** | Requires approved PACS integration/configuration and external test service; metadata structures only. |
| Patient/Hospital Billing, tax, payments, refunds | **Blocked by owner decision** | Tax, rounding, refunds, idempotency, permissions and lifecycle; no executable workflow. |
| Company→Hospital SaaS Billing, tax, coupons, payments, refunds | **Blocked by owner decision** | SaaS lifecycle, entitlements, tax and finance policies; separate from patient billing. |
| Notifications | **Blocked by environment** | Provider/queue/configuration and failure/retry contracts are absent; no delivery workflow. |
| Documents/object storage | **Blocked by environment** | Storage provider/configuration and access/retention rules are absent; metadata structures only. |
| Audit and reporting/export | **Blocked by owner decision** | Append-only enforcement, event taxonomy, privacy/retention, authorization and export policy. |
| Frontend internal HMS and patient portal | **Blocked by environment** | No frontend files; Node/npm unavailable. Also depends on backend APIs and auth/session security decisions. |
| Production operations and release verification | **Blocked by environment** | No persistent environment evidence, deployment history, backup/restore drill, monitoring or smoke run. |

## Status by project area

| Area | Status | Evidence and remaining work |
|---|---|---|
| Build/application foundation | **Complete & verified** | Spring Boot/Maven project compiles in `mvn -o test`; application context starts in test profile. Production environment readiness is separate. |
| V1–V8 empty-database migration sequence | **Complete & verified** | Latest disposable PostgreSQL 14.24 Testcontainers run validated/applied 8 migrations and the catalog test checked the canonical table/column inventory and explicit structural rules. This is not deployment evidence. |
| Persistent dev/staging/prod migration history and V8 readiness | **Blocked by environment** | No target history was inspected. V4–V7 status is unknown per target. V8 preflight is documented; target owner must check history/checksums, NULL `legal_name`, backup/recovery, and release procedure. |
| Entity/repository name coverage | **Complete & verified** | Static parity check matched all 103 specification table names one-to-one to an entity `@Table` and a repository for that entity, with no missing/extra pair. |
| Entity runtime mapping against migrations | **Complete & verified** | The disposable PostgreSQL integration test now runs with Hibernate `ddl-auto=validate`; all 103 entity mappings initialized against V1–V8. The database catalog test also verifies the complete expected column/type inventory. This does not certify business semantics, every nullability marker in ORM metadata, or CRUD/query behavior. |
| Repository query behavior and tenant filtering | **Pending implementation** | All 103 repository interfaces exist, but business query methods, pagination/search coverage and tenant/branch-scoped filtering have not been implemented or verified. |
| Unmarked nullability, D-05 uniqueness, FK/action policies, tenant consistency, defaults/timestamps, checks/indexes, lifecycle/retention/concurrency, polymorphic ownership | **Blocked by owner decision** | Existing implementation has conservative defaults and current constraints; these do not become business approvals. See prioritized decisions below and the consolidated package. |
| Request IDs and API error/validation foundation | **Complete & verified** | MockMvc tests cover generated/propagated/invalid request IDs, 400 validation/malformed JSON, standardized 404 resource-not-found, 401/403 envelopes, and internal errors. |
| Standard success envelope | **Implemented—verification pending** | `ApiResponse` exists, but no production route uses it. Verify contract serialization through product endpoints when implemented. |
| JWT signing/verification and password encoder primitives | **Complete & verified** | RS256/key configuration, expiry/signature rejection, token issuance, and adaptive BCrypt hashing have focused tests. This is not a complete authentication workflow. |
| Authentication, credential changes, refresh rotation/revocation, account lockout/rate limits | **Blocked by owner decision** | No production login/refresh/logout flow. Identity uniqueness/normalization, token lifetimes/reuse behavior, lockout and invalidation semantics require decisions before safe endpoints. |
| RBAC, tenant/branch context, object ownership, feature/subscription enforcement | **Blocked by owner decision** | Method-security is enabled and requests require authentication, but role/permission mapping, trusted context construction, tenant-aware query enforcement, branch checks, and resource ownership are absent. Exact scope/authority rules need owner approval. |
| Company/organization/branch and user management APIs | **Blocked by owner decision** | Entities/repositories exist; no production controllers/services. The endpoints are listed in Document 04, and Batch 1 code-scope constraints are now behavior-tested. Production tenant filters, caller authority, DTOs, lifecycle, branch assignment and audit rules still require closure. See `docs/P0-Owner-Approval-Packet.md`. |
| Subscription state transition validation | **Complete & verified** for the explicit transition rule only | A service policy enforces the source-defined TRIAL/ACTIVE/PAUSED/EXPIRED/CANCELLED transition graph, and invalid transitions map to HTTP 409 `INVALID_STATE_TRANSITION`. Subscription API, tenant authorization, subscription creation/renewal, feature enforcement and billing effects remain pending or decision-blocked. |
| Masters, patients, patient portal, doctors, appointments | **Pending implementation** | Persistence models exist. No production routes or domain services; registration/ownership/availability/slot concurrency and portal identity/security flows remain to implement. Some patient identity and tenant details depend on owner decisions. |
| OPD, clinical notes, diagnosis, prescriptions, IPD, bed management/discharge | **Pending implementation** | Packages/models exist; no workflow services, APIs, state transition enforcement, or end-to-end tests. Clinical lifecycle/retention and race-safety decisions are dependencies. |
| Laboratory, radiology, DICOM/PACS | **Pending implementation** | Persistence structures exist; order/sample/result amendment/report workflows, PACS integration/security, APIs, and tests are absent. Clinical amendment, access, storage and retention rules need domain approval. |
| Patient/Hospital Billing | **Pending implementation** | Its own patient-billing package and schema records are separate from SaaS billing. No calculation, payment, refund, API/service workflow, tax calculation or regression tests were found. Finance must approve unresolved rounding/refund/tax/lifecycle policies. |
| Company → Hospital SaaS billing | **Pending implementation** | Separate `saasbilling` package and schema records exist. No SaaS invoice/payment/coupon/refund services or APIs. Do not share patient billing or tax records/calculations/workflows. |
| Notifications, documents, audit, reporting, exports, webhooks | **Pending implementation** | Data structures/packages exist; delivery, storage integration, immutable audit policy, authorization, retention, idempotency and operational tests are absent. Some policies require owner decisions. |
| Frontend | **Blocked by environment** | `frontend/` contains no files. Node/npm are not available in this environment, so a frontend cannot be built or verified here. The login endpoint request/response is specified, but its backend endpoint is absent and token/browser-session handling remains an owner/security decision; implement the UI against a live contract after those dependencies close. |
| Testing/release readiness | **Implemented—verification pending** | Latest 36 tests cover foundation, subscription transition validation, and migration/catalog slices. Required repository/API/workflow/negative-security/E2E/performance/concurrency/backup-restore/production-smoke evidence remains absent. |

### Existing test-class review

| Test class | Status | Current coverage / gap |
|---|---|---|
| `HmsSaasApplicationTests` | **Complete & verified** for covered cases | Context, health, request IDs, validation/malformed JSON, standardized 404/409, 401/403, JWT acceptance/rejection. It uses test-only controller routes; no production API coverage. |
| `DatabaseFoundationIntegrationTests` | **Complete & verified** for covered cases | Disposable PostgreSQL V1–V8 migration/catalog/constraint checks; Hibernate validates all 103 entity table/column/type mappings at context startup; selected persistence/health checks and approved company/organization/branch uniqueness scopes. It is not a repository query suite for all modules. |
| `JwtAccessTokenServiceTest` | **Complete & verified** for covered cases | Access-token claims/lifetime and deterministic service behavior; does not test login/refresh/revocation. |
| `JwtKeyConfigurationTest` | **Complete & verified** for covered cases | RSA key configuration and validation; not production key rotation/operations. |
| `PasswordEncoderConfigurationTest` | **Complete & verified** for covered cases | Adaptive hashing, distinct salts, correct/incorrect password comparison; no credential storage workflow. |
| `DoctorScheduleMappingTest` | **Complete & verified** for covered cases | Java types for SQL day/time fields; no scheduling API, overlap, timezone, leave, or concurrency behavior. |
| `SubscriptionStateTransitionPolicyTest` | **Complete & verified** for covered cases | Every explicitly allowed subscription status transition and invalid/terminal transitions; no persistence, authorization, billing side effect, or end-to-end subscription workflow. |

All seven classes passed in the latest full run. The broader test requirements in Document 08 remain pending; passing these classes does not certify those unimplemented test layers.

## Prioritized owner decisions

Detailed source citations, alternatives and owners are in `Database-and-Backend-Decision-Package.md`. The queue below is ordered by what blocks secure implementation first. Recommendations below are options for approval, not decisions.

| Priority / issue | Source evidence | Recommended option | Impact and dependencies | Approval required |
|---|---|---|---|---|
| **P0 — Tenant and branch enforcement (D-10)** | Master §§4, 36–37, 69–70; Security §§4–8; Workflow §§2–4; D-10 | Approve affected table/field inventory, optional-branch rules, trusted context, and composite DB/service enforcement. Never trust client tenant IDs. | Blocks all tenant-scoped APIs/repositories and determines safe query patterns. Depends on FK/nullability/index decisions. | Product/tenant security owner and database architecture. |
| **P0 — Identity, auth, RBAC contract** | Backend §§10–15; Security §§13–40; tables `users`, `user_credentials`, `refresh_tokens`, role/permission mappings | Approve email lookup scope/normalization, credential migration, token lifetime/rotation/reuse, revocation/versioning, lockout values, authority freshness and branch assignment rules before auth endpoints. | Blocks login, refresh/logout, authorization and user APIs. Depends on D-05 identity uniqueness and tenant scope. | Identity/security product owner, security engineering, privacy/compliance. |
| **P1 — Requiredness and explicit/inferred FKs (D-02/D-03)** | Document 02 Required markers and FK lists; D-02/D-03 | Approve source-unmarked nullability field/domain wise; separately approve explicitly listed FKs and optionality. Do not infer extra FKs from relationship maps. | Affects entity validation, insert contracts, data backfill and integrity. Depends on tenant consistency and deletion policy. | Relevant domain owners and database architecture; security/privacy for identity references. |
| **P1 — Uniqueness and comparison scope (D-05)** | Document 02 Unique statements; D-05; `gender_masters.code` says “should”; `doctor_profiles.user_id` says “usually” | Approve exact global/composite scopes and case/whitespace/Unicode behavior. Keep ambiguous constraints unenforced until decided. | Affects duplicate data, login ambiguity, indexes, concurrent writes and migrations. Email identity decision is prerequisite for auth. | Product/domain owner, identity/security owner, database architecture. |
| **P1 — FK delete/update actions (D-04)** | Document 02 relationship/deletion narrative; D-04 | Approve restrictive archival as default plus relationship-specific exceptions; no CASCADE assumption. | Affects historical/clinical/financial retention and deletion API behavior. Depends on D-03 and D-11. | Domain/records owner and database architecture. |
| **P1 — Lifecycle/state and concurrency invariants (D-06/D-12)** | Backend state-transition/transaction/concurrency sections; Workflow §§18–75; D-06/D-12 | Approve state graphs and active predicates first, then select transactions, locks, optimistic versioning, idempotency and DB constraints per invariant. | Prevents duplicate bookings/bed assignments, invalid transitions, coupon overuse and duplicate financial actions. | Scheduling, IPD, clinical and finance owners; database/application architecture. |
| **P2 — Timestamp/default ownership (D-08/D-09)** | Document 02 §§2.2–2.3; approved B1/B2 boundaries; D-08/D-09 | Approve owner, UTC/update semantics and field defaults per domain; keep unspecified SQL defaults absent. | Affects ORM behavior, audit accuracy, scheduling timezone and API omitted-field semantics. | Domain and application/database architecture, operations/timekeeping. |
| **P2 — Audit/document security and retention (D-11/D-13)** | Document 02 Tables 100/102 and §§115, 120–121; Security §§44–45, 62–70; D-11/D-13 | Approve entity-type registry/authorization, append-only enforcement, redaction, retention and storage/crypto policy. Keep polymorphic columns from masquerading as FKs. | Affects privacy, orphan references, access checks, retention and external storage. Patient billing and SaaS billing retention remain separate. | Security/privacy, records/compliance and domain owners. |
| **P3 — Checks/indexes (D-06/D-07)** | Document 02 §§1/116; D-06/D-07 | Derive checks from approved lifecycle rules; approve indexes from actual query patterns and plans. | Affects data validity, query latency, write cost and concurrency guarantees. Depends on decisions above and API queries. | Domain/product query owners and database/application architecture. |
| **P3 — Organization/branch API contract** | Backend §§3, 9, 66–67; Security §§3–5, 16–19; D-04/D-05/D-10 | Approve DTO fields, roles, code scopes, lifecycle, reassignment and audit rules; implement service authorization before controllers. | Blocks tenant onboarding and every downstream branch-scoped workflow. | Platform/product owner, tenant security, hospital/company operations. |

## Billing separation check

The repository has separate `patientbilling` and `saasbilling` packages and separate database table families, including separate tax-record models. The source specifications also require separate permissions, totals, workflows and reporting. **Structural separation is implemented; workflow separation is not end-to-end verified** because neither billing service/API flow exists. Future tests must prove that patient tax/bills/payments/refunds cannot share SaaS tax/invoices/payments/coupons/refunds, and vice versa.

## Tests run in this audit

Commands run from `backend`:

| Command | Result |
|---|---|
| `mvn -o "-Dtest=HmsSaasApplicationTests,JwtAccessTokenServiceTest,JwtKeyConfigurationTest,PasswordEncoderConfigurationTest,DoctorScheduleMappingTest" test` | **28 passed**, 0 failures/errors/skips (before the new 404 test). |
| `mvn -o "-Dtest=HmsSaasApplicationTests" test` | **19 passed**, 0 failures/errors/skips, including malformed-JSON and standardized 404 regressions. |
| `mvn -o "-Dtest=DatabaseFoundationIntegrationTests" test` | **3 passed**, 0 failures/errors/skips; Hibernate validation succeeded for all mapped entities and approved parent-scoped uniqueness tests passed on disposable PostgreSQL. |
| `mvn -o test` (latest) | **36 passed**, 0 failures/errors/skips. V1–V8 applied and entity validation passed on disposable `jdbc:postgresql://localhost:54273/hms_test` (PostgreSQL 14.24). |

An initial schema-validation run exposed a confirmed type mismatch: Hibernate expected VARCHAR for Java `String` fields mapped to SQL `CHAR(3)` currency columns. Added explicit Hibernate `CHAR` JDBC typing to all eight affected currency fields; focused and full suites now pass. The first sandboxed Maven invocation could not open the existing Maven cache lock. The commands above ran after explicit escalation; no lock was removed or changed. Docker/Testcontainers worked. The persistent `localhost:5432/hms_saas` database was not accessed. No app startup was pointed to persistent credentials. No migration, Docker setting, permission, authoritative specification, or owner decision record was changed.

## P0 approval and Organization/Branch milestone update

- Added `docs/P0-Owner-Approval-Packet.md` with six owner decisions: tenant/branch scope, identity normalization, authentication/refresh lifecycle, RBAC, permission freshness, and branch access. Each item includes source evidence, recommendation, alternatives, impact/dependencies and required approvers. All responses remain pending; this is not an approval record.
- Safe source-only finding: Document 04 defines Organization/Branch endpoint paths, but not complete request/response contracts. The security requirements require server-trusted company/organization context, permission checks and branch membership; current JWT claims do not include `companyId`. The slice cannot safely expose production CRUD routes until P0 decisions and DTO/status contracts are resolved.
- Added integration behavior coverage for approved Batch 1 uniqueness: organization code uniqueness within company and branch code uniqueness within organization; duplicate within one parent rejects while identical code in another parent scope is allowed. No tenant authorization or inferred rule was added.
- Patient/Hospital Billing and Company-to-Hospital SaaS Billing remain separate; the Organization/Branch milestone adds no billing code.

## Incremental feature delivery — subscription transition policy

- Implemented the explicitly specified subscription transition graph from Master Specification §17, Backend Specification §17, Workflow Specification §1381–1391, and Security/RBAC Specification §1687. Allowed transitions: `TRIAL → ACTIVE`; `ACTIVE → PAUSED|EXPIRED|CANCELLED`; `PAUSED → ACTIVE|EXPIRED|CANCELLED`. `EXPIRED` and `CANCELLED` are terminal. The API specification requires `409 INVALID_STATE_TRANSITION`.
- `SubscriptionStateTransitionPolicy` validates transitions only. It does not mutate subscription entities, assign dates/defaults, enforce caller authorization, perform tenant checks, renew subscriptions, or trigger SaaS billing. Those parts depend on decisions/contracts recorded above.
- Unit tests cover every allowed edge and representative invalid, unknown, null, and terminal-state transitions. MockMvc coverage verifies the 409 error envelope and request-ID propagation.
- Latest full suite: `mvn -o test` from `backend` — **36 passed**, 0 failures/errors/skips; Testcontainers PostgreSQL 14.24 on disposable port 54273 applied V1–V8 and Hibernate validated entity mappings. The sandbox invocation failed to open the existing Maven cache lock; the elevated rerun succeeded. The lock was not inspected, deleted, or altered.

## Files changed during this audit

- `backend/src/main/java/com/hms/common/exception/GlobalExceptionHandler.java` — added standard 404 response for missing resources.
- `backend/src/main/java/com/hms/company/Company.java`, `backend/src/main/java/com/hms/organization/HospitalSetting.java`, `backend/src/main/java/com/hms/organization/Organization.java`, `backend/src/main/java/com/hms/subscription/Plan.java`, `backend/src/main/java/com/hms/subscription/Subscription.java`, `backend/src/main/java/com/hms/doctor/DoctorFee.java`, `backend/src/main/java/com/hms/saasbilling/SaasPayment.java`, and `backend/src/main/java/com/hms/patientbilling/PatientPayment.java` — aligned SQL `CHAR(3)` mappings.
- `backend/src/test/java/com/hms/DatabaseFoundationIntegrationTests.java` — enabled Hibernate schema validation for the disposable integration database and added behavior tests for approved organization/branch uniqueness scopes.
- `backend/src/test/java/com/hms/HmsSaasApplicationTests.java` — added malformed-JSON and missing-resource 404 regressions.
- `backend/src/main/java/com/hms/common/exception/InvalidStateTransitionException.java`, `backend/src/main/java/com/hms/subscription/SubscriptionStateTransitionPolicy.java`, and `backend/src/main/java/com/hms/common/exception/GlobalExceptionHandler.java` — explicit subscription state policy and standard 409 mapping.
- `backend/src/test/java/com/hms/subscription/SubscriptionStateTransitionPolicyTest.java` and `backend/src/test/java/com/hms/HmsSaasApplicationTests.java` — transition and error-envelope regression coverage.
- `docs/P0-Owner-Approval-Packet.md` — owner-review packet; decisions remain pending.
- `docs/Project-Remaining-Work-Audit.md` — this report.

## Next milestone

1. Obtain owner decisions for P0 tenant scope and identity/auth/RBAC contracts; record approval through the existing decision-register process.
2. Resolve the API request/response DTO, organization/branch status lifecycle, company-context claim and branch settings initialization contracts.
3. Implement the organization/branch slice only after the above approvals, including DTO, service authorization, controller, tenant-scoped repository behavior and PostgreSQL integration tests.
4. Continue patient registration and appointment flow only after tenant/branch, patient ownership, slot-state and concurrency contracts are approved.
5. Add distinct patient-billing and SaaS-billing workflows and separation tests; then expand security, E2E, performance, backup/restore and production smoke evidence.
6. Have each environment owner complete the V8 preflight. Disposable migration success is not release approval.
