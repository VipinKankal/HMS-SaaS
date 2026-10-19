# Hospital Owner Login → Dashboard — Final Report

**Date:** 2026-10-19
**Scope:** HOSPITAL_OWNER login → `/hospital-owner/dashboard` workflow, `sveea` tenant
**Final status:** **PARTIALLY VERIFIED** — all code, unit tests, build and public regressions pass; authenticated real-browser E2E is **BLOCKED** because `HMS_E2E_OWNER_*` / `HMS_E2E_SUPER_ADMIN_*` credentials are not present in this environment (user decision: mark BLOCKED rather than supply credentials).

---

## 1. PostgreSQL account verification (read-only SELECTs against `hms_saas`)

Account `sveea.in@gmail.com` exists:

| Field | Value |
|---|---|
| users.status | `ACTIVE` |
| users.account_status | `ACTIVE` |
| users.organization_id | `1b51cab5-c735-4ff6-9c10-e1139bf6b631` |
| organizations.name / code / slug | `sveea` / `10010` / `sveea` |
| organizations.status | `ACTIVE` |
| user_credentials | password hash present, `failed_attempts=0`, `locked_until` null, `must_change_password=false` |

No records were modified.

## 2. Role assignment verification

`user_roles` row: role `HOSPITAL_OWNER` (`roles.code`, role status `ACTIVE`, scope ORGANIZATION), assignment status `ACTIVE`, organization matches the sveea organization, assigned 2026-10-19 via invitation acceptance. No branch-scoped role assignment (org-level, as expected for Owner).

## 3. Tenant slug verification

`organizations.slug = 'sveea'` (unique constraint `uq_organizations_slug`, migration `V41`). Live backend check:

```
GET /api/v1/auth/tenant-context  (Host: sveea.lvh.me) → 200
{ "tenantHost": true, "valid": true, "slug": "sveea", "hospitalName": "sveea" }
```

## 4. Backend login contract verification

- `POST /api/v1/auth/login` (`AuthController`): organization is derived **server-side from the Host header** via `TenantHostResolver`; a client-supplied `organizationId` must match it or the login fails with `AUTH_TENANT_MISMATCH`. A caller cannot override the tenant.
- Login response `data`: `accessToken`, `refreshToken`, `tokenType`, `expiresIn` (900 s), `user{...}`, `organization{id,name,code}`, `branches[]`, `roles[]`, `permissions[]`, `features[]`. **`AuthOrganizationSummary` has no `slug` field** — the frontend must not expect one in the raw payload.
- Access token TTL 15 min (refresh rotates tokens via `POST /api/v1/auth/refresh`); `POST /api/v1/auth/logout` revokes tokens. Refresh/logout contract unchanged.
- MFA is globally disabled (`hms.security.mfa.enabled` defaults to `false` and is not overridden by env), so owner login is not blocked by MFA enrollment.
- **No backend changes were made or needed.**

## 5. Root cause of Access Denied

Two verified frontend defects / stale artifacts:

1. **Slug dropped on token refresh (primary code defect).** `Login.jsx` correctly enriches the session organization with the verified tenant slug (the login DTO omits `slug`), and `OwnerRoute` requires `hostname === {slug}.{VITE_TENANT_BASE_DOMAIN}`. However, `updateSessionTokens` in `src/lib/session.js` replaced the whole `auth.organization` with the refresh-response organization — which has no `slug`. After any token refresh (access TTL is only 15 minutes), the slug disappeared and `OwnerRoute` redirected a valid owner to `/access-denied`. This produced the intermittent "refresh/navigation → Access Denied" behavior.
2. **Stale E2E expectations.** `e2e/authenticated/hospital-owner-auth.spec.js` and `tenant-isolation.spec.js` still asserted `/access-denied` as the post-login landing, contradicting the required Owner Dashboard flow. The `hospital-owner-auth` spec also asserted `payload.data.organization.slug` on the raw login payload, which the backend DTO does not contain.

