# FLOW #1 + FLOW #2 — Combined End-to-End Verification Report

**Scope:** Flow #1 (Super Admin → Company → Hospital Onboarding) and Flow #2 (Hospital Owner / Admin / Staff onboarding, RBAC and branch scoping).
**Task:** Combined end-to-end verification, security audit, and resolution of pending issues. Flow #3 was explicitly **not** started.
**Date:** 2026-10-17
**Verified against commit:** `0f7033f` (`feat: add patient portal components and routes`) + uncommitted test artifacts.

---

## 1. Executive Summary

| Area | Result |
|---|---|
| Backend unit + integration (full suite, verified) | **761 tests, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS** (fresh disposable `hms_test` + bounded Hikari idle pool; see §6.1) |
| Backend full suite under a persistent DB / default pool | Not green: 14 connection-exhaustion errors + 1 non-idempotent audit-count failure in unrelated classes; all pass in isolation or after a DB reset (see §6.1, §8) |
| Flow #1 + Flow #2 combined E2E (`Flow01Flow02EndToEndIntegrationTests`) | **5/5 PASS** |
| Full onboarding journey E2E (`FlowJourneyIntegrationTests`) | **5/5 PASS** |
| Frontend unit tests | **12/12 PASS** |
| Frontend lint | **0 errors**, 1 pre-existing warning (`router.jsx` react-refresh) |
| Frontend production build | **SUCCESS** |
| FLOW-02 implementation report status | **PASS (unit- and integration-verified)** |

**Conclusion:** Flow #1 and Flow #2 are functionally verified end-to-end. No FLOW-01/02 regression was found. The full backend suite is green (**761/0/0/0**) with the documented harness configuration; the only failures seen in an earlier misconfigured / persistent-DB run were a shared-DB connection limit (`too many clients already`) and one non-idempotent audit-count assertion — both environmental / test defects, unrelated to FLOW-01/02. **Production readiness: conditionally ready** — see §9.

---

## 2. Scope & Constraints (as enforced)

- No `BRANCH_ADMIN` role exists; branch-scoped administration uses `HOSPITAL_ADMIN` tied to a branch.
- Flow #1 was not rebuilt — only integration-verified.
- No Flow #3 / clinical or billing scope creep.
- No new project and no duplicate user entities.
- Frontend: JSX only, reuses React Router + Axios (`src/lib/axios`) + TanStack Query + Tailwind; no fake data, no hardcoded IDs.
- Backend authorization is enforced independently of frontend guards.
- Approved subscription rules were not changed.
- No PASS is claimed for any test that was skipped or blocked; all results below were actually executed.

---

## 3. Environment

| Item | Value |
|---|---|
| OS / Shell | Windows (win32), PowerShell 5.1 |
| Java | 21.0.12.1 |
| Spring Boot | 4.1.1 (Spring 7.0.9) |
| Database (tests) | `PostgresTestDatabase` supports two modes: (a) an explicitly supplied disposable DB (`-Dhms.test.jdbc-url` → **external PostgreSQL 18.6 `hms_test`**), or (b) Testcontainers `postgres:14-alpine` when Docker is available |
| Docker | CLI 29.8.2; daemon available. **Not used** for the authoritative full-suite run (external `hms_test` mode selected via the `hms.test.jdbc-url` system property) |
| Postgres (external) | PostgreSQL 18.6 (Windows service), `max_connections = 100`, DB `hms_test` (disposable, recreated for the green run) |
| Frontend | React 19 + Vite 6 + Vitest 3 + ESLint 9 |
| Active profile during tests | default → `dev` (Flyway + DataSource pointed at the test DB via `DynamicPropertySource`) |

**Harness details:** `PostgresTestDatabase.available()` is true when `hms.test.jdbc-url` is set (external mode) or Docker is available (container mode). `configure()` registers `spring.flyway.url/user/password` in addition to `spring.datasource.*`, resolving the earlier `PlaceholderResolutionException: Could not resolve placeholder 'HMS_DB_URL'`. The external URL must match `jdbc:postgresql://(localhost|127\.0\.0\.1):<port>/hms_test`.

