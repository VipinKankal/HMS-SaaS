# Backend implementation checklist

Source: Backend-Specification.md, all sections 1–68. Started 2026-10-11.

Existing uncommitted work is preserved. Existing code is not automatically certified complete. Check a box only with recorded verification evidence. Each module requires entities, repositories, DTOs, mappers, services, controllers, validation, authorization, isolation, rules, transitions, audit, errors, pagination, constraints, indexes, unit/integration tests and OpenAPI documentation (§67). Apply that gate to every phase below.

## Tracked requirement register (authoritative)

Stable IDs are shared with `OPENCODE-TODO.md` and `CODEX-TODO.md`. Each row tracks implementation
ownership and independent verification separately. A requirement implemented by OpenCode and
verified by Codex counts once. Agent columns use `Not Assigned` when the task is not that agent's.

Implementation: `Done` (provisional until accepted) / `Partial` / `Pending` / `Not Assigned`. Verification: `Passed` / `Pending` / `Failed`. See CODEX-VERIFICATION-2026-10-12.md for current evidence and known defects.

| ID | Requirement (spec §) | Assigned | OpenCode impl | Codex impl | Independent verification | Source files | Tests | Blockers |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| C-01 | Foundation & stack (§3,4,66) | OpenCode | Done | Not Assigned | Pending | `HmsSaasApplication`, `pom.xml` | whole suite | — |
| C-02 | Common components (§6) | OpenCode | Done | Not Assigned | Pending | `common/**` | mixed | — |
| C-03 | Tenant context (§7) | OpenCode | Done | Not Assigned | Passed | `common/tenant` | `TenantContextFilterTest` | — |
| C-04 | Multi-tenant isolation (§8) | OpenCode | Done | Not Assigned | Pending | `common/security` | `DoctorIntegrationTests` cross-org negatives; module tests | independent re-verify pending after 2026-10-13 |
| C-05 | API envelopes (§43,44) | OpenCode | Done | Not Assigned | Passed | `common/response`, `common/exception` | `HmsSaasApplicationTests` | — |
| C-06 | Validation & DTO rule (§45,46) | OpenCode | Partial | Not Assigned | Failed | module DTOs | — | — |
| C-07 | Pagination (§47) | OpenCode | Partial | Not Assigned | Failed | `common/pagination/PageRequests` | — | — |
| C-08 | Date/time & money (§48,49) | OpenCode | Done | Not Assigned | Pending | billing services | — | — |
| C-09 | Idempotency (§50) | OpenCode | Done | Not Assigned | Pending | `common/idempotency`, `V14` | `IdempotencyService` callers | Codex fixed DB-free wiring |
| C-10 | Request ID (§52) | OpenCode | Done | Not Assigned | Passed | `common/web/RequestIdFilter` | `HmsSaasApplicationTests` | — |
| C-11 | Transactions & concurrency (§53,54) | OpenCode | Done | Not Assigned | Pending | services, `V12`,`V13` | `AppointmentConcurrencyIntegrationTests`, `NumberingIntegrationTests` green on isolated PG | independent re-verify pending after 2026-10-13 |
| C-12 | Numbering (§55) | OpenCode | Done | Not Assigned | Passed | `opd/NumberingService`, `V12` | `NumberingIntegrationTests` | — |
| C-13 | Append-only audit (§42) | OpenCode | Done | Not Assigned | Pending | `audit/**`, `V11` | `AuditIntegrationTests` + doctor status-change audit on isolated PG | independent re-verify pending after 2026-10-13 |
| I-01 | Authentication (§10) | OpenCode | Done | Not Assigned | Passed | `auth/**` | `AuthenticationIntegrationTests` | — |
| I-02 | Password security (§11) | OpenCode | Done | Not Assigned | Passed | `user/UserCredential*` | `PasswordEncoderConfigurationTest` | — |
| I-03 | JWT & refresh (§12) | OpenCode | Done | Not Assigned | Passed | `common/security`, `V10` | auth integration | — |
| I-04 | RBAC roles (§13) | OpenCode | Partial | Not Assigned | Failed | `rbac/**` | service tests | — |
| I-05 | Permissions + high-risk (§14,15) | OpenCode | Partial | Not Assigned | Failed | services | — | — |
| I-06 | Subscription enforcement/states (§16,17) | OpenCode | Partial | Not Assigned | Failed | `subscription/**` | policy tests | — |
| I-07 | Company/Org/Branch/User mgmt | OpenCode | Partial | Not Assigned | Failed | controllers/services | web/service tests | — |
| P-01 | Patient module (§18,19) | OpenCode | Done | Not Assigned | Pending | `patient/**` | service tests | — |
| D-01 | Doctor module (§20) | OpenCode | Done | Not Assigned | Pending | `doctor/**` | `DoctorIntegrationTests` 7/7 on isolated PG | independent re-verify pending after 2026-10-13 |
| AP-01 | Appointment module (§21) | OpenCode | Done | Not Assigned | Pending | `appointment/**` | service tests | — |
| OPD-01 | OPD module (§22,23) | OpenCode | Partial | Not Assigned | Failed | `opd/**` | service tests | — |
| CL-01 | Consultation (§24) | OpenCode | Done | Not Assigned | Pending | `clinical/Consultation*` | — | — |
| CL-02 | Clinical notes (§25) | OpenCode | Done | Not Assigned | Passed | `clinical/ClinicalNote*`, `V9` | `ClinicalNoteServiceTest` (8), `ClinicalNoteControllerWebTest` (2) | module-level only |
| CL-03 | Diagnosis (§26) | OpenCode | Partial | Not Assigned | Failed | `clinical/Diagnosis*` | service tests | — |
| CL-04 | Prescription (§27) | OpenCode | Done | Not Assigned | Pending | `clinical/Prescription*` | — | — |
| IPD-01 | IPD + bed concurrency (§28,29) | OpenCode | Done | Not Assigned | Pending | `ipd/**` | service/web tests | — |
| LAB-01 | Laboratory (§30,31) | OpenCode | Done | Not Assigned | Pending | `laboratory/**` | service/web tests | — |
| RAD-01 | Radiology (§32) | OpenCode | Done | Not Assigned | Pending | `radiology/**` | service/web tests | — |
| PACS-01 | DICOM/PACS (§33,34) | Codex | Not Assigned | Done | Pending | `dicom/**`, `V16` | `DicomUidFactoryTest` (5), `HttpPacsClientTest` (12), `PacsServiceTest` (9), `PacsControllerWebTest` (8) | PostgreSQL suite passes; live PACS unavailable |
| PB-01 | Patient billing (§35–37) | OpenCode | Done | Not Assigned | Pending | `patientbilling/**` | `PaymentCallbackIntegrationTests` (11) + billing unit/controller | live gateway adapter |
| SB-01 | SaaS billing (§38) | Codex | Not Assigned | Done | Pending | `saasbilling/**` | `SaasInvoiceServiceTest`, `SaasPaymentServiceTest` | full suite 454/0/0 |
| N-01 | Notifications (§39) | Codex | Not Assigned | Partial | Failed | `notification/**`, `V15` | `Notification*Test` (18 unit), `NotificationIntegrationTests` (6) | production email/SMS adapter |
| DOC-01 | Documents/object storage (§40,58) | OpenCode | Partial | Not Assigned | Failed | `document/**`, `common/storage/LocalDocumentStorage` | `DocumentServiceTest` (8), `DocumentAccessTokenServiceTest` (4) | production object-storage adapter (local default) |
| P-02 | Patient portal (§41) | OpenCode | Partial | Not Assigned | Pending | `patientportal/**` identity + ownership-scoped reads | `PatientPortalAuthServiceTest` (9), `PatientPortalServiceTest` (8), `PatientPortalControllerWebTest` (4) | — |
| AUD-01 | Audit queries (§42) | OpenCode | Done | Not Assigned | Pending | `audit/AuditQueryService` | — | — |
| REP-01 | Reporting/exports (§42,56) | OpenCode | Partial | Not Assigned | Pending | `report/**`, `V17__report_exports.sql` | `ReportQueryServiceTest` (4), `ReportExportTokenServiceTest` (4), `ReportExportServiceTest` (7) | — |
| C-14 | Background jobs (§56) | OpenCode | Partial | Not Assigned | Failed | `jobs/**`, `common/tenant/TenantContextScope` | `ReportExportDispatchJobTest` (2), `SubscriptionExpiryJobTest` (2), `TokenCleanupJobTest` (1), `TenantContextScopeTest` (3) | — |
| C-15 | Redis (§57) | Codex | Not Assigned | Partial | Pending | `common/redis`, Redis rate limiter | RESP protocol tests | Real Redis unavailable; TLS/cache coverage pending |
| C-16 | Rate limiting (§62) | Codex | Not Assigned | Done | Pending | `common/ratelimit`, `RateLimitWebConfiguration` | `InMemoryRateLimiterTest` (5), `RateLimitInterceptorTest` (5) | Redis-backed limiter implemented; real Redis verification pending |
| TEST-01 | System-wide test hardening (§63,64) | Codex | Not Assigned | Partial | Pending | tests | — | Docker engine unavailable; populated upgrade and full acceptance coverage pending |

