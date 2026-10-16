# FLOW-01 — Super Admin Hospital Onboarding — Implementation Report

**Flow:** `Super Admin → My Company → Select Subscription Plan → Create Hospital → Optional Single/Multiple Branch → Hospital Created Successfully → Send Hospital Owner Invitation Link`

**Repository:** `D:\HMS-SaaS` · Backend: Java 21 / Spring Boot 4.1.1 · Frontend: React (JSX) + Vite + react-query v5 · DB: PostgreSQL 18 (native Windows service).

**Approach:** Audit first, reuse existing backend APIs wherever possible, implement only what the flow requires, then verify with lint/build/tests.

> **Scope boundary (important).** This report covers **only FLOW #1** — a platform operator onboarding a hospital and issuing the owner invitation link. It deliberately does **not** claim:
> - invitation **acceptance** or owner account activation,
> - **Hospital Owner login**,
> - **Hospital Administrator invitations**, or
> - **staff account management**.
>
> Those are **FLOW #2** and are documented separately in
> `FLOW-02-HOSPITAL-OWNER-ADMIN-STAFF-IMPLEMENTATION-REPORT.md`. The `com.hms.invitation`
> module, `HospitalOwnerInvitation` entity, and its request/response DTOs are **shared** between the
> two flows; this report describes only the FLOW-01 portion (create / list / revoke of an owner
> invitation) and marks the FLOW-02 extensions where they touch shared types.

---

## A. Phase 1 — Audit of existing capabilities

Four exploration passes were run (backend company/organization/branch, subscription/plan, invitation/notification, frontend structure). Key findings:

| Concern | Finding | Consequence for FLOW-01 |
|---|---|---|
| Authorization | Programmatic only — no `@PreAuthorize` in production code. Enforced by `AuthorizationService`, `PlatformAccessService` (`requireAdministrator()` = `SUPER_ADMIN` or `COMPANY_ADMIN`), `TenantAdministrationAccessService`. | Reuse `PlatformAccessService`; no security annotations needed. |
| SUPER_ADMIN scope | `AuthorizationService.requirePermission` bypasses checks for `SUPER_ADMIN`. `PlatformAccessService.currentCompanyOrAll()` returns `null` for SUPER_ADMIN (see-all), so `GET /companies` returns **all** companies. | "My Company" could not use `/companies`; a dedicated endpoint was required. |
| Company list/current | Only `GET /companies` (all, for super admin) existed. | Added `GET /api/v1/companies/current`. |
| Subscription scope | `subscriptions.branch_id` was `NOT NULL`; every subscription was branch-level. | Only branch-level was supported → did not fit single-branch hospitals. |
| Plans | No plan seed migration exists anywhere (no `INSERT INTO plans`). | Plan picker must render a proper **empty state** (decision: no mock/seed data). |
| Notifications | Event-driven: `NotificationEvent` → `NotificationEventListener` (BEFORE_COMMIT) → `NotificationService.enqueue` → dispatch. `enqueue` **requires** a matching `notification_templates` row. Email gateway HTTP-based, **disabled by default**. | Invitation must publish a `NotificationEvent` and rely on a global email template; delivery is best-effort. |
| Token pattern | `PasswordResetService` stores only a SHA-256 hash; raw token never persisted. | Mirror exactly for the invitation token. |
| Frontend | `services/*.js` wrap `apiClient` + `unwrapApiResponse`; `useSession()` exposes `roles/permissions/features`. Toasts (`useToast`) are not rendered globally, so inline `role="alert"` is used. | Services extended; inline error/info UI. |

---

## B. Plan

1. **My Company** — add a token-scoped company endpoint and show it as the flow's first read-only step.
2. **Select Subscription Plan** — list active plans for the current company with an empty state; treat selection as *onboarding intent* (no subscription yet).
3. **Create Hospital** — reuse `POST /organizations`.
4. **Branches + subscription scope** (decision: custom, dual-scope):
   - **Single branch** → organization/hospital-level subscription (`branch_id = NULL`).
   - **Multiple branches** → one branch-level subscription per branch with correct `organizationId` + `branchId`.
5. **Success** — summarise hospital, branches, subscriptions.
6. **Invite Owner** — new invitation feature (create/list/revoke) + UI; acceptance is **out of scope for FLOW-01** (implemented later under FLOW-02).
7. **Verification** — backend unit tests, full test suite, frontend lint/build/tests.