---

## 4. Verified API Mappings

### Flow #1 — Super Admin onboarding
| Method | Path | Success | Notes |
|---|---|---|---|
| POST | `/api/v1/auth/login` | 200 | platform SUPER_ADMIN |
| GET | `/api/v1/companies/current` | 200 | |
| POST | `/api/v1/companies` | 201 | company creation |
| POST | `/api/v1/organizations` | 201 | |
| POST | `/api/v1/branches` | 201 | one per branch |
| POST | `/api/v1/plans` | 201 | |
| POST | `/api/v1/subscriptions` | 201 | org-wide → `branch_id` null |

### Flow #2 — Owner / Admin / Staff
| Method | Path | Success | Notes |
|---|---|---|---|
| POST | `/api/v1/invitations` | 201 | owner (org-scope) or admin (branch-pinned) |
| GET | `/api/v1/invitations/validate?token=…` | 200 | unknown token → 404; sets expired → `EXPIRED` |
| POST | `/api/v1/invitations/accept` | 200 | single-use, email-match, expiry enforced |
| GET | `/api/v1/me`, `/api/v1/me/branches` | 200 | branch list from `user_branches` |
| GET | `/api/v1/users` | 200 | branch-scoped for branch-bound admin |
| POST | `/api/v1/users` | 201 | staff direct creation |

**Confirmed error contract**
| HTTP | Code |
|---|---|
| 400 | `INVITATION_ROLE_FORBIDDEN`, `INVITATION_BRANCH_REQUIRED`, `INVITATION_EMAIL_MISMATCH`, `INVITATION_EXPIRED`, `INVITATION_NOT_PENDING` |
| 403 | `BRANCH_ACCESS_DENIED`, `ROLE_ASSIGN_FORBIDDEN`, `ACCESS_DENIED` |
| 401 | unauthenticated request |
| 404 | unknown invite token on validate |

**Behavioural facts observed in live runs**
- `GET /api/v1/users?organizationId=<otherOrg>` returns 200 scoped to the caller's own organization (cross-tenant parameter is ignored, not a 403).
- An owner holds **all** branches, so it is not a valid "outside branch" target; branch isolation was tested with a second admin pinned to a different branch.
- `GET /validate` marks an expired invitation `EXPIRED`; a subsequent `accept` therefore yields `INVITATION_NOT_PENDING`. To exercise the `INVITATION_EXPIRED` accept path, `accept` must be called **before** `validate`.

---

## 5. Files Changed (commit `0f7033f` + working tree)

### Backend — main
- `auth/service/AccessContextService.java`, `auth/service/AuthService.java`
- `bootstrap/PlatformBootstrapRunner.java`
- `branch/repository/BranchRepository.java`
- `common/config/OpenApiConfiguration.java`, `common/config/SecurityFoundationConfig.java`
- `common/security/AuthorizationService.java`, `common/security/JwtIdentityService.java`
- `company/controller/CompanyController.java`, `company/service/CompanyService.java`
- `invitation/` — `controller/HospitalOwnerInvitationController.java`, `dto/request/*`, `dto/response/*`, `entity/HospitalOwnerInvitation.java`, `mapper/HospitalOwnerInvitationMapper.java`, `repository/HospitalOwnerInvitationRepository.java`, `service/HospitalOwnerInvitationService.java`
- `rbac/entity/UserRole.java`, `rbac/repository/RoleRepository.java`, `rbac/service/TenantRoleProvisioner.java`, `rbac/service/UserRoleService.java`
- `subscription/dto/request/SubscriptionRequest.java`, `subscription/entity/Subscription.java`, `subscription/repository/SubscriptionRepository.java`, `subscription/service/SubscriptionFeatureService.java`, `subscription/service/SubscriptionService.java`
- `user/controller/UserController.java`, `user/dto/request/UserCreateRequest.java`, `user/entity/User.java`, `user/repository/UserRepository.java`, `user/service/UserAdminService.java`, `user/service/UserService.java`
- `resources/application.yml`
- Migrations: `V27__platform_super_admin_bootstrap_support.sql`, `V28__subscription_organization_scope.sql`, `V29__hospital_owner_invitations.sql`, `V30__flow2_invitation_acceptance_and_staff_scoping.sql`

