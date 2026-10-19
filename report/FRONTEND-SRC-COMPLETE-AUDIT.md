# HMS SaaS Frontend `src` Complete Audit

Date: 2026-10-19  
Scope: `D:\HMS-SaaS\frontend\src`  
Mode: read-only audit. No application source, configuration, database record, permission, or backend code was changed by this audit.

## Executive result

The active frontend is now a small hospital-auth shell plus an embedded Super Admin feature. The production build and unit suite pass. The structure is substantially clearer than the historical role-workspace tree, but it still has a split ownership boundary and several dormant files.

* 89 source files in 46 directories were inventoried.
* The active entry point is `src/main.jsx`, not either `src/App.jsx` or `src/platform/super-admin/main.jsx`.
* The active Super Admin integration is `src/modules/ZipSuperAdmin.jsx`, reached through `src/routes/router.jsx`.
* Hospital authentication pages are active under `src/hospital/auth/pages/`.
* The legacy clinical/domain service group has no active runtime consumer after the cleanup.
* The nested `platform/super-admin/lib/` duplicates the root `lib/` layer and has no confirmed active imports in the current route graph.
* One browser regression fails: an unknown URL redirects to `/login`; the current Playwright test expects a visible Not Found page.

The worktree already contained prior restructuring changes before this audit. They were not altered here.

## Runtime route and ownership map

```text
main.jsx
  -> routes/router.jsx
     -> hospital/auth/pages/{Login,ForgotPassword,ResetPassword,AcceptInvitation}
     -> components/{AccessDenied,NotFound,auth/SuperAdminRoute}
     -> modules/ZipSuperAdmin.jsx
        -> platform/super-admin/context/DemoStore.jsx
        -> platform/super-admin/layouts/SuperAdminLayout.jsx
           -> platform/super-admin/app/DashboardRouter.jsx
              -> active Super Admin pages
```

`DashboardRouter.jsx` directly selects `Overview`, `Hospitals`, `CreateHospital`, `HospitalDetails`, `Subscriptions`, `Alerts`, and the generic `LiveDataPage`. It selects `LiveDataPage` for storage, backups, users, analytics, security, settings, and profile.

## Active structure assessment

| Area | Status | Finding | Recommended destination in a later approved refactor |
| --- | --- | --- | --- |
| Root entry and route composition | Keep | `main.jsx` and `routes/router.jsx` are the actual application entry and route registry. | `src/app/` (`main.jsx`, `router.jsx`) |
| Hospital authentication | Keep | Login, password reset, and invitation acceptance are in a coherent feature folder. | retain as `src/features/auth/` or `src/hospital/auth/` |
| Shared root UI | Keep / review | `Button`, `Input`, `AccessDenied`, `NotFound`, auth guard and hooks are current dependencies. `Select` has no confirmed direct import and should be reviewed. | `src/shared/{ui,routing,hooks}/` |
| Root client layer | Keep | Root `lib/` is the current API/session/config/query utility layer, used by auth and Super Admin pages. | `src/shared/lib/` |
| Super Admin platform feature | Keep | It is the active Super Admin product surface. Its ownership is hidden behind `ZipSuperAdmin`, and should become a first-class feature route. | `src/features/super-admin/` |
| Super Admin duplicate clients | Delete candidate | `platform/super-admin/lib/*` duplicates root clients and has no confirmed active import from the active route graph. | remove only after import-graph and targeted runtime verification |
| Legacy alternate Super Admin bootstrap | Delete candidate | `platform/super-admin/main.jsx` and `platform/super-admin/App.jsx` form a second, inactive app bootstrap. | remove after confirming no external/dev entry references them |
| Legacy clinical services | Delete candidate | Appointment, billing, doctor, laboratory, OPD, patient, radiology and user services are not imported by current UI/routes. | remove together with obsolete validation/tests only after approval |
| Retired role guards/hooks | Delete candidate | `RouteGuards.jsx` and `useAuthInit.jsx` have no current imports. | remove after targeted route-guard test review |
| Inactive standalone Super Admin pages | Review before deletion | Several pages are bypassed by `DashboardRouter` in favour of `LiveDataPage`; some may still be retained as future feature implementations. | consolidate into explicit feature pages or remove with product approval |