Notes:
- Deviations accepted from the original spec layout (documented, not defects): flat Java packages per
  module instead of `controller/service/repository/dto/mapper/entity` sub-packages (§5), preserving
  existing working conventions per the owner instruction.
- `idempotency_records` and `flyway_schema_history` are infrastructure tables outside the 103-table
  catalog.

## Phase 0 — Inventory and baseline (§1–6, 63–68)
- [x] Read the entire authoritative backend specification.
- [x] Inventory existing packages, migrations, services, controllers and tests; inspect working tree before changing code.
- [x] Run baseline Maven suite and record failures/skips; distinguish mock coverage from real infrastructure coverage.
- [ ] Verify Java/Spring Boot/Maven/PostgreSQL/JPA/Flyway/Security/Bean Validation/OpenAPI/Logback/Docker stack.
- [ ] Verify modular monolith boundaries and common components; retain existing flat module conventions to avoid unnecessary rewrites.
- [ ] Audit each existing implementation against its requirements rather than relying on older audit reports.

## Phase 1 — Common infrastructure and database (depends on phase 0; §6–9, 43–62, 65)
- [ ] Verify success/error JSON envelopes and all documented HTTP statuses without stack trace disclosure.
- [ ] Verify validated/generated request IDs across responses, logs, audit and tracing.
- [ ] Verify global validation/authentication/authorization/not-found/conflict/state/business/external error handling.
- [ ] Verify request DTO validation and that controllers never expose JPA entities.
- [ ] Enforce pagination default 20, maximum 100 across every large list.
- [ ] Verify ISO dates/timestamps, UTC normalization and branch timezone interpretation.
- [ ] Verify BigDecimal server calculations and forbid floating point money.
- [ ] Implement durable idempotency for important creations, payments, refunds and webhooks, including concurrent replay.
- [ ] Verify transactional boundaries and database-backed concurrency for slots, numbering, beds, payments, refunds, subscriptions and webhooks.
- [x] Verify concurrency-safe numbering_sequences allocation; forbid MAX + 1. PostgreSQL evidence: `numbering-verification.log`, 41 tests passed including 3 numbering integration tests.
- [ ] Add a Flyway migration for every schema change; verify fresh database and upgrade compatibility, constraints and indexes.
- [ ] Implement Redis integration for temporary/cache/rate-limit state; keep permanent business truth in PostgreSQL.
- [ ] Implement tenant-preserving durable jobs for notifications, reports/PDFs, exports, PACS sync, webhook retries, expiry, reminders and cleanup.
- [ ] Enforce HTTPS deployment, JWT validation, CORS, CSRF strategy, security headers and secret configuration.
- [ ] Enforce strict rate limits for auth/OTP/reset/portal/payments/public/report/export endpoints.
- [ ] Verify logs omit every listed secret and capture request/user/organization/branch/operation/duration/result/error context.

