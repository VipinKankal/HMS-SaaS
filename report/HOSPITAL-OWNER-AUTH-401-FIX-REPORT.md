# Hospital Owner Login & Tenant Context 401 Fix Report

Date: 2026-10-19  
Status: **Fixed and verified with non-mutating browser tests**

## Exact root cause

`/api/v1/auth/tenant-context` is intentionally a public endpoint. It returns HTTP 200 for `sveea.lvh.me` when no `Authorization` header is present.

The frontend login page used the canonical `apiClient` without request options. Because the newly tab-persisted session could contain a stale access token, the axios request interceptor attached `Authorization: Bearer <stale token>` to the public tenant-context request. Spring Security’s bearer-token processing rejects an invalid bearer token before the `permitAll` controller endpoint is reached, producing HTTP 401.

Evidence from the running system:

| Request | Result |
| --- | --- |
| `GET /api/v1/auth/tenant-context` with no bearer header | HTTP 200; tenant context is valid with slug `sveea`. |
| Same request with an invalid bearer header | HTTP 401. |

The two browser requests observed during local development are consistent with React `StrictMode`, which intentionally re-runs effects in development. This was not a second authentication attempt. The stale bearer header caused each public lookup to fail independently.

## Backend design confirmation

* `AuthController` maps `GET /api/v1/auth/tenant-context`.
* `SecurityFoundationConfig` explicitly lists `/api/v1/auth/tenant-context` under `permitAll`.
* Spring OAuth resource-server bearer processing still validates a supplied bearer token; `permitAll` does not make an invalid bearer token acceptable.
* No backend security configuration was changed.

## Changed files

| File | Change |
| --- | --- |
| `frontend/src/hospital/auth/pages/Login.jsx` | The tenant-context request now passes `skipAuthorization: true` and `skipAuthRefresh: true` to the existing canonical axios client. |
| `frontend/e2e/tenant-context-public.spec.js` | New non-mutating browser regression test that seeds a stale session value, loads tenant login, and verifies tenant context returns HTTP 200 and displays `Tenant: sveea`. Sensitive artifacts are disabled. |

No duplicate axios client, custom token logic, backend endpoint, database record, or authentication bypass was introduced.

## Owner routing and RBAC status

The already implemented Owner route remains in place:

* Successful `HOSPITAL_OWNER` login is routed to `/hospital-owner/dashboard`.
* `OwnerRoute` requires an access token, `HOSPITAL_OWNER` role, session organization slug, and exact tenant-hostname match (`sveea.lvh.me` for the `sveea` organization).
* Other hospital roles retain `/access-denied` fallback.
* SUPER_ADMIN routes retain their existing `SuperAdminRoute` protection.
* The existing tab-scoped session rehydration supports access after refresh when the stored Owner session remains valid; logout clears it.

## Tests and results

| Check | Result |
| --- | --- |
| Running backend health | PASS — HTTP 200 / UP (previous environment check remains valid). |
| Tenant context without Authorization | PASS — HTTP 200. |
| Invalid bearer rejection | PASS — HTTP 401, confirming backend security remains enforced. |
| Stale-token public tenant-context Playwright regression | PASS — HTTP 200 and tenant label rendered. |
| Existing negative Playwright suite | PASS — 4/4. |
| Combined Playwright run | PASS — 5/5. |
| `npm test -- --run` | PASS — 2 files, 15 tests. |
| `npm run build` | PASS — 1,739 modules transformed. |
| Real HOSPITAL_OWNER login/dashboard/refresh/logout | BLOCKED — no explicitly authorized existing Owner credentials were supplied. |
| Cross-role/cross-tenant authenticated checks | BLOCKED — require authorized existing account fixtures. |

## Security notes

* No password, JWT, refresh token, cookie, or invitation token was printed or persisted in Playwright artifacts.
* The regression test uses a deliberately invalid synthetic token string only to prove it is not sent; it does not authenticate or mutate backend data.
* Request-ID generation, token refresh semantics for protected requests, RBAC, tenant isolation, and backend bearer validation are unchanged.

## Remaining action

Provide an explicitly authorized existing `sveea` HOSPITAL_OWNER account through the approved `HMS_E2E_OWNER_EMAIL` and `HMS_E2E_OWNER_PASSWORD` process variables. Then run the credential-gated suite to execute real UI login, dashboard route, refresh, logout, and cross-context isolation checks without accepting invitations or changing data.