## Duplicate and outdated-code findings

1. **Two client layers:** root `src/lib/{apiError,axios,config,queryClient,session,utils}.js` is active, while the equivalent `src/platform/super-admin/lib/` layer is a duplicate candidate. The next refactor should make the root/shared layer the only client layer.
2. **Two application bootstraps:** `src/main.jsx` is current; `src/platform/super-admin/main.jsx` and `src/platform/super-admin/App.jsx` are a dormant nested application. `src/App.jsx` is also not the mounted root component.
3. **Generic UI duplication:** root controls (`Button`, `Input`, `Select`) coexist with Super Admin controls (`Btn`, `Field`, `Badge`, `Panel`, etc.). This is not an immediate functional defect, but a later design-system decision should choose a single shared primitive layer where styling requirements truly overlap.
4. **Retired product scope remains as services:** the previous role/clinical portal files were removed from the route surface, but their client service files remain. No current live route imports them.
5. **Patient validation is test-only:** `validations/patient.js` is referenced by `src/__tests__/validation.test.js` and legacy service code, not by an active current page. Keep it only if the removed patient feature is intentionally staged for restoration; otherwise remove it with its obsolete test after separate approval.

## File-by-file inventory

Status definitions: **Keep** = active current runtime or test infrastructure; **Review** = retained code with a plausible product dependency but not selected by current routing; **Delete candidate** = no active runtime entry/import found in this audit. Candidates are recommendations, not deletions.

### Root, routing, tests and shared code

| File | Status | Purpose and observed dependency |
| --- | --- | --- |
| `src/main.jsx` | Keep | Active React bootstrap; mounts router, React Query, toast provider and root CSS. |
| `src/App.jsx` | Delete candidate | Old placeholder app component; not imported by active bootstrap/router. |
| `src/index.css` | Keep | Global stylesheet loaded by `main.jsx`. |
| `src/routes/router.jsx` | Keep | Current route registry for auth, invitation, access-denied and Super Admin. |
| `src/modules/ZipSuperAdmin.jsx` | Keep / move | Active bridge from root router into the Super Admin feature and its store/layout. |
| `src/components/AccessDenied.jsx` | Keep | Active `/access-denied` route. |
| `src/components/NotFound.jsx` | Keep | Declared as root route error element; wildcard currently redirects instead of rendering it. |
| `src/components/Button.jsx` | Keep | Used by active hospital-auth pages. |
| `src/components/Input.jsx` | Keep | Used by active hospital-auth pages. |
| `src/components/Select.jsx` | Review | No confirmed direct active import; name matches in unrelated code are not sufficient evidence of use. |
| `src/components/auth/SuperAdminRoute.jsx` | Keep | Guards active Super Admin routes. |
| `src/components/auth/RouteGuards.jsx` | Delete candidate | Exports old multi-role guards; no current imports found. |
| `src/hooks/useSession.jsx` | Keep | Used by Super Admin guard/integration. |
| `src/hooks/useToast.jsx` | Keep | Used by active auth pages. |
| `src/hooks/useAuthInit.jsx` | Delete candidate | No current imports found. |
| `src/lib/apiError.js` | Keep | Current API error normalization. |
| `src/lib/axios.js` | Keep | Current axios client and validated UUID request-ID generation. |
| `src/lib/config.js` | Keep | Current API/config resolution. |
| `src/lib/queryClient.js` | Keep | Current React Query client. |
| `src/lib/session.js` | Keep | Current client-side session utility. |
| `src/lib/utils.js` | Keep | Shared utility imported by current components/pages. |
| `src/test/setup.js` | Keep | Vitest setup configured in Vite. |
| `src/__tests__/auth.test.js` | Keep | Current auth/unit coverage. |
| `src/__tests__/validation.test.js` | Review | Passes, but covers patient validation not used by current live route surface. |
| `src/validations/patient.js` | Review | Test/legacy-service validation; no active current page import. |