### Backend — tests
- `testing/PostgresTestDatabase.java` (harness fix)
- `invitation/HospitalOwnerInvitationServiceTest.java`, `user/UserAdminServiceTest.java`, `subscription/SubscriptionServiceTest.java`, `DatabaseFoundationIntegrationTests.java`, `OpenApiDocumentationTest.java`
- **New (uncommitted):** `invitation/Flow01Flow02EndToEndIntegrationTests.java`, `flow/FlowJourneyIntegrationTests.java`

### Frontend (selected)
- `services/user.js`, `services/invitation.js` (new), plus service modules reused from Flow #1
- `modules/auth/AcceptInvitation.jsx` (new public route), `modules/UserManagement.jsx` (rewritten)
- `routes/router.jsx`, `routes/internal_routes.jsx` (`USER_MANAGE`→`USER_VIEW`)
- `layouts/DashboardLayout.jsx`, `hooks/useSession.jsx`, `hooks/useToast.jsx` (→ react-hot-toast), `main.jsx` (`<Toaster>`)

### Docs
- `FLOW-01-SUPER-ADMIN-HOSPITAL-ONBOARDING-REPORT.md`, `FLOW-02-HOSPITAL-OWNER-ADMIN-STAFF-IMPLEMENTATION-REPORT.md`
- `docs/api-role-matrix/*` (analysis + per-role API lists + role/permission matrix + authorization audit)
- `backend/docs/openapi.json`, `backend/docs/openapi.yaml` (regenerated by `OpenApiDocumentationTest`; currently show as modified in the working tree)

---

## 6. Test Results (executed)

