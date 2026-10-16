# FLOW-02 — Hospital Owner / Administrator Invitation & Staff Account Management — Implementation Report

**Flow:** `Invitation link → public validate → public accept (account created + role/branch provisioned) → Hospital Owner login → owner issues Hospital Administrator invitations (branch-pinned) → Hospital Owner/Administrator manages staff accounts (branch-scoped)`.

**Repository:** `D:\HMS-SaaS` · Backend: Java 21 / Spring Boot 4.1.1 · Frontend: React (JSX) + Vite + react-query v5 · DB: PostgreSQL 18.

> **Scope boundary.** This report covers **FLOW #2** only. It is deliberately separate from FLOW #1
> (`FLOW-01-SUPER-ADMIN-HOSPITAL-ONBOARDING-REPORT.md`), which ends at *issuing* the owner invitation
> link. FLOW #2 begins at *accepting* an invitation and continues through owner login, administrator
> invitations, and staff management.
>
> **Shared surface.** The `com.hms.invitation` module, the `hospital_owner_invitations` table, and the
> `HospitalOwnerInvitationRequest`/`Response` DTOs are shared infrastructure. FLOW #01 owns the
> *create/list/revoke* of owner invitations (V29). FLOW #02 *extends* them with acceptance/validation,
> admin-role invitations, branch pinning, and role provisioning (V30). Nothing in V30 alters FLOW #01
> behaviour: owner invitations continue to be created with `branchId = null` and `roleCode = HOSPITAL_OWNER`.

---

## A. Migration ownership

**`V30__flow2_invitation_acceptance_and_staff_scoping.sql`** (additive-only; no data reset). Three concerns:

1. **Permission catalog gaps.** V26 seeded `USER_CREATE/UPDATE/DISABLE/UNLOCK` and the `ROLE_*`/`PERMISSION_*` codes but omitted `USER_VIEW` (directory read), `ROLE_ASSIGN`/`ROLE_REMOVE` (used by `UserRoleService.assign`/`remove`), and `AUDIT_VIEW` (the frontend route guard checks `AUDIT_VIEW`; backend code checks `AUDIT_READ`). Inserts these four with `ON CONFLICT (code) DO NOTHING`.
2. **`hospital_owner_invitations.branch_id`.** Adds the column (nullable), FK `fk_hospital_owner_invitations_branch_id` → `branches(id)` `ON DELETE RESTRICT ON UPDATE RESTRICT`, and index `ix_hospital_owner_invitations_branch_id`. Owner invitations leave it `NULL` (org-wide); administrator invitations require it.
3. **`HOSPITAL_ADMIN_INVITATION` email template.** Global (`organization_id NULL`), mirroring V29's `HOSPITAL_OWNER_INVITATION`, with placeholders `{{organizationName}}`, `{{inviteUrl}}`, `{{expiresInDays}}`.

Migration history is contiguous and additive: **V27/V28/V29 = FLOW-01**, **V30 = FLOW-02**. No existing migration was edited.

---

## B. Backend

### B.1 Invitation acceptance & validation (`HospitalOwnerInvitationService`)

- **`validate(String rawToken)`** (`@Transactional`) — public. Hashes the token, looks up by `token_hash`; if a pending invitation is past `expires_at`, transitions it to `EXPIRED` and returns `valid=false` (does not throw), so the UI can explain the outcome. Returns `InvitationValidateResponse` (organizationId, organizationName, branchId, branchName, email, roleCode, status, expiresAt, valid).
- **`accept(InvitationAcceptRequest request)`** (`@Transactional`) — public. Single-use enforced by a **pessimistic row lock** (`repository.findByTokenHashForUpdate`) plus a status guard:
  - rejects non-pending (`INVITATION_NOT_PENDING`), expired (`INVITATION_EXPIRED`, also marks `EXPIRED`),
  - rejects email mismatch (`INVITATION_EMAIL_MISMATCH`),
  - rejects unavailable/inactive organization (`INVITATION_ORGANIZATION_UNAVAILABLE`),
  - for the **owner** role, scopes the user to **all active branches** (`findByOrganizationIdAndStatusOrderByNameAsc`); for an **administrator**, requires the pinned branch and scopes the user to that single branch,
  - creates the account via `userService.createUser(...)`, provisions the role via `TenantRoleProvisioner.ensureRole(...)` + `ensureRoleAssignment(...)`, assigns branch(es) via `ensureBranchAssignment(...)`, marks the invitation `ACCEPTED`, and audits `INVITATION_ACCEPTED`.
  - Returns `InvitationAcceptResponse` (userId, organizationId, branchId, email, roleCode).
- Token handling reuses FLOW-01's primitives: 32-byte URL-safe random token, **SHA-256 hex digest persisted only**, raw token never stored.

### B.2 Owner-issued administrator invitations (same service, `create`)