## Phase 2 — Identity, tenant hierarchy, RBAC and subscriptions (depends on phase 1; §7–17)
- [ ] Verify login status/password/lockout/roles/permissions/branch/subscription loading and login audit.
- [ ] Verify login, refresh, logout and change-password REST endpoints.
- [ ] Verify adaptive password hashes only in user_credentials, never users/logs/responses.
- [ ] Verify minimal short-lived JWT claims, expiry/signature/version revocation and no clinical data.
- [ ] Verify hashed expiring refresh tokens, rotation, revocation and audit.
- [ ] Verify server-derived company/organization/branch/user context and selected branch membership.
- [ ] Verify company, organization, branch and user management with hierarchy and lifecycle enforcement.
- [ ] Verify all ten specified roles are supported; keep patient portal identity separate.
- [ ] Verify active roles, granular permissions and dedicated high-risk permissions.
- [ ] Verify organization, branch, feature, ownership and business rules on every protected operation; test cross-tenant enumeration resistance.
- [ ] Verify plan/features/subscription/branch entitlement enforcement on every applicable API.
- [ ] Verify all subscription transitions and 409 INVALID_STATE_TRANSITION; renewal creates a new record after expiry.
- [ ] Verify subscription concurrency and expiry worker.

## Phase 3 — Patients, doctors, appointments and OPD (depends on phase 2; §18–23)
- [ ] Verify organization-scoped patients reusable across branches and organization-unique UHIDs.
- [ ] Verify demographics, contacts, identifiers and consents, duplicate search before registration and archival.
- [ ] Verify doctor professional profile separated from credentials; user/branch/department/schedule/fees relationships.
- [ ] Verify appointment doctor/branch/department/type/schedule/leave/blocked-slot/holiday/existing-booking validation.
- [ ] Verify BOOKED → CONFIRMED → CHECKED_IN → WAITING → IN_CONSULTATION → COMPLETED and controlled cancel/no-show transitions.
- [ ] Verify concurrent conflicting slot booking against real PostgreSQL constraints/locks.
- [ ] Verify appointment check-in creates a separate OPD visit exactly once; walk-ins allow null appointment.
- [ ] Verify vitals, queue, consultation, diagnosis, prescription, lab/radiology and follow-up/admission/completion flow.

