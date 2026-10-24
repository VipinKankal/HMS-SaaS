# Receptionist Portal Integration Report

**Date:** 2026-10-24  
**Scope:** Replace the Receptionist UI entry point using the supplied ZIP design, retaining the existing HMS SaaS authentication, APIs, business rules and shared notification system.

## Status

**Partially implemented; core shell and supported screens are integrated.** The ZIP is a 50-screen visual prototype with in-memory fixture data and no backend/auth integration. Its mock application was not copied into production. The new Receptionist routes and shell are active, reuse existing real API-backed pages where a compatible workflow exists, and render an explicit unavailable state for workflows that cannot safely be supported with the current backend contract/permissions. This is not a claim that all 50 screens or authenticated workflows are complete.

## ZIP inspection

The ZIP was extracted for inspection to `.tmp-receptionist-zip/hms-receptionist-demo` and contains `src/App.jsx`, `src/data/screens.js`, fixtures, shared UI components, styles and a built demo. It groups **50 routed screens** across Authentication/Branch Context, Dashboard, Patients, Registration, Appointments, Live Queue, IPD, Billing, Tasks/Handover, Reports, and Profile/Settings. The demo uses hardcoded people, appointments, beds, invoices and tasks; local React state simulates saves and login. These fixtures and fake actions were not wired into the live application.

## Implementation

- Replaced the Receptionist router entry with a single authenticated `ReceptionistRoute` → `ReceptionistLayout` → `ReceptionistScreenRouter` portal.
- Added a ZIP-derived 50-screen route catalogue and workflow navigation/tabs. Legacy receptionist URLs redirect into canonical screens; they do not open a second legacy shell.
- Added the ZIP-inspired responsive navy sidebar, header, branch context, search, user area and workflow styling, while retaining actual session handling and the shared `NotificationBell`/Inbox.
- Connected compatible screens to existing live Receptionist pages and services. Corrected patient search to send the backend-supported `q` parameter.
- Kept unsupported actions out of the mock flow. No backend code, migrations, or database data were changed.
- Existing page/component modules are reused as content adapters, so files such as patient, appointment and billing pages remain in the tree. The old standalone layout/route entry is no longer the active portal.

### Files changed

- `frontend/src/app/router.jsx`
- `frontend/src/roles/receptionist/layouts/ReceptionistLayout.jsx`
- `frontend/src/roles/receptionist/ReceptionistScreenRouter.jsx` (new)
- `frontend/src/roles/receptionist/screens.js` (new)
- `frontend/src/roles/receptionist/patients/PatientsPage.jsx`
- `frontend/src/styles/index.css`
- `frontend/tailwind.config.js`
- `RECEPTIONIST-PORTAL-IMPLEMENTATION-REPORT.md` (this report)

No backend files or migrations were modified.

## Screen/API integration matrix

| ZIP screen group | Integrated behavior | Status / limitation |
|---|---|---|
| Authentication & branch context | Existing protected Receptionist route and authenticated session/branch context | Demo login is intentionally not reproduced. |
| Dashboard, daily worklist | Existing dashboard and worklist components | Uses live APIs already consumed by those pages; not every ZIP dashboard widget is implemented. |
| Patient directory, lookup, profile, visits/tokens, documents, IPD history | Existing patient search/profile and queue/IPD views | Existing APIs reused; screen-specific views are adapted to current available pages. Patient IDs are passed in navigation state, so a direct refresh of a profile route cannot restore selection. |
| Registration, identity documents, confirmation | Existing registration page and receptionist registration API | API-backed registration retained; separate document-upload workflow is not established by this integration. |
| Appointments, booking, schedule, details, reschedule/cancel | Existing appointment and schedule pages | Appointment list/create/status operations use existing contracts. The backend has no slot-availability contract equivalent to the ZIP demo. |
| Live queue, token details/reprint, queue controls/history | Existing queue page | Uses existing queue data/actions; separate print/reprint and historical filters are not fully implemented. |
| IPD overview, advice, emergency intake, discharge queue/details/history | Existing IPD page | Existing admissions/clearance views reused. New-admission creation is unavailable because a valid doctor-authored admission advice and the existing permission checks are required; emergency intake does not bypass this. |
| Bed board, assignment, transfer | Explicit unavailable screen | Bed/room/ward list services do not demonstrate the required receptionist authorization and branch scoping. Bed assignment is not exposed until those contracts are safe. Existing transfer permissions also distinguish request creation from approval. |
| Billing overview, collection, receipts, deposits | Existing billing page | Reused with existing permission limits. Receptionist role permissions do not align with some patient-billing/payment endpoints; successful role-authorized end-to-end actions are not claimed. |
| Invoice creation, refunds | Explicit unavailable screen | Current invoice/refund permission contracts do not safely authorize the receptionist role. |
| Tasks, task detail, handover/history | Existing task page | Existing task/handover APIs reused where available; ZIP-specific assignment and acknowledgement views are partial. |
| Operational/OPD/IPD/collection reports | Explicit unavailable screen | No verified receptionist-scoped reporting API was identified for these screens. |
| Profile, shift, security, preferences | Existing profile page; notification preferences explicitly unavailable | Profile page is reused. Password/MFA/session controls and persisted notification preferences are not fabricated. Notifications themselves use the shared notification center. |