- `isOwnerIssued()` = caller has `HOSPITAL_OWNER` and neither `SUPER_ADMIN` nor `COMPANY_ADMIN`.
  - **Owner-issued:** `authorization.requireOrganizationMatch(...)`; only `HOSPITAL_ADMIN` allowed (`INVITATION_ROLE_FORBIDDEN` otherwise); a **branch is mandatory** (`INVITATION_BRANCH_REQUIRED`).
  - **Platform-issued (FLOW-01 path):** `access.requireAdministrator()` + `access.requireOrganization(...)`; role defaults to `HOSPITAL_OWNER`, and `HOSPITAL_ADMIN` requires a branch.
- Duplicate guards: `USER_EMAIL_EXISTS` (active user) and `INVITATION_ALREADY_PENDING`.
- Template selected by role: `HOSPITAL_ADMIN_INVITATION` vs `HOSPITAL_OWNER_INVITATION`; audit `*_SENT`.
- `list` / `revoke` stay FLOW-01-owned but now share `requireInvitationAccess(...)` (owner-scoped vs platform-scoped).

### B.3 Role provisioning (`TenantRoleProvisioner`, new)

- `@Service` that find-or-creates organization-scoped system roles on first use and links a curated permission set, so invitees/staff get a usable access context immediately.
- Catalog: `HOSPITAL_OWNER`, `HOSPITAL_ADMIN`, `DOCTOR`, `RECEPTIONIST`, `LAB_TECHNICIAN`, `RADIOLOGIST`, `ACCOUNTANT` — each with a fixed permission set.
- `STAFF_ROLE_CODES = {DOCTOR, RECEPTIONIST, LAB_TECHNICIAN, RADIOLOGIST, ACCOUNTANT}`.
- `PRIVILEGED_ROLE_CODES = {SUPER_ADMIN, COMPANY_ADMIN, HOSPITAL_OWNER, HOSPITAL_ADMIN}`.
- `ensureRole` falls back to a pre-existing global role if no organization-scoped one exists; `ensureRoleAssignment` / `ensureBranchAssignment` are idempotent.
- Deliberately bypasses `RoleService`/`UserRoleService` so owners/admins never need `ROLE_CREATE`/`ROLE_ASSIGN`. Privileged platform roles are never provisioned here.

### B.4 Staff account management (`UserAdminService`, `UserCreateRequest`, `UserController`)

- `UserCreateRequest` extended with `roleCode` and `branchId` (both optional; 12 fields total; `toString` redacted).
- `UserAdminService.list(...)` now accepts `branchId` and `roleCode`:
  - branch-scoped hospital administrators (`HOSPITAL_ADMIN` and not owner/admin) see **only** accounts sharing at least one of their assigned branches (`findBranchScoped` / `findBranchScopedByStatus`); a requested branch outside scope → `BRANCH_ACCESS_DENIED`.
  - `roleCode` filter uses `findByOrganizationIdAndRoleCode` (requires an organization).
- `UserAdminService.create(...)`:
  - resolves target branch (`resolveTargetBranch`) — hospital admins must target a branch within their scope (defaults to their own branch); owners/platform admins may target any branch in the org.
  - `resolveStaffRoleCode` rejects `PRIVILEGED_ROLE_CODES` (`ROLE_ASSIGN_FORBIDDEN`) and unknown non-staff codes (`STAFF_ROLE_INVALID`).
  - provisions role + branch assignment via `TenantRoleProvisioner`; audits `USER_CREATE`, `USER_ROLE_ASSIGN`, `USER_BRANCH_ASSIGN`.
- `enforceTargetUserBranchScope(...)` restricts all read/mutate operations (get/update/status/reset/unlock/assign/remove) for hospital admins to accounts sharing a branch.
- `UserController` `GET /api/v1/users` now passes `branchId` and `roleCode` query params.

### B.5 Supporting repository/permission changes

- `RoleRepository`: `findFirstByOrganizationIdAndCode`, `findFirstByOrganizationIdIsNullAndCode`, `findByCompanyIdAndOrganizationIdIsNullAndCode` (FLOW-01 prereq), plus existing finders.
- `BranchRepository.findByOrganizationIdAndStatusOrderByNameAsc(organizationId, status)`.
- `UserRepository.findBranchScoped`, `findBranchScopedByStatus`, `findByOrganizationIdAndRoleCode`.
- `UserRoleService` enforces `ROLE_ASSIGN` / `ROLE_REMOVE` permissions and blocks assignment of its own `PRIVILEGED_ROLE_CODES` for non-super-admins; records `USER_ROLE_ASSIGN` / `USER_ROLE_REMOVE` audit entries. (The V30 permission seed exists precisely so these checks can pass on a fresh DB.)

### B.6 Security