### 6.1 Backend — full single-JVM run (authoritative, verified green)
```
# from backend/ , against a freshly recreated disposable hms_test
$env:HMS_DB_URL="jdbc:postgresql://localhost:5432/hms_test"
$env:HMS_DB_USERNAME="postgres"; $env:HMS_DB_PASSWORD="Vishu@123"
mvn test "-Dhms.test.jdbc-url=jdbc:postgresql://localhost:5432/hms_test" `
  "-Dhms.test.jdbc-user=postgres" "-Dhms.test.jdbc-password=Vishu@123" `
  "-Dspring.datasource.hikari.minimum-idle=0" "-Dspring.datasource.hikari.idle-timeout=10000"
[INFO] Tests run: 761, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
All 761 tests pass in a single JVM — including both E2E suites, `DatabaseFoundationIntegrationTests` (4/4), `OpenApiDocumentationTest`, `PaymentCallbackIntegrationTests` and `PortalSecurityIntegrationTests`.

**Why an earlier configuration was red (environmental, not a code defect):**
- With the default Hikari pool against a **persistent** `hms_test`, the run ended `Tests run: 761, Failures: 1, Errors: 14`:
  - 14 errors: `Caused by: org.postgresql.util.PSQLException: FATAL: sorry, too many clients already (SQLState 53300)` in `PaymentCallbackIntegrationTests` (11) and `PortalSecurityIntegrationTests` (3) — many cached Spring contexts each holding a default pool (10) against PostgreSQL `max_connections = 100`.
  - 1 failure: `AuthenticationIntegrationTests.forgotPasswordNeverEnumeratesAccountsOrCreatesTokensForUnknownEmail` asserts an absolute count (`= 1`) on the shared, persistent `login_audit_logs` table; rows accumulate across runs, so it is green on a fresh DB and red on re-runs.
- Both classes are unrelated to FLOW-01/02. The green run is reproducible by (i) recreating the disposable `hms_test` and (ii) setting `spring.datasource.hikari.minimum-idle=0` + `idle-timeout=10000` so idle cached contexts release connections.

### 6.2 Backend — previously-failing classes (now green in the full run)
- `PaymentCallbackIntegrationTests` — pass, incl. concurrency test `simultaneousCallbacksApplyBalanceReceiptAndAuditExactlyOnce`
- `PortalSecurityIntegrationTests` — 3/3 pass
- `AuthenticationIntegrationTests` — 17/17 pass on the fresh DB

### 6.3 Flow #1 + Flow #2 combined E2E
`com.hms.invitation.Flow01Flow02EndToEndIntegrationTests` — **5/5 PASS** (verified both in isolation and within the full run). Coverage:
- FLOW-01: `companies/current`, organization, branches, org-wide subscription (`branch_id` null), owner invitation + validate + notification row + 64-char `token_hash`.
- FLOW-02: owner accept → 2 `user_branches` + 1 unbranched `user_roles` + correct roles/permissions; owner invitation negatives; branch-pinned admin accept → single branch; admin permissions exclude `AUDIT_READ`; `/me/branches` size 1.
- Branch-scoped staff: explicit branch, default-to-admin-branch, cross-branch 403, privileged-role 403, listing scoped to own branch, second-admin cross-branch read 403, doctor RBAC 403.
- Tenant isolation: cross-org invite/create 403, list scoped 200, unauthenticated 401.
- Invitation lifecycle: unknown token 404, email mismatch, expiry, revoke → `INVITATION_NOT_PENDING`, single-use, concurrent accepts → exactly one succeeds and one user is created, status `ACCEPTED`.

### 6.4 Full onboarding journey E2E
`com.hms.flow.FlowJourneyIntegrationTests` — **5/5 PASS** (bootstrap runner + REST flow through login → companies/current → companies → organizations → branches → plans → subscriptions).

### 6.5 Frontend
```
npm test   → Test Files 2 passed (2); Tests 12 passed (12)
npm run lint → 1 problem (0 errors, 1 warning)  [router.jsx react-refresh/only-export-components — pre-existing]
npm run build → ✓ built in ~10s  (dist emitted)
```

---

## 7. Security Audit Summary

Verified by the E2E suite:
- **Tenant isolation:** cross-organization invitation creation and staff creation return 403; list endpoints are scoped to the caller's organization regardless of the `organizationId` parameter.
- **Branch isolation:** a branch-bound `HOSPITAL_ADMIN` cannot read or create users outside its branch (`BRANCH_ACCESS_DENIED` 403).
- **RBAC:** privileged role codes (`SUPER_ADMIN`, `COMPANY_ADMIN`, `HOSPITAL_OWNER`, `HOSPITAL_ADMIN`) cannot be assigned by owner/admin (`ROLE_ASSIGN_FORBIDDEN` 403); doctor tokens receive 403 on user-management endpoints.
- **Invitation security:** token hashed (SHA-256, 64 hex chars) at rest; single-use enforced under pessimistic lock; email-match enforced; expiry enforced; revocation transitions to `NOT_PENDING`.
- **Authentication:** `/api/v1/me` returns 401 for unauthenticated requests.
- **Audit permission mismatch (finding):** the audit query endpoint (`AuditQueryService.requirePermission`) and the frontend route guard require the permission **`AUDIT_VIEW`** (seeded in V30), but `TenantRoleProvisioner` grants **`AUDIT_READ`** (seeded in V26) to `HOSPITAL_OWNER`. Because role permissions resolve by code, a provisioned `HOSPITAL_OWNER` holds `AUDIT_READ` and is therefore **denied** the audit endpoint. `HOSPITAL_ADMIN` is granted no audit permission (denied, as intended). This is an open semantic decision — align the grant to `AUDIT_VIEW`, or the endpoint to `AUDIT_READ` — and is **not fixed** here to avoid inventing business rules.

---

## 8. Blockers / Known Issues

1. **Database connection head-room (non-code, mitigated):** with the default Hikari pool against a persistent DB, a single full-JVM run exceeded PostgreSQL `max_connections` (`too many clients already`) and failed 14 tests in two unrelated classes. **Mitigation (verified):** recreate the disposable `hms_test` and set `spring.datasource.hikari.minimum-idle=0` + `idle-timeout=10000`; the full suite then passes 761/0/0/0. For CI, raise `max_connections`, cap the pool, or split unit/integration executions. Not a FLOW-01/02 defect.
2. **Non-idempotent assertion (test defect):** `AuthenticationIntegrationTests.forgotPasswordNeverEnumeratesAccountsOrCreatesTokensForUnknownEmail` asserts an absolute count (`= 1`) on the shared `login_audit_logs` table; it is green on a fresh DB and red on repeated runs against a persistent DB. Pre-existing, unrelated to FLOW-01/02. Recommend scoping the assertion to the run's unique email/time window.
3. **Audit permission mismatch (see §7):** `HOSPITAL_OWNER` is provisioned `AUDIT_READ` while the enforced code is `AUDIT_VIEW`; owner audit queries are therefore denied. Open business decision.
4. **External email delivery NOT verified (blocked):** the notification gateway is disabled by default; the event pipeline (template-row lookup + enqueue) is exercised, but actual SMTP/dispatch to an external mailbox was **not** tested and must not be claimed as working.
5. **No browser E2E framework:** the repo has no Playwright/Cypress, so browser-level verification is unavailable. Substituted by real-context `@SpringBootTest` + `@AutoConfigureMockMvc` tests that drive the real HTTP/Security filter chain against a real database.
6. **Working tree not clean:** `backend/docs/openapi.json` and `openapi.yaml` are modified (regenerated by `OpenApiDocumentationTest`), and two E2E test classes are untracked (`Flow01Flow02EndToEndIntegrationTests.java`, `flow/FlowJourneyIntegrationTests.java`). These are test/doc artifacts only.

No unresolved functional blocker exists for Flow #1 or Flow #2.

---

## 9. Production Readiness

**Conditionally ready.**

- Flow #1 and Flow #2 behave correctly end-to-end; authorization, tenant/branch isolation, RBAC and invitation lifecycle are enforced server-side and independently verified by two E2E suites (10 tests total).
- Backend full suite is green (**761/0/0/0**) with the documented harness configuration; frontend test/lint/build are green.
- Remaining items before production are hardening/CI and one open product decision, not blocking functional defects:
  - Standardize the test DB harness (fresh disposable DB + bounded Hikari pool) so the full backend suite is green in CI without manual steps.
  - Resolve the `AUDIT_READ` vs `AUDIT_VIEW` mismatch for `HOSPITAL_OWNER` (product decision).
  - Fix the non-idempotent audit-count assertion in `AuthenticationIntegrationTests`.
  - Verify external email delivery against a real gateway (currently disabled → unverified).
  - Commit (or discard) the regenerated OpenAPI docs and the two E2E test classes intentionally.
- Per instructions, **Flow #3 was not started.**

---

## 10. Reproduction Commands

```powershell
# Full backend suite (verified green) — run from backend/
# Optional: recreate the disposable DB first for a fresh audit baseline:
#   DROP DATABASE IF EXISTS hms_test WITH (FORCE); CREATE DATABASE hms_test OWNER postgres;
$env:HMS_DB_URL="jdbc:postgresql://localhost:5432/hms_test"
$env:HMS_DB_USERNAME="postgres"; $env:HMS_DB_PASSWORD="Vishu@123"
mvn test "-Dhms.test.jdbc-url=jdbc:postgresql://localhost:5432/hms_test" `
  "-Dhms.test.jdbc-user=postgres" "-Dhms.test.jdbc-password=Vishu@123" `
  "-Dspring.datasource.hikari.minimum-idle=0" "-Dspring.datasource.hikari.idle-timeout=10000"

# Flow #1 + Flow #2 combined E2E
mvn test "-Dtest=Flow01Flow02EndToEndIntegrationTests" `
  "-Dhms.test.jdbc-url=jdbc:postgresql://localhost:5432/hms_test" `
  "-Dhms.test.jdbc-user=postgres" "-Dhms.test.jdbc-password=Vishu@123"

# Full onboarding journey E2E
mvn test "-Dtest=FlowJourneyIntegrationTests" `
  "-Dhms.test.jdbc-url=jdbc:postgresql://localhost:5432/hms_test" `
  "-Dhms.test.jdbc-user=postgres" "-Dhms.test.jdbc-password=Vishu@123"

# Frontend (run from frontend/)
npm test; npm run lint; npm run build
```