### Hospital authentication feature

| File | Status | Purpose and observed dependency |
| --- | --- | --- |
| `src/hospital/auth/pages/Login.jsx` | Keep | Tenant login UI; calls root auth/client/session utilities and routes Super Admin to the platform feature. |
| `src/hospital/auth/pages/ForgotPassword.jsx` | Keep | Public password-reset request UI. |
| `src/hospital/auth/pages/ResetPassword.jsx` | Keep | Public password reset completion UI. |
| `src/hospital/auth/pages/AcceptInvitation.jsx` | Keep | Public invitation validation and password-setup UI; uses root invitation client. |

### Service layer

| File | Status | Purpose and observed dependency |
| --- | --- | --- |
| `src/services/auth.js` | Keep | Active by login/forgot/reset pages. |
| `src/services/invitation.js` | Keep | Active by invitation acceptance and Super Admin invitation UI. |
| `src/services/organization.js` | Keep | Active Hospital Directory client. |
| `src/services/branch.js` | Keep | Active Super Admin branch/detail workflows. |
| `src/services/plan.js` | Keep | Active plans/subscription workflows. |
| `src/services/subscription.js` | Keep | Active Super Admin subscription workflows. |
| `src/services/company.js` | Keep | Active Super Admin data/UI dependencies. |
| `src/services/hospitalProvisioning.js` | Keep | Active Create Hospital workflow. |
| `src/services/appointment.js` | Delete candidate | No active route/page imports found. |
| `src/services/billing.js` | Delete candidate | No active route/page imports found. |
| `src/services/doctor.js` | Delete candidate | No active route/page imports found; also carries an `appointmentService` export, increasing cleanup risk. |
| `src/services/laboratory.js` | Delete candidate | No active route/page imports found. |
| `src/services/opd.js` | Delete candidate | No active route/page imports found; exports both OPD and clinical clients. |
| `src/services/patient.js` | Delete candidate | No active route/page imports found. |
| `src/services/radiology.js` | Delete candidate | No active route/page imports found. |
| `src/services/user.js` | Delete candidate | No active route/page imports found. |

### Active Super Admin feature

| File(s) | Status | Purpose and observed dependency |
| --- | --- | --- |
| `platform/super-admin/context/DemoStore.jsx` | Keep | Store provider used by `ZipSuperAdmin`. Name should be reconsidered because it is in production runtime. |
| `platform/super-admin/layouts/{Header,Sidebar,SuperAdminLayout}.jsx` | Keep | Active layout components. |
| `platform/super-admin/app/DashboardRouter.jsx` | Keep | Active page switchboard. |
| `platform/super-admin/config/navigation.jsx` | Keep | Active navigation metadata. |
| `platform/super-admin/data/demoData.js` | Review | Used by selected platform UI/data helpers; confirm which data are demonstrative versus API-backed before removal/renaming. |
| `platform/super-admin/utils/formatters.js` | Keep | Formatting helper used by platform UI. |
| `platform/super-admin/index.css` | Keep | Loaded by the active `ZipSuperAdmin` bridge. |
| `platform/super-admin/components/{Badge,Btn,Empty,Field,Meter,MiniSpark,Modal,PageHead,Panel,Stat,Tabs,ui}.jsx` | Keep | Active/reusable Super Admin visual primitives. |
| `platform/super-admin/pages/super-admin/{Overview,Hospitals,CreateHospital,HospitalDetails,Subscriptions,Alerts,LiveDataPage}.jsx` | Keep | Directly selected by active `DashboardRouter`. |
| `platform/super-admin/pages/super-admin/{Analytics,Backups,Profile,Security,Settings,Storage,UsersAndInvitations}.jsx` | Review | Not directly selected by the current switchboard; corresponding keys use `LiveDataPage`. Review product intent before deletion. |
| `platform/super-admin/pages/auth/Login.jsx` | Delete candidate | Superseded by `hospital/auth/pages/Login.jsx`; not part of active root route graph. |
| `platform/super-admin/App.jsx` | Delete candidate | Old alternate Super Admin application root, not mounted by `src/main.jsx`. |
| `platform/super-admin/main.jsx` | Delete candidate | Old alternate bootstrap, not mounted by the actual Vite entry. |
| `platform/super-admin/lib/{apiError,axios,config,queryClient,session,utils}.js` | Delete candidate | Duplicate nested client layer; current pages have been migrated to root shared libraries. Remove only after a targeted import-graph check in the approved refactor. |