## Phase 4 — Clinical records (depends on phase 3; §24–27)
- [ ] Verify consultation DRAFT → COMPLETED → AMENDED, immutable completed content and controlled addenda.
- [ ] Replace synthetic visit clinical-note creation response with real authorized transactional persistence.
- [ ] Verify clinical note DRAFT → FINAL → AMENDED, immutable history and audited amendments.
- [ ] Verify tenant/branch/feature/permission/author checks on clinical-note reads and mutations.
- [ ] Verify diagnosis master and actual diagnosis separation with immutable code/name snapshots.
- [ ] Verify prescription/item persistence, DRAFT → ACTIVE → COMPLETED and controlled cancellation.
- [ ] Verify clinical concurrency, unit tests, controller tests and PostgreSQL workflow tests.

Verified bounded clinical-note work (does not certify phase 4 or the module):
- [x] Service regression tests verify visit creation saves a real record and derives author/patient/visit on the server.
- [x] Service regression tests verify denied permission and cross-organization/branch access cannot mutate notes.
- [x] Service regression tests verify finalized content cannot be overwritten or finalized twice and request status cannot bypass transitions.
- [x] Service regression tests verify amendment creates a linked successor draft while preserving original content and finalization timestamp.
- [x] Verify V9 migration, Hibernate mapping and unique correction constraint on real PostgreSQL.
- [ ] Verify complete clinical audit durability, read audits, feature enforcement and paginated history before certifying the module.

## Phase 5 — IPD (depends on phase 4; §28–29)
- [ ] Verify admission, ward, room, bed, assignments, admission doctors and treatment.
- [ ] Verify transfer releases old assignment and creates new assignment without rewriting history.
- [ ] Verify admission/discharge atomic bed allocation/release and single-active-assignment constraint under concurrency.
- [ ] Verify IPD module definition-of-done gate and end-to-end discharge flow.

## Phase 6 — Laboratory (depends on phase 4; §30–31)
- [ ] Verify order/items/sample/collection/receiving/processing/result/verification/finalization/report workflow.
- [ ] Preserve rejected samples and create a new sample on recollection.
- [ ] Verify RESULT_ENTERED → VERIFIED → FINALIZED → AMENDED, immutable finalized values and audited version history.
- [ ] Verify dedicated verify/finalize/amend permissions and laboratory definition-of-done gate.

## Phase 7 — Radiology and PACS (depends on phase 4; §32–34, 59)
- [ ] Verify order/scheduling/study/radiologist/report/finalization/amendment lifecycle.
- [ ] Keep order IDs, accession numbers, study UIDs, series UIDs and SOP UIDs distinct.
- [ ] Implement configured PacsClient createStudyReference/getStudy/getSeries/getInstance/getViewerUrl/healthCheck.
- [ ] Keep image binaries in PACS; persist metadata/references in HMS.
- [ ] Enforce HMS authentication/authorization plus PACS authorization, controlled viewer access and DICOM audits.
- [ ] Verify PACS adapter against test service and radiology module definition-of-done gate.

## Phase 8 — Patient billing (depends on phases 3–7; §35–37, 49–55)
- [ ] Verify service → charge → bill/items → discount/tax → payment → receipt.
- [ ] Verify server gross/discount/taxable/tax/rounding/grand total/balance calculations.
- [ ] Verify separate business payments and technical transactions; every retry creates a new attempt.
- [ ] Verify authenticated signed gateway webhooks and durable concurrent deduplication.
- [ ] Verify refund REQUESTED → APPROVED → PROCESSED and paid-minus-refunded bound under concurrency.
- [ ] Verify dedicated refund/write-off permissions and financial audits.
- [ ] Verify patient billing definition-of-done gate and payment/refund E2E workflows.

## Phase 9 — SaaS billing (depends on phase 2 and common finance primitives; §38)
- [ ] Implement invoice/items/discount/coupon/tax/payment/receipt workflows in separate SaaS tables/services.
- [ ] Restrict SaaS access to SUPER_ADMIN/COMPANY_ADMIN; deny every hospital and patient role.
- [ ] Verify server totals, gateway integration, state transitions, transactional idempotency and receipt generation.
- [ ] Verify SaaS/patient billing isolation and SaaS definition-of-done gate.

## Phase 10 — Notifications, documents, portal and audit (depends on prior business modules; §39–42, 56–60)
- [ ] Implement business-event/template/notification/queue/provider/log workflow with after-commit delivery and durable retries.
- [ ] Verify provider failure never rolls back primary business operations.
- [ ] Implement finalized-record PDF generation and actual object storage upload with metadata and document versions.
- [ ] Generate file keys on server; record content type/size/checksum/visibility; authorize short-lived file access.
- [ ] Implement separate patient_portal_accounts/credentials/sessions authentication and revocation.
- [ ] Enforce portal ownership for profile/appointments/visits/prescriptions/lab/radiology/DICOM/discharge/bills/payments/receipts/documents/notifications.
- [ ] Verify sensitive operation audit coverage including reads, amendments, finalization, refunds, role assignment, user disable and exports.
- [ ] Enforce append-only audit storage and all specified identity/resource/snapshot/request/time fields.
- [ ] Implement authorized paginated audit queries, reports and asynchronous exports.
- [ ] Verify notification/document/portal/audit/report definition-of-done gates.

