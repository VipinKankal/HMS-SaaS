# HMS SaaS SUPER_ADMIN & Hospital Login Authenticated E2E Verification

Date: 2026-10-19  
Scope: Read-only frontend-to-running-backend verification  
Status: **PARTIALLY VERIFIED** — secure authenticated E2E infrastructure is implemented and public/unauthenticated checks pass; authenticated scenarios are blocked because no explicitly authorized existing-account credentials were available.

## Safety record

No application frontend/backend source was changed. Test-only Playwright files were added. No database record, account, password, session, invitation, hospital, plan, subscription, or configuration was changed. No real invitation was opened with a usable token, accepted, or resent. No commit, push, deployment, or service restart was performed.

## Environment status

| Check | Result | Evidence |
| --- | --- | --- |
| Vite — platform login | PASS | `http://admin.lvh.me:5173/login` returned HTTP 200 and rendered in Chromium. |
| Vite — tenant login | PASS | `http://sveea.lvh.me:5173/login` returned HTTP 200 and rendered in Chromium. |
| Backend health | PASS | `GET http://localhost:8080/actuator/health` returned HTTP 200 with status `UP`. |
| Platform tenant context | PASS | Via Vite proxy, `admin.lvh.me:5173/api/v1/auth/tenant-context` returned HTTP 200 with `tenantHost: false` and `valid: true`. |
| Hospital tenant context | PASS | Via Vite proxy, `sveea.lvh.me:5173/api/v1/auth/tenant-context` returned HTTP 200 with `tenantHost: true`, `valid: true`, and slug `sveea`. |
| Vite-to-backend host forwarding | PASS | The different platform/tenant tenant-context results above demonstrate that the tenant hostname is preserved through `/api` proxying. |
| Explicit process identity | BLOCKED | The current Windows permission context denied `Get-NetTCPConnection`; HTTP/browser reachability confirms a working Vite listener but not its PID. No service was restarted. |

## Authorized credentials assessment

No secure local configuration containing an explicitly authorized existing SUPER_ADMIN or HOSPITAL_OWNER test account was found. The local environment file contains frontend endpoint settings only. Existing E2E bootstrap scripts are intended to provision/bootstrap a test account and therefore were not used against the running shared backend. No password, token, or credential value was printed or used.

Accordingly, the following authenticated workflows are **BLOCKED**, not passed:

| Scenario | Result | Reason |
| --- | --- | --- |
| SUPER_ADMIN valid login/session establishment | BLOCKED | No explicitly authorized existing test account. |
| SUPER_ADMIN dashboard/API data | BLOCKED | Requires authorized session. |
| SUPER_ADMIN refresh/session persistence | BLOCKED | Requires authorized session. |
| SUPER_ADMIN logout/session invalidation | BLOCKED | Requires authorized session. |
| Hospital Owner valid login | BLOCKED | No explicitly authorized existing Hospital Owner account. |
| Platform/hospital authenticated-session isolation | BLOCKED | Requires both authorized account types. |
| Hospital Owner `/access-denied` fallback after login | BLOCKED | Requires authorized Hospital Owner session. |

## Unauthenticated and authorization checks

| Scenario | Result | Evidence |
| --- | --- | --- |
| SUPER_ADMIN login page renders | PASS | Chromium loaded `admin.lvh.me:5173/login`, title `HMS SaaS`. |
| Hospital login page renders | PASS | Chromium loaded `sveea.lvh.me:5173/login`, title `HMS SaaS`. |
| Invitation route loads without consuming token | PASS | Chromium loaded `/accept-invitation` without a token; existing negative test confirms Invalid Link behavior. |
| Protected Super Admin route rejects unauthenticated session | PASS | Browser navigation to `/super-admin/overview` ended at tenant `/login`; no protected dashboard content was exposed. |
| Protected retired internal route rejects unauthenticated session | PASS | Playwright confirmed `/internal/dashboard` redirects to `/login`. |
| Unknown route remains Not Found | PASS | Playwright confirmed `/this-route-does-not-exist` renders Not Found. |
| Unknown invitation token is rejected | PASS | Existing non-mutating negative Playwright test passed. |
| Missing invitation token is rejected | PASS | Existing non-mutating negative Playwright test passed. |

## Dashboard and read-only workflow status

