# HMS SaaS Work Roadmap V1.0

This roadmap converts the master architecture and verification plan into
dependency-aware implementation batches. Existing working code, approved
workflows, PostgreSQL data, applied Flyway migrations, GitHub configuration and
user changes must be preserved.

## Working rules

- Inspect first; change only confirmed defects or missing contract coverage.
- Backend authorization, tenant isolation and branch isolation remain authoritative.
- No production route may depend on demo records, local authorization or a demo API.
- Every mutation must validate, prevent duplicate submission, handle failures and
  refresh from the real API after success.
- Database tests use only an explicitly isolated PostgreSQL database.
- Never weaken an assertion, disable a failing test or invent an endpoint to make
  a phase pass.
- Each batch ends with an evidence report before the next dependent batch starts.

## Priority and phase gates

| Priority | Phase | Workstream | Gate before moving on |
| --- | --- | --- | --- |
| P0 | 00 | Repository discovery and baseline | Inventory, status classification and blockers recorded |
| P0 | 01 | Architecture and boundaries | Shared-platform/HMS boundaries and role scopes verified |
| P0 | 02 | Database and Flyway | Isolated migration/JPA/schema comparison completed |
| P0 | 03 | Authentication and RBAC | JWT, session, 401/403, tenant and branch negative tests pass |
| P0 | 04 | Shared platform contracts | API client, organization, product, subscription, audit and notification contracts verified |
| P1 | 05 | Super Admin | Hospitals, branches, subscriptions and notifications contract-aligned |
| P1 | 06 | Hospital Owner | Organization, branch request, subscription, notification and admin workflows aligned |
| P1 | 07 | Hospital Admin | Assigned-branch staff, pending action, audit and notification workflows aligned |
| P1 | 08 | Receptionist | Patient, appointment, queue, billing and IPD persistence/security verified |
| P1 | 09 | Doctor | Consultation, prescription and clinical access workflows verified |
| P1 | 10 | Laboratory and Radiology | Active routes use verified APIs and release/QC gates are enforced |
| P1 | 11 | Billing and subscriptions | Financial calculations, lifecycle and entitlements verified |
| P1 | 12 | Notifications, audit and reporting | Event persistence, recipient scope, read/clear and audit evidence verified |
| P2 | 13 | Shared frontend controls | Inputs, forms, tables and action buttons satisfy the UI contract checklist |
| P2 | 14 | API contract alignment | Screen-to-API matrix has no unresolved critical mismatch |
| P2 | 15 | Full testing and security | Regression, isolation, API and browser evidence collected |
| P3 | 16 | Performance and reliability | Measured baselines and failure/race-condition results recorded |
| P3 | 17 | Production readiness | Configuration, secrets, monitoring, backup, recovery and deployment reviewed |
| P3 | 18 | Final handoff | Final report approved; GitHub work happens last and separately |

## Work progress and status

Last reviewed: 2026-11-11

Status values are evidence-based: `Not started`, `In progress`, `Partial`,
`Blocked`, `Verified` or `Complete`. A phase cannot become `Verified` from a
build result alone; its required security, persistence and regression evidence
must also be recorded.