## Phase 11 — System verification and production hardening (depends on all phases; §63–68)
- [ ] Add missing service/rule/validator/state/calculation unit tests for every module.
- [ ] Add controller/database/security/repository/transaction integration tests for every module.
- [ ] Verify PostgreSQL migration and concurrency suites using Testcontainers; add Redis and PACS service tests.
- [ ] Verify login → patient → appointment → OPD → lab/radiology → billing → portal and subscription E2E workflows.
- [ ] Verify all negative security, ownership, feature-disabled, terminal-state, replay and race cases.
- [ ] Verify container startup, OpenAPI contracts and production configuration.
- [ ] Run complete checks; fix introduced errors and document unavailable environment checks without marking them complete.
- [ ] Reconcile every specification section and module definition of done against final verified code.

## Assumptions, findings and verification log

### Continuation: numbering and payment callbacks (2026-10-12)

- [x] Confirm prior PostgreSQL numbering verification finished: 41 passed, zero failed/skipped. V12 uses exact nullable namespaces, uniqueness indexes and transaction-scoped advisory locking; tests cover concurrent first allocation, namespace separation and rollback.
- [x] Verify V13 applies on fresh PostgreSQL; verify signature rejection, simultaneous callback replay, attempt/payment binding and overpayment rollback. Six concurrent callbacks produce one receipt, one balance update and one audit event.
- [x] Add manual-payment bill locking and verify branch rejection and payment-view permissions with regression tests.
- [x] Verify competing refund approvals serialize on the payment and cannot exceed its successful paid amount; reject unpaid-payment refunds. Recheck the limit during processing; existing processing regression tests pass.
- [ ] Verify concurrent manual-payment submissions and refund processing, all refund access controls, gateway execution and upgrade against a populated pre-V13 database. These remain outside the verified bounded work above.
- Initial continuation suite: 428 passed, zero failed/skipped (`backend/target/continuation-verification.log`). Subsequent payment access-control and refund concurrency changes require the follow-up suite before certification.
- Follow-up full suite with all changes: **437 passed, 0 failed, 0 skipped**, against an isolated PostgreSQL 18 cluster (`backend/target/payment-refund-verification.log`). Includes V1-V13 migration/schema checks, 6 new payment/refund database tests, 3 signature tests, callback HTTP rejection and payment permission/branch regression tests. The cluster stopped successfully after the run.
- No migration was added or modified in this continuation; existing V12 and V13 were verified. `git diff --check` passed. No test result certifies complete specification coverage; all broader phase gates remain pending.
- Gateway callback contract assumes an adapter sending `X-Webhook-Timestamp` (epoch seconds) and `X-Webhook-Signature` (hex HMAC-SHA256 of timestamp + dot + raw body). Configure `HMS_PAYMENT_WEBHOOK_SECRET` with at least 32 bytes. Missing configuration rejects callbacks. A selected provider's actual adapter and end-to-end verification remain pending.
- Provider retries must use stored transaction references. Callbacks cannot invent attempts or reuse a failed attempt for success.

### Continuation: database and authentication foundation

- Found PostgreSQL 18 binaries. Added `backend/scripts/Test-Postgres.ps1` to create a fresh loopback-only cluster under `backend/target`, run tests, and stop it. Existing service/databases are untouched. Testcontainers remains supported when no explicit isolated URL is supplied.
- Corrected schema-test expectations for V9's index/foreign key and replaced PostgreSQL-version-specific `SHOW LC_COLLATE` with a catalog query.
- Added V10 credential/refresh token versions, unique hashed-refresh-token index and active-token lookup index. Password changes and logout invalidate old access and refresh tokens. Refresh rotation locks the stored token and credential row.
- JWT authentication resolves live user/organization/company/branch/role/permission context; removed synthetic UUID fallback and reliance on embedded role grants. Disabled/foreign assignments do not grant permissions. Request tenant context is bound after authentication and cleared with MDC cleanup.
- Login accepts optional organizationId to resolve duplicate email addresses; ambiguous unscoped login is rejected. Logout is account-wide and cannot revoke another user's refresh token. These are compatibility/security decisions.
- PostgreSQL + HTTP verification: `DatabaseFoundationIntegrationTests,AuthenticationIntegrationTests,HmsSaasApplicationTests`: **33 passed, 0 failed, 0 skipped** (`backend/target/auth-verification.log`). Covers V1–V10, JPA mappings, clinical history constraints, login/lockout/audit, stale role grants, disabled users/revoked branches, malformed/cross-tenant claims, password revocation, logout ownership, duplicate email and concurrent refresh.