Non-defects confirmed during investigation: duplicate tenant-context requests in dev come from React StrictMode double-mount of a single guarded effect (public endpoint, first invocation's state is discarded via the `mounted` flag — harmless); the tenant-context request is sent with `skipAuthorization`/`skipAuthRefresh`, so a stale bearer token is never attached (verified by the passing public regression test); no Axios interceptor loops or duplicate login POSTs exist.

## 6. Exact frontend files changed

| File | Change |
|---|---|
| `src/lib/session.js` | **Fix:** `updateSessionTokens` now preserves the verified `organization.slug` when the refresh response organization omits it (merge instead of replace). |
| `src/lib/tenantHost.js` | **New:** `getCurrentHostname()` + exported pure `ownsCurrentTenant(organization, hostname, baseDomain)` (moved from OwnerRoute; single source of truth, unit-testable). |
| `src/hospital/roles/hospital-owner/routes/OwnerRoute.jsx` | Uses shared `ownsCurrentTenant`/`getCurrentHostname`; logic unchanged: no session → `/login`; missing `HOSPITAL_OWNER` role or tenant mismatch → `/access-denied`. |
| `src/hospital/roles/hospital-owner/pages/OwnerDashboard.jsx` | Professional responsive landing: header with hospital name + logout, heading **"Welcome to Hospital Owner Dashboard"**, preparation message, hospital/owner/context cards. No fake statistics. |
| `src/__tests__/owner-route.test.jsx` | **New:** 15 unit tests (see §13). |
| `e2e/authenticated/hospital-owner-auth.spec.js` | Updated: expects `/hospital-owner/dashboard`, dashboard heading, session slug `sveea`, **page refresh keeps dashboard**, logout returns to `/login`; asserts roles/organization from the login payload without the nonexistent `slug` field. |
| `e2e/authenticated/tenant-isolation.spec.js` | Updated: owner lands on dashboard; fresh platform context → `/login`; owner → `/super-admin/overview` = `/access-denied`; owner session on `admin.lvh.me/hospital-owner/dashboard` = `/login` (session is per-origin). |

Unchanged: `Login.jsx` (enrichment fix verified present and correct), `axios.js`, `useSession.jsx`, `services/auth.js`, `router.jsx`, all SUPER_ADMIN frontend, entire backend.

## 7. Owner Dashboard rendering (description)

Header (white, bordered): building icon in dark tile, hospital name (`sveea` from session organization), "Hospital Owner Workspace" subtitle, Logout button (right, collapses below on mobile). Body card: "Dashboard" pill, **"Welcome to Hospital Owner Dashboard"** heading, preparation sentence, then a responsive grid (1 col mobile / 2 col tablet+): **Hospital** card (name), **Owner** card (Aniket Kankal from session user), full-width **Current hospital context** card (`sveea · sveea.lvh.me`), and a blue info note that full analytics are being prepared. Tailwind slate palette, `max-w-5xl`, no fabricated metrics.

## 8. Login redirect verification

- Login page resolves tenant context from the trusted hostname (`/auth/tenant-context`), shows "Tenant: sveea" and the hospital name; submits credentials **without any client-supplied slug or organizationId**.
- Backend resolves organization from Host header; response roles include `HOSPITAL_OWNER`.
- Frontend enriches only the verified slug into the session (`Login.jsx:23-24`), then routes `HOSPITAL_OWNER → /hospital-owner/dashboard` (`Login.jsx:29`). SUPER_ADMIN → `/super-admin/overview`; other roles → `/access-denied`. No change required — verified existing behavior.
- Executable browser verification of this step is blocked by missing credentials (§16); covered by unit tests and the updated (credential-gated) Playwright spec.

## 9. Refresh verification

- **Browser reload:** session persists in `sessionStorage` (`hms.auth.session.v1`); `OwnerRoute` re-evaluates from the rehydrated session — slug survives because it is persisted. Covered by the updated Playwright spec (`page.reload()` step) and the rehydration unit test in `auth.test.js`.
- **Token refresh (15-min access TTL):** previously stripped the slug → `/access-denied`. Fixed in `session.js`; covered by the new unit test "keeps the verified slug when a token refresh returns an organization without a slug". Expired refresh token → axios interceptor clears the session → `OwnerRoute` sends the user to `/login` (existing behavior, unchanged).

## 10. Logout verification

Dashboard Logout button clears the session (`clearSession('logout')`) and navigates to `/login` (same pattern as the SUPER_ADMIN frontend). Persisted token is removed from storage. Covered by the updated Playwright logout step and the unit test "clears tokens and storage on logout".

## 11. Tenant-isolation verification

- `OwnerRoute` denies when the session slug does not match the current hostname (wrong tenant, admin host, stale session without slug) — 5 unit tests cover each case.
- Login never trusts a form-supplied slug; slug only enters the session via the verified tenant-context of the login host.
- Session is per-browser-tab (`sessionStorage`), so no cross-origin leakage; Playwright spec (credential-gated) verifies owner session cannot reach `/super-admin/*` and a fresh platform context is unauthenticated.

## 12. SUPER_ADMIN regression results

- No SUPER_ADMIN frontend file was modified; the shared `session.js` change only *preserves* an existing field on refresh (platform sessions have `slug: null` → behavior identical).
- Unit tests (30/30) and production build pass.
- SUPER_ADMIN Playwright specs (`super-admin-auth`, `super-admin-dashboard`) are credential-gated → **BLOCKED** in this run (they skip cleanly; no failures introduced).

## 13. Unit test results

`npm test -- --run` → **3 files, 30/30 passed.**

New `src/__tests__/owner-route.test.jsx` (15 tests):
- OwnerRoute: no session → `/login`; wrong role → `/access-denied`; SUPER_ADMIN on owner route → `/access-denied`; stale session without slug → `/access-denied`; wrong tenant → `/access-denied`; valid SVEEA owner → renders dashboard.
- `ownsCurrentTenant`: hostname match, case-insensitivity, wrong tenant, admin host, missing/blank slug.
- Session: slug preserved across refresh, slug applied when refresh provides one, no enrichment when tenant verification failed, logout clears tokens + storage.

## 14. Build results

`npm run build` → **PASS** (1740 modules, `dist/assets/index-*.js` 488.62 kB / 151.51 kB gzip). ESLint clean on all changed files.

## 15. Playwright results

Servers verified reachable before execution: backend `:8080` tenant-context 200; frontend `sveea.lvh.me:5173` and `admin.lvh.me:5173` 200.

| Suite | Result |
|---|---|
| `e2e/tenant-context-public.spec.js` (stale bearer must not reach public tenant-context) | **PASSED** (run with `E2E_BASE_URL=http://sveea.lvh.me:5173` — the test asserts tenant branding and cannot run against the default localhost baseURL) |
| `e2e/authenticated/hospital-owner-auth.spec.js` (login → dashboard → refresh → logout) | **BLOCKED** — skipped: `HMS_E2E_OWNER_EMAIL`/`PASSWORD` not set |
| `e2e/authenticated/tenant-isolation.spec.js` | **BLOCKED** — skipped: credentials not set |
| `e2e/authenticated/super-admin-auth.spec.js`, `super-admin-dashboard.spec.js` | **BLOCKED** — skipped: credentials not set |

Run config: `E2E_SKIP_WEBSERVER=1`, `--project=chromium`, `--reporter=line`.

## 16. Remaining issues / blockers

1. **Authenticated E2E BLOCKED:** `HMS_E2E_OWNER_EMAIL`, `HMS_E2E_OWNER_PASSWORD`, `HMS_E2E_SUPER_ADMIN_EMAIL`, `HMS_E2E_SUPER_ADMIN_PASSWORD` are not set in this environment. Real browser login, refresh, logout and SUPER_ADMIN regression in a browser remain unexecuted. To unblock: export the approved variables for an existing account, then run:
   ```powershell
   cd D:\HMS-SaaS\frontend
   $env:E2E_SKIP_WEBSERVER = "1"
   $env:E2E_BASE_URL = "http://sveea.lvh.me:5173"
   npx playwright test e2e/authenticated e2e/tenant-context-public.spec.js --project=chromium --reporter=line
   ```
2. **Tenant-context-public spec is host-dependent** (needs `E2E_BASE_URL` on a tenant host); consider hardcoding the sveea URL in that spec like the authenticated specs do, or documenting the env requirement in `playwright.config.js`.
3. Backend `AuthOrganizationSummary` still omits `slug`; if a future backend change adds it (with approval), the frontend enrichment in `Login.jsx` and the preservation in `session.js` become redundant but harmless.

## 17. Final status

**PARTIALLY VERIFIED**

- PASS: PostgreSQL account/role/tenant verification; backend contract verification; root-cause fix implemented (session slug preservation on refresh); OwnerRoute security matrix unit-tested; Owner Dashboard implemented; unit tests 30/30; build; lint; public tenant-context regression.
- BLOCKED: authenticated real-browser E2E (owner login → dashboard → refresh → logout; SUPER_ADMIN browser regression) pending authorized `HMS_E2E_*` credentials. No completion claim is made for §13's "COMPLETE" criteria items that require live credential verification.