| Phase | Workstream | Status | Current progress | Remaining gate/blocker |
| --- | --- | --- | --- | --- |
| 00 | Repository discovery and baseline | Partial | Static route/API/controller matching and Super Admin matrix completed; hospital edit DTO mismatch fixed with focused regression evidence in [Mutation Findings](./HMS-SaaS-Phase00-SuperAdmin-Mutation-Findings.md) | Permission, persistence and complete semantic data-model matching are still pending |
| 01 | Architecture and boundaries | Not started | Master architecture and role-scope rules documented | Actual repository boundary comparison pending |
| 02 | Database and Flyway | Not started | No database or migration changes made | Isolated PostgreSQL schema/migration verification pending |
| 03 | Authentication and RBAC | In progress | Hospital Admin direct callers, Owner adapter, and Doctor/Laboratory/Radiology/Receptionist role API clients now use shared session managers; unsupported onboarding/replacement remains fail-closed; frontend regression suite is clean; evidence is recorded in [Phase 03 Onboarding Blocker](./HMS-SaaS-Phase03-Onboarding-Blocker.md) | Approved onboarding backend contract, JWT expiry/401/403, tenant/branch negative tests and real API verification pending |
| 04 | Shared platform contracts | Partial | Shared API client, organization, subscription and notification slices aligned | Product, entitlement, audit and standard-error coverage pending |
| 05 | Super Admin | In progress | Hospital/branch details, deletion, onboarding, subscription, notification, catalog, dashboard, branch setup and system-health loading/error/retry contracts aligned with focused/full frontend regressions | Remaining permission/persistence matrix and real API/browser evidence pending |
| 06 | Hospital Owner | Partial | Owner API adapter now uses route-aware shared `apiFetch`; unsupported emergency replacement mutations are fail-closed; Owner service regression tests pass | Organization, branch, subscription and approved admin workflow contract audit pending |
| 07 | Hospital Admin | Blocked | Existing workflows preserved; unsupported invitation/replacement receiver is fail-closed and the endpoint mismatch is documented | Backend contract decision required before re-enabling onboarding |
| 08 | Receptionist | Not started | No phase evidence recorded in this roadmap | Patient, appointment, billing and IPD verification pending |
| 09 | Doctor | Not started | No phase evidence recorded in this roadmap | Clinical authorization and persistence verification pending |
| 10 | Laboratory and Radiology | Not started | No phase evidence recorded in this roadmap | Real API/provider contract verification pending |
| 11 | Billing and subscriptions | Partial | Subscription plan/add-on payloads, backend response handling, failed-save behavior and numeric/custom-duration validation aligned with known backend fields | Full pricing, billing, lifecycle and financial integrity audit pending |
| 12 | Notifications, audit and reporting | Partial | Super Admin notification API behavior and focused tests aligned | Cross-role recipient, deduplication and audit-chain evidence pending |
| 13 | Shared frontend controls | In progress | ESLint errors are zero; build passes; import-order warnings cleaned | Remaining unused-code warnings and full input/table/action matrix pending |
| 14 | API contract alignment | In progress | Several Super Admin contracts have focused regression coverage | Complete screen-to-API matrix pending |
| 15 | Full testing and security | Partial | Frontend Node/Vitest tests, ESLint and production build pass; backend compile passes and unit tests execute, while PostgreSQL/Testcontainers cases are blocked by unavailable Docker | Docker/Testcontainers or explicit loopback `hms_test`, isolated backend/security runs, JWT/RBAC negative cases, persistence checks and browser E2E pending |
| 16 | Performance and reliability | Not started | No performance baseline recorded | Measurements and race-condition tests pending |
| 17 | Production readiness | Not started | No deployment or recovery claim made | Configuration, secrets, monitoring, backup and recovery review pending |
| 18 | Final handoff | Not started | No final completion claim made | All phase gates and final evidence report pending |

### Current verified evidence

- Frontend production build: `PASS` after the Super Admin session-action fix.
- Frontend ESLint: `0 errors`; remaining warnings are tracked as cleanup work.
- Direct role API callers now delegate bearer injection, refresh, logout and 401
  routing to the shared `SessionManager`; no active Doctor, Laboratory,
  Radiology or Receptionist service directly calls `fetch`.
- Super Admin forgot-password submission also uses the shared `apiFetch` transport;
  no routed frontend API caller remains on the legacy direct-fetch helper.
- Focused API-client and completed Super Admin regression tests: `PASS` for the
  executed slices.
- Super Admin profile session revoke now keeps failed records visible and shows
  the server error; the focused regression in
  `MyProfileSecurityPage.test.jsx` passes.
- Super Admin subscription cancel/activate actions now catch network and API
  failures, prevent duplicate clicks per row, preserve the current row on
  failed mutation, and refresh only after success; focused subscription tests
  pass.
- Frontend test suite: Node tests `141/141` pass and Vitest reports `10` files
  with `19/19` assertions passed. The notification teardown error was not
  reproduced in the latest full run; real backend/database and browser E2E
  evidence remain pending.
- Super Admin plan/add-on forms now validate backend integer/minimum contracts,
  custom billing duration, zero-valued prices, and `success: false` API bodies;
  catalog screens now expose loading/empty/error/retry states, guard duplicate
  status/delete mutations, preserve failed rows, and refresh only after success.
  The focused form/subscription regression suite passes `3/3`.
- Super Admin dashboard, branch setup and system-health screens now preserve
  real API data on success, reject non-OK/`success: false` responses, expose
  loading and retryable error states, and never convert a failed request into an
  empty success view. Full frontend regression remains `141/141` Node tests and
  `19/19` Vitest assertions; the production build passes.
- Hospital registration now displays the backend error-envelope message for
  conflicts such as duplicate official email or hospital slug instead of hiding
  the server reason behind a generic message. The focused registration contract
  suite passes `4/4`; friendly mappings cover duplicate, validation, session and
  permission errors, while backend field details remain visible. Full Vitest now
  passes `21/21`.
- Backend compile with Java 25 and an isolated Maven repository:
  `PASS` (`mvn -B -DskipTests ... compile`).
