# HMS SaaS Frontend Safe Cleanup & Architecture Restructuring — Final Report

Date: 2026-10-19  
Frontend: `D:\HMS-SaaS\frontend`  
Status: **COMPLETE — verified with non-mutating checks**

## Scope and safeguards

This implementation used the existing source-audit findings and made targeted frontend-only changes. No backend source, PostgreSQL data, `.env` file, credential, API contract, Git branch, commit, push, or deployment was changed. No mutating Playwright/onboarding/invitation test was run.

The repository was already dirty before this implementation because of earlier frontend cleanup work. No existing uncommitted work was reset or discarded.

## Backup and baseline

* Backup: `D:\HMS-SaaS\backups\frontend-pre-safe-restructure-20261019-131958.zip`
* Backup validation: ZIP was created successfully and is non-empty (172,126 bytes).
* Backup excludes `node_modules`, `dist`, Playwright reports, and test-result artifacts.
* Baseline source inventory: 89 files under `src`.
* Baseline tests: 2 files / 13 tests passed.
* Baseline production build: passed, 1,737 modules transformed.

## Architecture outcome

### Before

```text
src/
  main.jsx
  routes/router.jsx
  modules/ZipSuperAdmin.jsx
  platform/super-admin/app/DashboardRouter.jsx
  platform/super-admin/index.css
  platform/super-admin/lib/            # inactive duplicate API/session layer
  App.jsx                              # inactive placeholder bootstrap
  platform/super-admin/{App,main}.jsx  # inactive alternate bootstrap
```

### After

```text
src/
  app/
    main.jsx
    router.jsx
  hospital/
    auth/pages/
      Login.jsx
      ForgotPassword.jsx
      ResetPassword.jsx
      AcceptInvitation.jsx
  platform/
    super-admin/
      SuperAdminFeature.jsx
      components/
      config/
      context/
      data/
      layouts/
      pages/
      routes/DashboardRouter.jsx
      styles/index.css
      utils/
  components/
  hooks/
  lib/                                 # single canonical API/session/query layer
  services/                            # retained reusable clinical/domain clients
```

The structure now makes the active runtime composition explicit:

```text
app/main.jsx -> app/router.jsx -> SuperAdminFeature.jsx
                              -> hospital auth pages
```

## Changed files

### Moved and renamed

| Previous path | Current path | Reason |
| --- | --- | --- |
| `src/main.jsx` | `src/app/main.jsx` | App layer owns the real Vite React bootstrap. |
| `src/routes/router.jsx` | `src/app/router.jsx` | App layer owns route composition. |
| `src/modules/ZipSuperAdmin.jsx` | `src/platform/super-admin/SuperAdminFeature.jsx` | Replaced misleading bridge name with first-class Super Admin feature ownership. |
| `src/platform/super-admin/app/DashboardRouter.jsx` | `src/platform/super-admin/routes/DashboardRouter.jsx` | Route selection belongs in Super Admin routes. |
| `src/platform/super-admin/index.css` | `src/platform/super-admin/styles/index.css` | Platform styles have explicit ownership. |

### Updated

| File | Change |
| --- | --- |
| `frontend/index.html` | Vite entry updated from `/src/main.jsx` to `/src/app/main.jsx`. |
| `src/app/main.jsx` | Adjusted router, shared query-client, and global-style imports after move. |
| `src/app/router.jsx` | Updated Super Admin feature import; fixed genuine unknown route fallback; retained explicit `/internal/*` login redirect. |
| `src/platform/super-admin/SuperAdminFeature.jsx` | Updated imports after move and exported `SuperAdminFeature`. |
| `src/platform/super-admin/layouts/SuperAdminLayout.jsx` | Updated DashboardRouter import path. |

### Deleted after static import verification

| Deleted path | Reason |
| --- | --- |
| `src/App.jsx` | Inactive placeholder; not referenced by the real Vite entry, route tree, scripts, or tests. |
| `src/platform/super-admin/App.jsx` | Dormant alternate Super Admin application root. |
| `src/platform/super-admin/main.jsx` | Dormant alternate bootstrap. |
| `src/components/auth/RouteGuards.jsx` | Retired multi-role guard exports; no active runtime/test/config import. |
| `src/hooks/useAuthInit.jsx` | No active runtime/test/config import. |
| `src/platform/super-admin/lib/apiError.js` | Duplicate inactive nested API-error helper. |
| `src/platform/super-admin/lib/axios.js` | Duplicate inactive Axios client. |
| `src/platform/super-admin/lib/config.js` | Duplicate inactive configuration helper. |
| `src/platform/super-admin/lib/queryClient.js` | Duplicate inactive React Query client. |
| `src/platform/super-admin/lib/session.js` | Duplicate inactive session store. |
| `src/platform/super-admin/lib/utils.js` | Duplicate inactive utility helper. |