---

## C. Implementation (FLOW #1)

### C.0 Platform operator bootstrap (FLOW-01 prerequisite)

The flow's actor (a platform `SUPER_ADMIN`) must exist and be able to authenticate. This prerequisite is part of FLOW #1, not FLOW #2.

- `V27__platform_super_admin_bootstrap_support.sql` — `users.organization_id` / `user_roles.organization_id` become nullable; `uq_roles_company_global_code` unique index for company-scoped global roles.
- `PlatformBootstrapRunner` (new, `com.hms.bootstrap`) — one-time, config-only, idempotent `ApplicationRunner` that creates the operator company, the `SUPER_ADMIN` role, and the platform user (no HTTP endpoint). Gated by `HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED`.
- `UserService.createPlatformUser(...)` — creates an org-less account with `must_change_password=true`.
- `AccessContextService.resolvePlatformUser(...)` — resolves access context for an org-less platform user (single company, company-global roles, no branches).
- `AuthService` login — when no organization is supplied, resolves the org-less platform user first, then falls back to the legacy lookup.
- `JwtIdentityService` — `organizationId` JWT claim is now optional (platform user).
- `AuthorizationService.hasPermission` — `SUPER_ADMIN` bypass, consistent with `requirePermission`.
- `RoleRepository.findByCompanyIdAndOrganizationIdIsNullAndCode`.
- `application.yml` `hms.bootstrap.*`; `backend/bootstrap-run.ps1`; `backend/.env.example`; README "First platform login" section.

### C.1 Database migrations

**`V28__subscription_organization_scope.sql`** — enables dual-scope subscriptions, backward compatible:

- `ALTER TABLE subscriptions ALTER COLUMN branch_id DROP NOT NULL;`
- `CREATE INDEX ix_subscriptions_organization_branch_null ON subscriptions (organization_id) WHERE branch_id IS NULL;`
- Partial unique index `uq_subscriptions_organization_active_scope` — at most one live (`TRIAL`/`ACTIVE`) organization-level subscription per organization.

**`V29__hospital_owner_invitations.sql`** — new `hospital_owner_invitations` table (`token_hash` unique, FK to `organizations` `ON DELETE RESTRICT`) plus an `(organization_id, status)` index, and seeds a global (`organization_id NULL`) `HOSPITAL_OWNER_INVITATION` EMAIL template (fixed UUID `a1d2c3b4-5e6f-4a7b-8c9d-0e1f2a3b4c5d`) with `{{organizationName}}`, `{{inviteUrl}}`, `{{expiresInDays}}` placeholders.

> `V30` (invitation acceptance + staff scoping) is **FLOW #2**, not FLOW #1. It adds `branch_id` to this table and a `HOSPITAL_ADMIN_INVITATION` template. See the FLOW-02 report.

### C.2 Subscriptions — dual scope

- `Subscription.branchId` → `nullable = true`; `SubscriptionRequest.branchId` → `@NotNull` removed.
- `SubscriptionService.create` → `access.requireBranch(...)` now guarded by `if (request.branchId() != null)` (validates only branch-level creates).
- `SubscriptionRepository` → added `findFirstByOrganizationIdAndBranchIdIsNullAndStatusInOrderByStartAtDesc`.
- `AccessContextService.resolveFeatures(organizationId, branchId)` → org-level fallback: branch-level subscription first, then organization-level. `featuresForBranch(branchId)` reworked to resolve the organization via `BranchRepository`.
- `SubscriptionFeatureService.isFeatureEnabled` → same org-level fallback before returning `false`.

### C.3 Company "current" endpoint

- `CompanyService.current()` uses `authorization.currentUser().companyId()`, throws `COMPANY_CONTEXT_REQUIRED` when absent, then `require(companyId)`.
- `CompanyController` adds `GET /api/v1/companies/current` (declared before, and literal-path-preferred over, `/{id}`).
- `CompanyService` gained an injected `AuthorizationService`.

### C.4 Invitation feature (new `com.hms.invitation`) — FLOW-01 portion