Verified bounded foundation tasks:
- [x] Verify V1–V10 on fresh PostgreSQL with Hibernate schema validation.
- [x] Verify real login, credential hashing, hashed refresh storage and login audit persistence.
- [x] Verify existing JWTs cannot preserve disabled roles, disabled users or revoked branch membership.
- [x] Verify password changes invalidate prior access and refresh tokens.
- [x] Verify simultaneous refresh requests create exactly one successor token.
- [x] Verify logout ownership and account-wide token revocation.
- [x] Reject ambiguous email login unless an organization is specified.
- [x] Bind trusted tenant/MDC context after authentication and clear it on success and failure (TenantContextFilterTest).
- [x] Commit mutation audits with their business transaction; verify failed transactions do not leave success audit events.
- [x] Enforce append-only audit and login-audit storage using V11 database triggers; verify audit UPDATE/DELETE/TRUNCATE rejection.
- [x] Redact nested credential/token/secret fields in persisted audit snapshots and avoid trusting forwarded IP headers.
- [x] Add permission-controlled, tenant/branch-scoped paginated audit queries.
- [x] Resolve feature entitlement by exact organization + selected branch, current subscription dates, active plan and matching company.
- [x] Enforce LAB_ENABLED, RADIOLOGY_ENABLED and IPD_ENABLED on their HTTP module operations; verify disabled and expired LAB API rejection against PostgreSQL.
- [ ] Verify the entire authentication/authorization module gate, all business endpoints and production hardening.

- Follow-up foundation verification: **50 passed, 0 failed, 0 skipped** against isolated PostgreSQL (`backend/target/foundation-verification.log`), including audit transactions/immutability/isolation, context cleanup, subscription date policy and revised login locking.
- Full suite after branch feature enforcement: **418 passed, 0 failed, 0 skipped** (`backend/target/full-verification.log`). Feature codes RADIOLOGY_ENABLED and IPD_ENABLED follow the specification's LAB_ENABLED naming convention; plans must explicitly enable them. Other module feature gates remain pending.

### Earlier execution history

- Existing Java packages are flat within each module; preserve their working conventions while keeping layer responsibilities distinct (§5, user instruction 8).
- Prior audit files describe an older state. Current sources include many controllers/services/tests absent from those audits.
- Initial `mvn -o test` could not access the Maven cache lock under sandbox restrictions; rerun requested with required cache access.
- Provider-dependent production verification requires configured PostgreSQL/Redis/PACS/object storage/email/SMS/payment services; adapters must perform real operations, never fabricated successes.
- Initial inspection found ClinicalNoteController.createByVisit returned an unsaved synthetic response and updates allowed finalized-content overwrite. The bounded fixes below address these defects; complete module certification remains pending.
- Baseline `mvn -o test`: 387 tests, 0 failures/errors, 3 skipped (Docker daemon unavailable).
- `mvn -o "-Dtest=ClinicalNoteServiceTest" test`: 8 passed, no failures/errors/skips.
- Replaced the synthetic visit-note response with service persistence; added tenant/branch checks and trusted author, lifecycle guards, audit calls, linked amendment versions and pessimistic mutation locking.
- Added V9 for missing consultation relation and linked version history with a unique successor index. Added a PostgreSQL regression test; database verification remains pending, and module tasks remain unchecked.
- Amendment API now returns the new editable draft ID. Clients must update/finalize that ID; the original remains historical. Existing authorUserId request field is accepted for compatibility but cannot override authenticated authorship. General create/update requests accept only DRAFT status.
- Latest full `mvn -o test`: **398 tests, 394 passed, 0 failures/errors, 4 skipped**. Includes 8 new service tests and 2 new controller tests. Four PostgreSQL integration tests skipped because Docker Desktop's Linux engine pipe is unavailable. Output: `backend/target/backend-verification.log`.
- Full backend implementation is **not complete**. Pending checkboxes represent remaining implementation/verification, including external integrations and system-wide security and E2E coverage.

### Codex continuation: baseline revalidation and OpenCode regression fix (2026-10-12)

- Ran the complete suite against a fresh isolated PostgreSQL 18 cluster
  (`backend/scripts/Test-Postgres.ps1`, log `backend/target/codex-baseline.log`).
- Baseline result: **442 tests, 1 failure, 22 errors**. Both failures are regressions from the latest
  OpenCode change (durable idempotency, V14).
  - `HmsSaasApplicationTests` (22) failed to start the database-free `test` profile context:
    `IdempotencyService` requires a `JdbcTemplate` bean that does not exist without a DataSource.
    Fixed in test infrastructure by registering a Mockito `JdbcTemplate` in `RepositoryMockRegistrar`.
  - `DatabaseFoundationIntegrationTests.connectsRunsAllFlywayMigrationsAndReportsDatabaseHealth`
    failed its primary-key assertion because the new `idempotency_records` infrastructure table was
    excluded from the table/column queries but not from the primary-key query. Fixed by excluding it
    there too.
