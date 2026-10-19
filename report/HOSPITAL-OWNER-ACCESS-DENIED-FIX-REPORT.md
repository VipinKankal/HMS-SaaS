# Hospital Owner Access Denied After Successful Login — Fix Report

Date: 2026-10-19  
Status: **Fixed; authenticated execution blocked only by missing authorized fixture**

## Exact root cause

The successful backend login response is an `AuthResponse` containing an `AuthOrganizationSummary`. That organization summary contains `id`, `name`, and `code`, but **does not contain the tenant routing `slug`**.

The new `OwnerRoute` intentionally requires all of the following before allowing `/hospital-owner/dashboard`:

1. an access token;
2. the `HOSPITAL_OWNER` role;
3. an organization slug; and
4. an exact match between that slug and the current tenant hostname.

Because Login stored the raw backend response, `organization.slug` was absent after a successful Owner login. The guard therefore correctly chose its failure branch and redirected to `/access-denied`. The problem was not a failed password, failed tenant context, or missing Owner route.

## Fix

`src/hospital/auth/pages/Login.jsx` now adds the already backend-verified tenant-context slug to the in-memory/tab session organization before calling `setAuthenticatedSession`:

* Tenant context is loaded from the public backend endpoint using the actual tenant hostname.
* Login is disabled while tenant context is loading.
* The backend login itself remains tenant-bound by `TenantHostResolver.requireKnownOrganizationForLogin`.
* The code preserves the backend-issued organization id/name/code and adds only the missing routing slug.

This gives `OwnerRoute` the exact identity it needs to compare the session organization to `sveea.lvh.me`.

## Changed files

| File | Change |
| --- | --- |
| `frontend/src/hospital/auth/pages/Login.jsx` | Enriches an authenticated tenant session with the verified `tenant.slug` before role routing and session storage. |

The Owner dashboard/route files were already present and were reused:

* `src/hospital/roles/hospital-owner/pages/OwnerDashboard.jsx`
* `src/hospital/roles/hospital-owner/routes/OwnerRoute.jsx`

No backend file, database record, role, user, password, invitation, or API contract was changed.

## Role and tenant validation

| Control | Result |
| --- | --- |
| Backend login role representation | Confirmed — `AuthService` builds roles from the resolved access context, including `HOSPITAL_OWNER` when assigned. |
| Post-login Owner routing | Fixed — role `HOSPITAL_OWNER` now selects `/hospital-owner/dashboard`. |
| Owner-only guard | Preserved — missing token redirects to `/login`; missing Owner role or tenant mismatch redirects to `/access-denied`. |
| Tenant binding | Preserved — Owner route compares session organization slug against the exact current `*.lvh.me` hostname. |
| SUPER_ADMIN | Preserved — Super Admin continues to route to `/super-admin/overview` and remains protected by `SuperAdminRoute`. |
| Other hospital roles | Preserved — they still route to `/access-denied`. |

## Verification

| Test | Result |
| --- | --- |
| Tenant context without Authorization | PASS — HTTP 200 and `sveea` valid tenant response. |
| Stale bearer token tenant-context regression | PASS — public call skips Authorization and returns HTTP 200. |
| `npm test -- --run` | PASS — 2 files, 15 tests. |
| `npm run build` | PASS — 1,739 modules transformed. |
| Non-mutating Playwright tests | PASS — 5/5, including tenant-context stale-session regression and routing security checks. |
| Unauthenticated Owner Dashboard route | PASS from previous Chromium smoke check — redirects to `/login`. |
| Real Owner login -> dashboard | BLOCKED — no explicitly authorized existing HOSPITAL_OWNER credentials were supplied. |
| Owner refresh/logout and wrong-role/wrong-tenant browser checks | BLOCKED — require the same authorized fixture or separate authorized non-Owner fixture. |

## Remaining blocker

Set the approved `HMS_E2E_OWNER_EMAIL` and `HMS_E2E_OWNER_PASSWORD` environment variables for an existing `sveea` Owner account, then run the credential-gated authenticated Playwright suite. This will execute real UI login, verify the dashboard landing/refresh/logout, and verify role/tenant isolation without modifying any records.

## Security confirmation

No token, password, user identifier, or organization identifier was hardcoded or logged. Backend RBAC and bearer-token validation were not weakened. The slug comes from the existing backend tenant-context response for the current host and is paired with the backend-issued authenticated organization response.