- Backend `mvn test` executed `1038` tests: `0` failures, `26` errors and
  `137` skipped. The errors are isolated PostgreSQL/Testcontainers context
  failures because Docker was unavailable; the first cause is
  `PostgresTestDatabase.configure()` failing to find a Docker environment.
- PostgreSQL data, applied Flyway migrations and GitHub workflows: unchanged.

### Next active work

1. Obtain/define the approved Hospital Admin onboarding and Owner admin-
   replacement backend contracts.
2. Verify Owner adapter callers and session scope against real JWT-backed API
   responses.
3. Compare remaining Owner and Hospital Admin mutation payloads with backend
   DTOs and permission mappings.
4. Continue Super Admin permission, persistence and failed-save verification.

## Execution batches

### Batch 0 — Baseline and discovery

Inventory frontend routes, components, API services, backend controllers,
DTOs, services, repositories, entities, migrations, configurations and tests.
Classify every in-scope module as `Implemented`, `Partially Implemented`,
`Demo/Mock`, `Broken`, `Unused Candidate` or `Not Verified`.

Evidence:

- Repository inventory
- Actual Java, Spring Boot, Node, Vite, PostgreSQL and Maven versions
- Git status and existing-change boundary
- Initial lint, build and test results
- Environment blockers with exact commands and errors

### Batch 1 — Shared security and platform foundation

Audit session selection, JWT refresh/logout, direct bearer-header callers,
organization and branch context, RBAC, standard API errors, product registry,
subscriptions, entitlements, audit and notifications.

Required negative cases:

- Missing, expired and invalid JWT
- Wrong role
- Wrong organization
- Unauthorized branch
- 401, 403, 404, 409 and 500 responses

### Batch 2 — Super Admin portal

Audit hospital registration, hospital list/details, branch registration and
details, onboarding, plans, subscriptions, owner invitations, notifications,
audit and settings.

For every form/table/action verify:

- DTO field names, enums, IDs and required values
- Idempotency and duplicate prevention
- Loading, empty, error, retry and pagination behavior
- Permission and destructive-action confirmation
- Persistence and reload from the real API

### Batch 3 — Hospital Owner portal

Audit organization profile, branches, branch requests, subscriptions,
notifications, hospital-admin lifecycle, monitoring, pricing, profile and
security. Confirm all responses are organization and authorized-branch scoped.

### Batch 4 — Hospital Admin and operational roles

Audit staff onboarding/directory, invitations, access control, role changes,
shifts, documents, pending actions, audit and notifications. Do not change the
confirmed existing Hospital Admin workflows until the missing backend invitation
contract is explicitly resolved.

Then verify Receptionist and Doctor workflows, including patient/appointment
isolation, queue transitions, billing permissions, clinical persistence and
immutable finalized records.

### Batch 5 — Clinical, billing and event integrity

Verify Laboratory and Radiology real API adapters, sample/study lifecycle, QC,
release permissions, pricing history, billing, refunds, subscription activation,
notification delivery, deduplication and audit records.

### Batch 6 — Shared UI and contract matrix

Create the screen-to-API matrix for all active routes. Verify inputs, forms,
dropdowns, tables, search, filters, pagination, view/edit/delete actions,
approve/reject actions and notification controls against the backend DTOs and
authorization rules.

### Batch 7 — Verification and production readiness

Run static analysis, unit tests, API contract tests, isolated integration tests,
security tests, real-API browser E2E, full regression, performance checks and
production-readiness checks. Record skipped or blocked checks explicitly.

## Required batch report

Each completed batch must record:

1. Scope: modules, screens, endpoints and database objects checked.
2. Expected: approved business and security behavior.
3. Actual: observed code and executed-test behavior.
4. Root cause: exact file, symbol and line-level evidence.
5. Fix: minimal changed files and reason.
6. Regression proof: focused and broader tests executed.
7. Database impact: none, isolated test only, or approved migration impact.
8. Security proof: role, tenant and branch allow/deny results.
9. Remaining blockers and unverified items.
10. Status: `PASS`, `PARTIAL`, `FAIL` or `BLOCKED`.

## Current baseline

The repository is currently between the shared-platform/Super Admin batches:

- Frontend build: passing.
- ESLint: 0 errors; remaining warnings require safe unused-code review.
- Focused API and Super Admin regressions: previously passing for completed slices.
- Full frontend tests: blocked by existing missing demo-service modules and
  related baseline failures; not counted as a pass.
- Database and Flyway: not modified by this roadmap.

## Definition of done

The project is complete only when all active routes and contracts are verified,
backend RBAC and tenant/branch isolation pass negative tests, real API data is
used by production routes, isolated database verification passes, critical
blockers are resolved, and the final report documents every remaining risk.