- `entity/HospitalOwnerInvitation` (`STATUS_PENDING/ACCEPTED/REVOKED/EXPIRED`, `@PrePersist` id). *(The `branchId` field on this entity was added by FLOW-02 / V30; in FLOW-01 owner invitations it is always `null`.)*
- `repository/HospitalOwnerInvitationRepository` (`findByTokenHash`, paged `findByOrganizationId[AndStatus]`).
- `dto/request/HospitalOwnerInvitationRequest` — current shape is `(organizationId, email, roleCode?, branchId?)`; the FLOW-01 owner path uses `roleCode = HOSPITAL_OWNER`, `branchId = null`. *(The `branchId` component and admin-role branch validation were added by FLOW-02.)*
- `dto/response/HospitalOwnerInvitationResponse` (includes `inviteUrl`); `mapper/HospitalOwnerInvitationMapper`.
- `service/HospitalOwnerInvitationService` — **FLOW-01 methods:**
  - `create` for a platform administrator (`access.requireAdministrator()` + `access.requireOrganization(...)`); `roleCode` defaults to `HOSPITAL_OWNER`.
  - `list` and `revoke`, both scoped by `requireInvitationAccess`.
  - 32-byte URL-safe random token; only SHA-256 hex digest persisted. Email normalised via `UserService.normalizeEmail`.
  - Publishes `NotificationEvent` (template code `HOSPITAL_OWNER_INVITATION`, params `organizationName`/`inviteUrl`/`expiresInDays`).
  - Audit entries `HOSPITAL_OWNER_INVITATION_SENT` / `INVITATION_REVOKED`.
  - Config validation: `hms.invitation.token-ttl-hours` must be 1–720; `accept-url-template` must contain `__TOKEN__`.
  - *(The `validate` / `accept` methods and owner-issued administrator invitations in this same class are FLOW-02. The class now also depends on `BranchRepository`, `UserRepository`, `UserService`, `TenantRoleProvisioner` for that flow.)*
- `controller/HospitalOwnerInvitationController` — **FLOW-01 endpoints:** `GET /api/v1/invitations`, `POST /api/v1/invitations`, `POST /api/v1/invitations/{id}/revoke`. *(The `GET /validate` and `POST /accept` endpoints on this controller are FLOW-02.)*
- `application.yml`: `hms.invitation.token-ttl-hours` (default 72) and `hms.invitation.accept-url-template` (mirrors existing password-reset config).

### C.5 Frontend (FLOW #1)

- New services: `organization.js`, `branch.js`, `plan.js`, `subscription.js`, `invitation.js` (create/list/revoke used by FLOW-01; validate/accept used by FLOW-02); `company.js` gained `current()`.
- `src/modules/HospitalOnboarding.jsx` — 6-step wizard (`My Company / Select Plan / Create Hospital / Branches / Success / Invite Owner`):
  - Gated by `useSession().roles` (`SUPER_ADMIN` or `COMPANY_ADMIN`) → otherwise `<AccessDenied />`.
  - Branch-mode radio (`single` / `multiple`) drives subscription scope; multiple requires ≥2 branches.
  - Single scope → subscription `branchId: null`; multiple → one subscription per branch.
  - Plan is onboarding intent; subscription is created only after hospital/branches exist, status `TRIAL`, `startAt` now.
  - Empty state when no active plans; inline `role="alert"` errors; clipboard copy for the invite link (owner invite sends `roleCode: 'HOSPITAL_OWNER'`).
- Routing: `src/routes/internal_routes.jsx` → `saas/onboarding` (`requiresAuth: true`, no permission gate).
- Sidebar: `src/layouts/DashboardLayout.jsx` → `Rocket` icon added to `ICON_MAP`; item `Hospital Onboarding` restricted to `SUPER_ADMIN`/`COMPANY_ADMIN`.

---

## D. API contracts used

| Step | Method + path | Request highlights | Notes |
|---|---|---|---|
| My Company | `GET /api/v1/companies/current` | — | New; token-scoped. |
| Select Plan | `GET /api/v1/plans?companyId&status=ACTIVE&page&size` | — | `PageResponse.content`; empty state when none. |
| Create Hospital | `POST /api/v1/organizations` | `companyId,name,code,email,timezone,currencyCode,status` (+ optional address fields) | `OrganizationRequest`. |
| Branches | `POST /api/v1/branches` | `organizationId,name,code,timezone,status` (+ optional) | Auto-creates `BranchSetting`. |
| Subscription | `POST /api/v1/subscriptions` | `organizationId, branchId (null for single), planId, status=TRIAL, startAt` | Dual scope. |
| Invite Owner | `POST /api/v1/invitations` | `organizationId, email, roleCode=HOSPITAL_OWNER, branchId=null` | Returns `inviteUrl`. |
| (manage) | `GET /api/v1/invitations`, `POST /api/v1/invitations/{id}/revoke` | — | Admin/company scope. |