The empty `platform/super-admin/lib` directory was removed after the files above were deleted.

## Intentional retention decisions

The following code was retained because the request prohibits removing potentially reusable Super Admin/clinical work merely to reduce file count:

* All existing Super Admin pages, components, layout, context, data, navigation, and utility files.
* `DemoStore.jsx` and `demoData.js`; both require product-level review before any rename or data-source change.
* `Select.jsx`, `validations/patient.js`, and the passing `validation.test.js` suite.
* Legacy domain clients under `src/services/` for appointment, billing, doctor, laboratory, OPD/clinical, patient, radiology, and user functions. They currently have no route consumer, but remain reusable when hospital role dashboards return.
* Canonical root `src/lib/` files: `axios`, session, config, API errors, React Query, and utility functions. No request header, UUID generation, tenant behavior, token handling, or error normalization was modified.

## Route correction

The former catch-all route redirected every unknown URL to `/login`. It is now split by intent:

* `/internal/*` continues to redirect to `/login`, preserving the known protected/retired internal-route behavior.
* `*` renders the existing `NotFound` component for genuinely unknown URLs.
* `/super-admin`, `/super-admin/:page`, and `/super-admin/hospital-details/:organizationId` retain `SuperAdminRoute` authorization.
* `/access-denied`, hospital login, forgot/reset password, and invitation acceptance routes are unchanged.

This was regression-tested in Chromium.

## Shared client and session verification

The active application bootstrap now imports only the root `src/lib/queryClient`. Static searches found no stale references to the removed `platform/super-admin/lib` directory or the removed alternate bootstraps. The active Super Admin feature continues to use the existing root session hook and root client layer through its pages/services.

No duplicate Axios client, session store, or React Query provider was introduced.

## Verification results

| Check | Result | Evidence |
| --- | --- | --- |
| Baseline unit tests | PASS | 2 files, 13 tests passed before changes. |
| Baseline production build | PASS | 1,737 modules transformed. |
| Post-change unit tests | PASS | `npm test -- --run`: 2 files, 13 tests passed. |
| Post-change production build | PASS | `npm run build`: 1,737 modules transformed; completed in 4.28 seconds. |
| Stale-import scan | PASS | No references to removed alternate bootstraps, old `ZipSuperAdmin`, old DashboardRouter path, or nested client layer. |
| Invitation missing-token negative path | PASS | Chromium Playwright test passed; no invitation was consumed. |
| Invitation unknown-token negative path | PASS | Chromium Playwright test passed; no real token was used. |
| Protected internal route | PASS | `/internal/dashboard` redirects to login when unauthenticated. |
| Unknown route fallback | PASS | `/this-route-does-not-exist` renders Not Found. |
| Non-mutating Playwright suite | PASS | `e2e/flow2-negative.spec.js --project=chromium`: 4/4 passed. |
| Authenticated Super Admin flows | BLOCKED | No credentials were supplied; no account/session mutation was attempted. |
| Hospital provisioning/resend/acceptance | BLOCKED | Explicitly excluded because they mutate live records or consume invitation tokens. |

## SUPER_ADMIN and Hospital Auth preservation

* Super Admin routes preserve the same URLs, authorization guard, store, layout, navigation, page selection, styles, and APIs. No Super Admin UI/content/workflow was redesigned.
* Hospital Login, Forgot Password, Reset Password, and Invitation Acceptance remain at their current URLs and use their existing API clients and session behavior.
* Tenant hostname/Vite configuration was not changed.
* No backend endpoint, DTO, database record, subscription rule, RBAC rule, authentication implementation, or tenant-isolation behavior was changed.

## Remaining risks

1. The live authenticated Super Admin dashboard and Hospital login cannot be conclusively marked browser-E2E passed without safe credentials or dedicated read-only test fixtures.
2. The retained clinical service files remain outside active route coverage. Their future removal should be separately approved only when product confirms that those hospital-role capabilities are no longer planned.
3. `DemoStore` is active runtime code despite its name. Rename it only in a future coordinated refactor with component-level tests.

## Final implementation status

**Complete.** The approved safe restructuring and dead-code cleanup are implemented. Build, unit tests, and the non-mutating browser regression suite pass. No backend, database, secrets, Git history, deployment, or live business workflow was modified.