| Workflow | Result | Notes |
| --- | --- | --- |
| Overview dashboard with actual API data | BLOCKED | Requires SUPER_ADMIN login. |
| Hospitals Directory | BLOCKED | Requires SUPER_ADMIN login. |
| Hospital Details and branches | BLOCKED | Requires SUPER_ADMIN login. |
| Plans and subscriptions | BLOCKED | Requires SUPER_ADMIN login. |
| Dashboard navigation and authenticated refresh | BLOCKED | Requires SUPER_ADMIN login. |
| Loading, empty, and API-error states | BLOCKED | Existing test fixtures do not cover these states without an authenticated session. |
| Invitation resend UI | BLOCKED | Viewing safely would require SUPER_ADMIN login; no resend action was attempted. |

## Browser console and network results

A headless Chromium smoke pass navigated to platform login, tenant login, tokenless invitation acceptance, an unauthenticated Super Admin route, and an unknown route.

* Console errors: **0**
* Failed network requests: **0**
* HTTP responses at or above 400 during this pass: **0**
* Protected Super Admin route redirected to login as expected.
* Unknown route stayed at its URL and rendered the Not Found route as expected.

This does not replace authenticated E2E coverage; it is limited to public and unauthenticated behavior.

## Required regression commands

| Command | Result |
| --- | --- |
| `npm test -- --run` | PASS — 2 test files, 13 tests passed. |
| `npm run build` | PASS — 1,737 modules transformed; production build completed successfully. |
| `npx playwright test e2e/flow2-negative.spec.js --project=chromium` | PASS — 4/4 tests passed. |

The Playwright suite was executed with the existing server (`E2E_SKIP_WEBSERVER=1`) and tenant base URL `http://sveea.lvh.me:5173`; it performed no data mutations.

## Authenticated Playwright implementation

The following test-only files were created:

| File | Purpose |
| --- | --- |
| `frontend/e2e/helpers/auth-fixtures.js` | Reads only explicit `HMS_E2E_*` variables, provides UI-login and tenant assertions, and disables trace/video/screenshot capture. No fallback credentials. |
| `frontend/e2e/authenticated/super-admin-auth.spec.js` | Real UI Super Admin login and normal UI logout/protected-route checks. |
| `frontend/e2e/authenticated/super-admin-dashboard.spec.js` | Read-only authenticated overview-to-Hospitals Directory navigation. |
| `frontend/e2e/authenticated/hospital-owner-auth.spec.js` | Real UI `sveea` Hospital Owner login, role/tenant assertions, and `/access-denied` fallback check. |
| `frontend/e2e/authenticated/tenant-isolation.spec.js` | Separate browser contexts for tenant/platform isolation. |

The fixture requires these process-only variables:

```text
HMS_E2E_SUPER_ADMIN_EMAIL
HMS_E2E_SUPER_ADMIN_PASSWORD
HMS_E2E_OWNER_EMAIL
HMS_E2E_OWNER_PASSWORD
```

It does not read browser profiles, password managers, local reports, historical bootstrap credentials, or `.env` values. It does not save Playwright storage state. Each authenticated spec disables traces, video, and screenshots so a credential-bearing failure cannot write a secret into artifacts.

### Authentication-contract verification

Read-only frontend/backend source inspection confirmed:

* UI login posts to `POST /api/v1/auth/login` using `email`, `password`, optional `organizationId`, and optional `mfaCode`.
* The backend derives the hospital organization from the trusted tenant hostname; a platform login has no tenant organization override.
* The response contains access/refresh tokens, user, organization, role, permission, feature, and branch data; test code never logs or persists token fields.
* The backend exposes `POST /api/v1/auth/refresh` and `POST /api/v1/auth/logout`; the current frontend UI logout clears its in-memory session through the normal Super Admin logout control.
* MFA is optional in the current request DTO. No MFA bypass or disabling mechanism was added.

### Executed authenticated-suite result

`npx playwright test e2e/authenticated --project=chromium` was executed.

| Suite | Result | Reason |
| --- | --- | --- |
| Super Admin UI login/dashboard/logout | SKIPPED | Both required Super Admin environment variables are absent. |
| Hospital Owner UI login on `sveea` | SKIPPED | Both required Hospital Owner environment variables are absent. |
| Cross-context tenant isolation | SKIPPED | Requires both explicitly authorized account pairs. |

Total: **5 skipped, 0 passed, 0 failed**. The skips are intentional safety gates, not successful authenticated verification.

## Defects found

No new functional defect was found in the executed public/unauthenticated coverage. The prior Not Found regression remains fixed, and the explicit `/internal/*` unauthenticated redirect remains intact.

## Recommended next step

For complete authenticated E2E verification, provide an explicitly authorized, existing, non-production SUPER_ADMIN account and an existing HOSPITAL_OWNER account through a secure test-fixture mechanism. Then run read-only browser tests covering login, dashboard data/navigation, refresh, logout, and cross-role isolation. Do not use invitation acceptance, provisioning, resend, or password reset in that verification.