These statuses describe portal integration, not backend feature deletion. The page catalogue intentionally retains ZIP screen names to make unfinished screens visible for follow-up.

## Backend/API and security findings

- Reused existing receptionist registration, patient, appointment, queue, IPD, billing, task/handover and shared notification clients where present. No new endpoint was invented.
- The dedicated patient registration endpoint is `POST /api/v1/receptionist/patient-registration`; existing patient and appointment contracts are under `/api/v1/patients` and `/api/v1/appointments`.
- Existing IPD admission contracts are under `/api/v1/admissions`; service checks require receptionist admission permission and doctor-authored advice for request creation/submission. Medical discharge finalization remains permission-controlled.
- Bed, room and ward GET endpoints were not integrated: inspection did not establish safe receptionist authorization plus branch-level filtering for their list services.
- Some billing/payment/refund endpoints require permission codes that do not match the default Receptionist role grants. This integration does not relax backend permissions to make a button work.
- Existing patient list/profile behavior is organization-scoped in places rather than explicitly branch-scoped. Do not treat the frontend branch chip as a substitute for server-side branch isolation.
- Authenticated API contracts continue to enforce existing backend access checks. The shell renders only within `ReceptionistRoute`; public/unauthenticated routes do not render the bell.

## Verification

| Check | Result |
|---|---|
| `npm run build` | **PASS** (1818 modules; Vite reports existing large JS chunk warning, 938.12 kB). |
| Focused ESLint on changed JSX/JS files | **PASS, 0 errors**; one React Fast Refresh warning in `src/app/router.jsx`. |
| `npm test -- --run` | **PASS:** 5 files, 41 tests. Needed to run outside sandbox because esbuild spawn was denied (`EPERM`). |
| Backend `ReceptionistPatientRegistrationServiceTest` with disposable PostgreSQL runner | **PASS:** 10 tests, 0 failures/errors, using installed Java 25. Default Java 21 could not load existing class files (class version 69), so the test was rerun with Java 25. |
| Playwright `structure-refactor-smoke.spec.js` | **PASS:** 9 anonymous-route and wrong-role checks, including Receptionist routes. Vite logged expected connection-refused messages for `/api/v1/auth/tenant-context` because the backend was not running. |
| Authenticated receptionist workflow E2E / visual ZIP comparison | **NOT RUN:** no browser session was open and no receptionist test credentials/live backend were available to this run. |
| Full project lint | **KNOWN FAILS outside this change:** earlier run reported four errors in `OwnerBranches.jsx`, `OwnerManagementPages.jsx`, and `BranchActionDialogs.jsx`; focused lint of changed files has no errors. |

## Remaining work

1. Implement or safely expose bed/room/ward list and assignment APIs with receptionist RBAC and organization/branch checks before activating bed workflows.
2. Resolve receptionist billing/payment/refund permission contract mismatches with an explicit backend authorization review; do not grant broad patient billing permissions as a UI workaround.
3. Add/verify scoped report APIs, document upload support, shift/handover detail actions, appointment slot availability, and token printing where they are approved workflows.
4. Add Receptionist-specific component/E2E tests using an isolated backend and test user, then perform screenshot comparison at desktop and mobile viewports.
5. Improve profile deep-link refresh by adding an authorized patient lookup mechanism that does not put patient identifiers in the URL or persist sensitive identifiers insecurely.

**Production readiness:** the portal shell and the verified existing Receptionist workflows build and pass current unit/security route checks. Full ZIP parity and authenticated end-to-end readiness remain **partial** until the items above are resolved and verified.