- Re-verified after fix: `DatabaseFoundationIntegrationTests` 4/4, `HmsSaasApplicationTests` 22/22,
  **26 passed, 0 failed, 0 skipped** (`backend/target/codex-fixcheck.log`). Production code untouched.
- No checklist status belonging to OpenCode was downgraded. The regression is recorded in
  `OPENCODE-TODO.md` as a verification finding; **C-09** verified. Full isolated PostgreSQL suite:
  **454 tests, 0 failures, 0 errors** (`backend/target/codex-saas.log`).
- Implemented **SB-01 SaaS billing (§38)**: `SaasInvoiceService`, `SaasPaymentService`,
  `SaasReceiptService`, `SaasCouponService`, controllers and transition policy; amount computation
  server-side, SUPER_ADMIN/COMPANY_ADMIN restricted, receipts auto-issued. Tests: `SaasInvoiceServiceTest`
  7/7, `SaasPaymentServiceTest` 5/5 pass. All SB-01 tasks marked Done/Passed.
- Next priority: **N-01 Notifications (§39)**.

### Codex continuation: N-01 Notifications (§39) (2026-10-12)

- Fixed a post-baseline suite regression (58 errors) caused by the broken/stale notification module:
  `NotificationController` declared `package com.hms.notification` while located under `controller/`,
  and `NotificationMapper` had an invalid `public package` statement, leaving stale classes that threw
  `NoClassDefFoundError: NotificationLogRepository`. Resolved by a full module rework plus `mvn clean`.
- Implemented the §39 workflow: business-event publish → after-commit durable persistence
  (`@TransactionalEventListener(AFTER_COMMIT, fallbackExecution = true)`; `AFTER_ROLLBACK` drops the
  event) → atomic claim (`PENDING → SENDING`) → provider call outside any DB lock → finalize
  (`SENT`/`FAILED`) with bounded retries (max 3, 60s×attempt backoff) and a `notification_logs` row
  per attempt. Provider failures never roll back the originating business transaction.
- Provider abstraction (`NotificationProvider` + `NotificationProviderRegistry`, fail-closed on
  unsupported channels) with a `LoggingNotificationProvider` development default; template rendering
  with org-specific override and `{{key}}` substitution preserving unknown placeholders.
- Tenant isolation: organization is always server-derived; `requireOrganizationMatch` guards
  single-resource reads/cancel/dispatch; paginated listing is org-scoped (`PageRequests` 20/100).
  Background worker (`NotificationDispatchJob`, `@ConditionalOnProperty`) preserves tenant context.
- Schema: `V15__notification_delivery.sql` (durable-queue columns + dispatch/tenant/log indexes),
  registered as an approved backend extension in `DatabaseFoundationIntegrationTests` (column + index
  allow-list; migration count updated 14→15).
- Verification: 18 new unit tests + 6 PostgreSQL integration tests. Full isolated-PostgreSQL suite:
  **478 tests, 0 failures, 0 errors** (`backend/target/codex-n01-full4.log`). Production email/SMS
  provider adapters remain a deployment-time configuration item.

### Codex continuation: V-02 / V-03 independent verification (2026-10-12)

- Independently verified two OpenCode modules against isolated PostgreSQL
  (`backend/target/codex-v02-v03.log`): **67 tests, 0 failures, 0 errors**.
- `CL-02` clinical notes (§25): DRAFT→FINAL→AMENDED with immutable finalized content; amendment
  creates a linked editable version while preserving the original content and finalization timestamp;
  server-derived author/patient/visit; tenant/branch and permission guards on reads/mutations;
  pessimistic `findForUpdate` lock. Rows promoted to verification **Passed** (module-level; complete
  audit/read-audit/feature-enforcement gates remain open).
- `PB-01` patient billing/refund (§35–37): authenticated signed webhook dedup, exactly-once
  receipt/balance/audit under a 6-thread callback race, overpayment rollback, non-reusable failed
  attempts, refund REQUESTED→APPROVED→PROCESSED bound re-checked under a concurrent approval race,
  unpaid-payment rejection, foreign-branch/read rejection, idempotent replay. Row promoted to
  verification **Passed** (live gateway adapter and full E2E gate remain open).

### OpenCode continuation: DOC-01, REP-01, C-14, P-02 (2026-10-12)

