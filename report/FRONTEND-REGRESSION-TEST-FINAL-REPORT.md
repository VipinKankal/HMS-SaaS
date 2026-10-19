# Frontend Regression Test Final Report

Date: 2026-10-19

## Results

| Area / test | Status | Evidence |
| --- | --- | --- |
| Frontend unit tests | PASS | Vitest: 2 files, 13 tests passed |
| Production build | PASS | `npm run build` completed successfully |
| Tenant context | PASS | `GET http://sveea.lvh.me:5173/api/v1/auth/tenant-context` → HTTP 200; valid tenant slug `sveea` |
| Admin login shell | PASS (shell) | `http://admin.lvh.me:5173/login` → HTTP 200 |
| Hospital login shell | PASS (shell) | `http://sveea.lvh.me:5173/login` → HTTP 200 |
| Forgot/reset shells | PASS (shell) | `/forgot-password`, `/reset-password` → HTTP 200; no mail sent |
| Invitation page shell | PASS (shell) | `/accept-invitation` → HTTP 200; no real token used |
| Invitation without token | PASS | Playwright negative test passed |
| Unknown invitation token | PASS | Playwright negative test passed; no real token used |
| Unauthenticated removed internal route | PASS | Playwright confirms redirect to `/login` |
| Unknown route renders Not Found | FAIL | Playwright expected Not Found but app redirected to login |
| Full Super Admin login/dashboard/directory/details/plans/subscriptions | BLOCKED | No credentials were supplied; read-only task prohibits guessing or submitting credentials |
| Provisioning/resend UI/API | BLOCKED | Existing E2E tests create plans/hospitals/invitations and are mutating |
| Real invitation validation/acceptance | BLOCKED | No real token used; acceptance prohibited |
| Hospital role fallback after login | BLOCKED | Requires real hospital credentials; no credentials supplied |

## Playwright execution

Ran only non-mutating `e2e/flow2-negative.spec.js` against `http://sveea.lvh.me:5173`.

- 3 passed
- 1 failed
- Browser test output did not report console errors.

The mutating FLOW-01 onboarding and FLOW-02 owner/admin/staff suites were intentionally not run because they create plans, organizations, accounts, and invitations against the live backend.

## Actual defect

`/this-route-does-not-exist` does not render the existing Not Found page. The root router wildcard currently redirects to `/login`, causing the non-mutating Playwright expectation to fail. This is a frontend routing regression introduced by the cleanup/router structure and should be corrected in a separate authorized implementation task by restoring the Not Found fallback.

## Notes

HTTP 200 route checks establish Vite app-shell availability only; they are not authenticated browser E2E success. No source, backend, database, configuration, permission, invitation, or hospital record was changed during this verification.