## Proposed target structure (proposal only)

```text
src/
  app/
    main.jsx
    router.jsx
    providers.jsx
  features/
    auth/
      pages/
      services/
    super-admin/
      components/
      layouts/
      pages/
      routes/
      services/                 # feature-only adapters, if any
  shared/
    api/
    auth/
    hooks/
    ui/
    utils/
  tests/
```

Suggested move mapping for a future, separately approved change:

| Current | Proposed |
| --- | --- |
| `main.jsx`, `routes/router.jsx` | `app/main.jsx`, `app/router.jsx` |
| `components/*`, `hooks/*`, `lib/*` | `shared/ui`, `shared/hooks`, `shared/api` / `shared/utils` |
| `hospital/auth/*`, `services/auth.js`, `services/invitation.js` | `features/auth/` |
| `modules/ZipSuperAdmin.jsx`, `platform/super-admin/*` | `features/super-admin/` |
| active organization/branch/plan/subscription/provisioning services | `features/super-admin/services/` or narrow shared API modules |

## Validation performed

| Check | Result | Evidence |
| --- | --- | --- |
| Unit tests | PASS | `npm test -- --run`: 2 files, 13 tests passed. |
| Production build | PASS | `npm run build`: 1,737 modules transformed; build completed in 5.43 seconds. |
| Super Admin app-shell | PASS | `GET http://admin.lvh.me:5173/login` returned HTTP 200, `text/html`. |
| Tenant login app-shell | PASS | `GET http://sveea.lvh.me:5173/login` returned HTTP 200, `text/html`. |
| Tenant invitation app-shell | PASS | `GET http://sveea.lvh.me:5173/accept-invitation` returned HTTP 200, `text/html`. No real token was used. |
| Playwright negative paths | PARTIAL | 3/4 passed: no-token invitation rejection, unknown-token unavailable state, and unauthenticated internal-route redirect. |
| Unknown route behavior | FAIL | `e2e/flow2-negative.spec.js` expected visible “Not Found” at `/this-route-does-not-exist`; current router wildcard redirects to `/login`. |
| Authenticated Super Admin flows | BLOCKED | No credentials were supplied; audit rules prohibit modifying accounts or using unknown credentials. |
| Hospital provisioning API integration | BLOCKED | A live submit would create a hospital; only static/source review was performed. |
| Invitation resend/acceptance | BLOCKED | Audit rules prohibit sending or consuming a real invitation. |
| Process identity on 5173 | BLOCKED | HTTP reachability was verified, but `Get-NetTCPConnection` was denied by the current Windows permission context. |

## Defects and recommended next actions

1. **Unknown-route regression — confirmed.** Decide intended policy: either render `NotFound` for unknown public URLs (then update wildcard route) or retain redirect-to-login and update the Playwright expectation. This requires a separate approved code change.
2. **Eliminate duplicate bootstraps and nested client libraries** only after a planned import migration and route smoke tests. Do not bulk-delete based solely on file name.
3. **Separate active and retired service domains.** The clinical services and patient validation remain despite no route consumers. Archive/remove them only with product confirmation that those roles are not returning.
4. **Rename or replace `DemoStore`.** It is active runtime state and its name makes production ownership unclear.
5. **Add authenticated fixture-based browser coverage** for Super Admin overview, Hospital Directory, details/branches, plans/subscriptions, invitation UI, and logout. Fixtures must be explicitly approved and non-mutating.

## Change record for this audit

Changed application source files: none.  
Changed backend/database/configuration: none.  
Created audit artifact: this report only.