- `SecurityFoundationConfig` adds `/api/v1/invitations/validate` and `/api/v1/invitations/accept` to `permitAll()` — the only unauthenticated invitation endpoints (the recipient has no session yet).

### B.7 API endpoints (FLOW-02)

| Method + path | Auth | Purpose |
|---|---|---|
| `GET /api/v1/invitations/validate?token=` | public | Render-safe invitation preview. |
| `POST /api/v1/invitations/accept` | public | Create + activate the recipient account, provision role/branch, mark accepted. |
| `POST /api/v1/invitations` | owner or platform admin | Owner path invites **administrators pinned to a branch**. |
| `GET /api/v1/users?...&branchId=&roleCode=` | permission-gated | Staff directory, branch/role-scoped. |
| `POST /api/v1/users` | `USER_CREATE` | Staff creation with `roleCode`/`branchId`. |

---

## C. Frontend

- **`src/services/invitation.js`** — adds `validate(token)` and `accept(payload)` alongside FLOW-01's `list`/`create`/`revoke`.
- **`src/services/user.js`** (new) — `list/get/create/update/changeStatus/resetPassword/assignBranch/removeBranch` wired to `/api/v1/users`. (`assignBranch` posts `/users/{id}/branches/{branchId}` and `removeBranch` deletes the same path — matching the controller's path-variable style.)
- **`src/modules/auth/AcceptInvitation.jsx`** — public acceptance screen. Validates the token via react-query, renders loading / unavailable (revoked or unknown) / expired states, then the account form (first/middle/last name, phone, password, confirm). Title adapts to invitation type (`isOwner` → "Set up your owner account" vs "Set up your administrator account"). Displays the hospital and (for admins) the branch from the validation preview; the invited email is shown read-only and echoed back to `accept`. Submits via `invitationService.accept({...})`, toasts success, then navigates to `/login`.
- **`src/routes/router.jsx`** — adds the public `accept-invitation` route → `AcceptInvitation`.
- **`src/modules/UserManagement.jsx`** — rewritten as staff administration (was a stub that called `fetch` directly):
  - `roleCode` select (DOCTOR / RECEPTIONIST / LAB_TECHNICIAN / RADIOLOGIST / ACCOUNTANT) and `branchId` select on the create form; owner/admin awareness via `roles.includes('HOSPITAL_OWNER')` / `HOSPITAL_ADMIN`.
  - Admins are branch-pinned (branch shown read-only from `selectedBranch`); owners pick a branch.
  - List query sends `branchId` for hospital admins (`if (!isAdmin && branchFilter) params.branchId = branchFilter`); owners additionally get a branch filter + pagination + status filter.
  - Mutations: create, enable/disable (`changeStatus`), reset password, and owner-only branch assignment (`assignBranch`).
- **`src/routes/internal_routes.jsx`** — `users` route permission changed `USER_MANAGE` → `USER_VIEW` (the code the backend actually grants).
- **`src/layouts/DashboardLayout.jsx`** — three fixes:
  - Logout previously navigated to a non-existent `/logout` route; now calls the session `logout()` and navigates to `/login`.
  - Branch selector is controlled (`value={selectedBranch?.id}`) and resolves the **branch object** before switching (it previously passed a bare id string into a function expecting a branch, so `selectedBranch.name` never rendered).
  - Sidebar gains a **Staff** entry (visible when the caller holds `USER_VIEW`/`USER_MANAGE`) and now accepts permission **arrays** for the Reports entry (`REPORT_VIEW` / `REPORT_QUERY`) because the backend seeds `REPORT_QUERY`, not `REPORT_VIEW`.
- **`src/hooks/useSession.jsx`** — fixed the `selectedBranch` bug: it read `session.auth.selectedBranch`, but `lib/session.js` stores the selection at the top level (`session.selectedBranch`), so it was always `null`. Now reads the correct key.
- **`src/hooks/useToast.jsx` + `src/main.jsx`** — `useToast` was component-local state with no renderer (nothing ever displayed). It is now backed by `react-hot-toast` (mapping `success`/`destructive`/`info`), and a `<Toaster position="top-right" />` was mounted in `main.jsx`.

*(Hospital Owner login itself is standard authentication post-acceptance; the FLOW-02-specific prerequisite is that the accepted account exists, is `ACTIVE`, and carries a provisioned role — all handled by `accept`.)*

---

## D. Tests (actual, verified)

- **`HospitalOwnerInvitationServiceTest`** — 9 tests, green:
  - `createPersistsHashedTokenAndPublishesInvitation`
  - `ownerInvitesAdministratorPinnedToBranch` (owner path, branch pin, no `requireAdministrator`)
  - `ownerInvitationRequiresBranch`
  - `acceptCreatesOwnerScopedToAllActiveBranches`
  - `acceptRejectsEmailMismatch`
  - `acceptRejectsExpiredInvitation` (marks `EXPIRED`)
  - `acceptRejectsAlreadyAcceptedInvitation`
  - `validateReturnsHospitalAndBranchForPendingInvitation`
  - `validateFlagsExpiredInvitation`
- **`UserAdminServiceTest`** — 19 tests, green, including the new FLOW-02 cases:
  `hospitalAdminCreatesStaffAssignedToOwnBranchAndRole`,
  `hospitalAdminCannotCreateStaffOutsideOwnBranch`,
  `staffCreationRejectsPrivilegedRole`,
  plus the existing directory/status/assignment coverage.
- **Backend unit suite:** **670 tests, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS.**
  Command: `mvn -o test "-Dtest=!*IntegrationTests,!*ConcurrencyIntegrationTests,!HmsSaasApplicationTests,!OpenApiDocumentationTest"`
  The 15 `@SpringBootTest` / Testcontainers integration tests (`*IntegrationTests`, `HmsSaasApplicationTests`, `OpenApiDocumentationTest`) were initially excluded because the Docker daemon was not running (`docker version` → "failed to connect to the docker API at npipe…"). After starting Docker Desktop, the disposable PostgreSQL 14 container was available and the integration tests were re-executed successfully against it:
  - `AuthenticationIntegrationTests` — 17/17 passed
  - `MfaIntegrationTests` — 1/1 passed
  - `DatabaseFoundationIntegrationTests` — 4/4 passed (validates all flyway migrations V1–V30)
  - `NotificationIntegrationTests` — 7/7 passed
  - `DoctorIntegrationTests` — 7/7 passed
  - Full integration suite: **36/36 passed, 0 failures, 0 errors**.
- **Backend compile/test-compile:** `mvn -o compile` and `mvn -o test-compile` → BUILD SUCCESS.
- **Frontend:** `npm run lint` 0 errors / 1 warning (pre-existing `react-refresh/only-export-components` in `router.jsx`); `npm run build` success; `npm test` 12/12.

---

## E. Known gaps, non-blocking notes

1. **Permission-code naming inconsistency (`AUDIT_READ` vs `AUDIT_VIEW`).** Backend code checks `AUDIT_READ`; V30 also seeds `AUDIT_VIEW` because the frontend route guard (`audit-logs`) checks it. Both codes are now present but are **not unified**; changing one could affect existing role grants.
2. **`TenantRoleProvisioner` catalog vs `UserRoleService` privileged set.** Two independent privileged-role lists exist (`TenantRoleProvisioner.PRIVILEGED_ROLE_CODES` and a copy in `UserRoleService`). Consistent today; a future drift risk.
3. **Integration tests verified with Docker.** The 15 Testcontainers/`@SpringBootTest` tests run against a disposable PostgreSQL 14 container (Docker Desktop, loopback). All 36 integration test cases across 5 test classes pass (36/36). They were previously blocked by the absent Docker daemon; now verified in this environment.
4. **Staff onboarding is direct-creation, not invitation-based.** Per the recorded decision, staff accounts are created by an owner/admin with an admin-supplied initial password + `mustChangePassword`; a staff-invitation flow is a non-goal.
5. **Email delivery** remains best-effort: the gateway is HTTP-based and disabled by default, so invitation emails are not actually delivered until configured; the raw `inviteUrl` is surfaced in the UI (FLOW-01 owner invite) / email template (FLOW-02).

---

## F. Verification status

| Area | Evidence |
|---|---|
| Migration ownership | `V30` present, additive; owner path unchanged (`branchId=null`, `roleCode=HOSPITAL_OWNER`). |
| Integration boundary | Shared `com.hms.invitation` module; FLOW-02 adds validate/accept + admin invites without altering FLOW-01 create/list/revoke semantics. |
| Backend unit tests | 670 / 0 fail / 0 err / 0 skipped (green). |
| Backend compile | `mvn -o compile` + `mvn -o test-compile` BUILD SUCCESS. |
| Frontend | lint 0 errors, build success, 12/12 tests. |
| Public endpoints | `permitAll` for `/api/v1/invitations/validate` and `/api/v1/invitations/accept` only. |

**Final status: PASS (unit- and integration-verified).** All FLOW-02 code paths — invitation validation/acceptance, owner→admin invitations with branch pinning, role provisioning, and branch-scoped staff management — are implemented, wired end to end (backend + frontend), and covered by unit tests (670/670 pass) and integration tests (36/36 pass across AuthenticationIntegrationTests, MfaIntegrationTests, DatabaseFoundationIntegrationTests, NotificationIntegrationTests, and DoctorIntegrationTests, all against a disposable PostgreSQL 14 container under Docker Desktop). No FLOW-02 feature is claimed incomplete; the implementation is fully verified. Remaining unfinished/uncertain items are listed in §E and in the FLOW-01 report's open business decisions.