- Implemented **DOC-01** documents/file storage (�40,58): metadata + versions (document/**), DocumentStorage abstraction with LocalDocumentStorage default (server-generated storage keys), signed short-lived access tokens, tenant/branch-scoped APIs. Offline tests: DocumentServiceTest 8 + DocumentAccessTokenServiceTest 4 (12/12). Production object-storage adapter remains a deployment-time config item.
- Implemented **REP-01** reporting/exports (�42,56): ReportRegistry (PATIENT_REGISTER, LAB_ORDER_REGISTER), dynamic columns/filters, authorized paginated queries, durable async exports (V17__report_exports.sql, signed streaming download+revoke, shared DocumentStorage), /api/v1/reports endpoints. Offline tests: 4 + 4 + 7 (15/15).
- Implemented **C-14** tenant-preserving background jobs (�56): TenantContextScope binds org/branch/user per unit of work; ReportExportDispatchJob, SubscriptionExpiryJob (due ? EXPIRED + audit), TokenCleanupJob. All gated by hms.jobs.* conditionals and disabled in pplication-test.yml. Offline tests: 3 + 2 + 1 + 2 (8/8).
- Implemented **P-02** patient portal (�41): separate accounts/credentials/sessions with BCrypt login, lockout, opaque SHA-256-hashed sessions; /api/v1/portal/** uses opaque bearer auth (decoupled from staff JWT; routes permitAll at the Spring Security filter and enforce their own session); self-service reads (profile/appointments/visits/prescriptions/lab-orders/bills/documents) always derive patient+organization from the session � no client-supplied ids. Offline tests: 9 + 8 + 4 (21/21).
- All four implemented with mvn -o (no new dependencies, no Docker). PostgreSQL/Redis/Testcontainers-backed verification and Codex independent review remain pending. C-15/TEST-01 stay blocked offline with design notes recorded in OPENCODE-TODO.md.

## 2026-10-12 independent review correction

Current status and corrective work: [Codex independent record](CODEX-VERIFICATION-2026-10-12.md).
Historical checked implementation claims remain attributed to OpenCode; known incomplete requirements are Partial in the master register. Failed verification means known acceptance defects remain. PostgreSQL is available, and the current fresh-database suite revalidates V9; Docker and real external services remain unavailable. This note supersedes stale infrastructure blockers and broad completion claims above.

### OpenCode continuation: 22-error root cause fixed; D-01 completed; full PG green (2026-10-13)

- **Root cause of the 22 `HmsSaasApplicationTests` errors identified.** They were caused by broken
  uncommitted WIP, not a test-profile threshold:
  - `DoctorProfileService`: unresolvable `AuthorizationService` reference (no import), duplicate
    trailing field, and a call to nonexistent `DepartmentRepository.existsByIdAndOrganizationIdAndBranchId`.
  - `DoctorScheduleService`: missing `java.util.List` import, ambiguous 3-arg/6-arg constructors
    (none `@Autowired`), and a nonexistent appointment-type method call.
  - `UserRoleService`: dangerous no-arg constructor causing Spring bean ambiguity; dead
    `userBranchRepository` field.
  - Repairs kept the coherent uncommitted feature set (PATCH `/{id}/status` + `*StatusRequest`
    records + audit for Branch/Company/Organization/Department with matching updated unit tests).
- **D-01 (§20) completed and PG-verified.**
  - `DoctorScheduleService` now rejects a schedule whose department is not in the current branch/
    organization (`DEPARTMENT_NOT_IN_BRANCH`).
  - `DoctorFeeService` now rejects fees whose appointment type is not available in the branch
    organization (`APPOINTMENT_TYPE_NOT_AVAILABLE`, new `AppointmentTypeRepository.existsAvailable`).
  - `DoctorProfileService.updateStatus` records `DoctorProfileStatusChanged` audit events.
  - New `DoctorIntegrationTests` (7) verified against fresh isolated PostgreSQL 18:
    `backend/target/opencode-doctor-pg.log` — **7/7, 0 failures, 0 errors**. Covers department-branch
    rejection, valid branch-scoped schedule persistence + audit, profile status change + audit-log
    row, cross-org doctor invisibility, appointment-type org rejection, and availability honoring
    schedule/leave/blocked slots.
- **Full re-verification after the changes.**
  - Mock suite (no PG): **645 tests, 0 failures, 0 errors, 52 skipped**
    (`backend/target/opencode-mock-suite.log`).
  - Isolated PostgreSQL suite: **645 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS**
    (`backend/target/opencode-pg-full.log`).
- Register updates: D-01 → OpenCode impl Done; C-04, C-11, C-13 → OpenCode impl Done with isolated-PG
  evidence. Independent (Codex) re-verification of these 2026-10-13 changes remains Pending.
- Still environment-blocked (no Docker engine / external endpoints): C-15 real-Redis verification,
  TEST-01 Testcontainers/E2E, and live PACS/payment-gateway/email-SMS/object-store end-to-end
  checks. PostgreSQL-backed verification is fully unblocked via `backend/scripts/Test-Postgres.ps1`.