Frontend field names were verified against `OrganizationRequest`, `BranchRequest`, `CompanyResponse`, `PlanController.list` params — all aligned.

*Endpoints outside this table (`GET /invitations/validate`, `POST /invitations/accept`, and owner-issued administrator invitations with a `branchId`) belong to FLOW #2.*

---

## E. Verification

### Backend
- Compile: `mvn test-compile` — clean.
- Full suite (latest run): **751 tests, 0 failures, 0 errors, 58 skipped — BUILD SUCCESS.**
- FLOW-01 tests:
  - `SubscriptionServiceTest` — organization-level create leaves `branchId` unset and does **not** call `requireBranch`; branch-level create validates the branch.
  - `HospitalOwnerInvitationServiceTest` — owner invitation creation persists a hashed token, normalises email, publishes the notification, and returns an `inviteUrl`. (The test constructs the service with its current 12-argument constructor and a 4-argument `HospitalOwnerInvitationRequest` with `branchId = null`.)

### Frontend
- `npm run lint` — **0 errors**, 2 warnings (`UserManagement.jsx` unused eslint-disable directive; `router.jsx` react-refresh) — both pre-existing/non-blocking.
- `npm run build` — success (produces `HospitalOnboarding-*.js` chunk).
- `npm test` — **12/12** pass.

---

## F. Pre-existing issues, and unresolved business decisions

### `OpenApiDocumentationTest` (NOT a FLOW-01 regression) — resolved
`com.hms.OpenApiDocumentationTest` previously failed for reasons unrelated to FLOW-01:
1. its `@ComponentScan`-driven `BeanFactoryPostProcessor` tried to mock every `@RestController` bean, including springdoc's `OpenApiWebMvcResource` (constructor takes a `String`);
2. a nested test fixture controller leaked into MVC, producing an ambiguous mapping and a blank-`summary` operation;
3. the API inventory in `docs/api-inventory.json` had drifted from the runtime routes;
4. the generated spec contained dangling `$ref`s to `ApiErrorResponse` / `ApiError`.

All four were fixed (BPF scoped to `com.hms`; nested test fixtures excluded via a broadened exclude regex; the 6 missing endpoints added to the inventory; the error schemas registered in `OpenApiCustomizer`). The test now passes ("Verified 522 API operations") and the full suite is green. This work is documentation/test-infrastructure, **not** FLOW-01 functionality.

### Unresolved business decisions (documented, not invented)
1. **Zero branches** — the flow still requires creating at least the branch section. What should happen if the operator skips the optional branch part entirely (hospital with 0 branches) is not defined.
2. **Single-branch auto-default** — whether single-branch mode should auto-create one default branch is undefined; the wizard asks for exactly one branch explicitly.
3. **Plan intent persistence** — the plan selected *before* hospital creation is held only in wizard state (onboarding intent); there is no server-side "pending intent" record, because a subscription cannot be created until the hospital (and branch, for multi-scope) exists. If the operator abandons the wizard, the selection is lost.
4. **Invitation acceptance** — **not part of FLOW #1.** It is implemented as FLOW #2 (see the FLOW-02 report). The owner invitation relies on the notification pipeline (template seeded by V29); the email gateway is disabled by default, so the `inviteUrl` is surfaced in the UI for manual delivery.

### Operational notes
- Backend must be started via IntelliJ run config / `backend/bootstrap-run.ps1` (it does not read `backend/.env` automatically). CORS requires `HMS_SECURITY_CORS_ALLOWED_ORIGINS` to include `http://localhost:5173`.
- No subscription plans are seeded; the plan step shows the empty state until a company administrator creates an active plan.
- First platform login requires the one-time bootstrap env vars (§C.0 / README); afterwards set `HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED=false`.
