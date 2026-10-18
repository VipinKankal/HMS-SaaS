# SUPER_ADMIN Functional UI Fix Report

Date: 2026-10-18

## Result

The mounted SUPER_ADMIN application is the source imported by `frontend/src/modules/ZipSuperAdmin.jsx` from `frontend/.super-admin-source/frontend/`; it was fixed in place. It is not a separate demo route.

## Root causes and fixes

- Hospital Details was routed to a generic placeholder even though a real `HospitalDetails` view existed. `DashboardRouter` now mounts that view, and directory/overview navigation uses `/super-admin/hospital-details/:organizationId`.
- The details screen was selection-state dependent, so direct UUID navigation was unreliable. It now synchronizes the route UUID with the selected organization, supports UUID copying, shows real organization/branch/subscription/invitation data, and reports inaccessible/missing organizations honestly.
- Overview treated unavailable audit/notification data as empty arrays. The store now calls `/audit-logs` and `/notifications` as optional authorized APIs and records availability separately. The UI displays an unavailable state instead of zero activity when access fails.
- Overview omitted pending subscriptions and used loaded-array lengths in prominent totals. It now uses `PageResponse.totalElements` for organization, branch, plan, and subscription totals; PENDING, ACTIVE, EXPIRED, and PAUSED are distinct.
- FLOW-01 branch display now correctly associates its organization-level subscription (`branchId = null`) with its main branch instead of reporting no plan.
- The prior owner-invitation service import in Hospital Details was one directory short and prevented a production build. The import now resolves to the shared authenticated service.

## Changed files

- `frontend/.super-admin-source/frontend/src/context/DemoStore.jsx`
- `frontend/.super-admin-source/frontend/src/app/DashboardRouter.jsx`
- `frontend/.super-admin-source/frontend/src/pages/super-admin/Overview.jsx`
- `frontend/.super-admin-source/frontend/src/pages/super-admin/Hospitals.jsx`
- `frontend/.super-admin-source/frontend/src/pages/super-admin/HospitalDetails.jsx`

## Frontend/API mapping

| UI area | Authorized backend endpoint |
| --- | --- |
| Directory and details | `GET /api/v1/organizations`, `GET /api/v1/branches` |
| Plans and subscriptions | `GET/POST/PUT/DELETE /api/v1/plans`, `GET/POST /api/v1/subscriptions` |
| Provisioning | `POST /api/v1/super-admin/hospital-provisioning` with `Idempotency-Key` |
| Owner invitation details | `GET /api/v1/invitations?organizationId=…` |
| Audit and alerts | `GET /api/v1/audit-logs`, `GET /api/v1/notifications` |

The provisioning service retains payment-safe behavior: it creates PENDING subscriptions, uses durable idempotency, and queues the owner invitation through the existing after-commit notification/outbox flow. The UI does not activate subscriptions.

## Layout and responsive status

The mounted stylesheet already provides the dark navy sticky sidebar, internal navigation scrolling, desktop/tablet/mobile breakpoints, and mobile drawer behavior. The functional pages continue using the existing responsive grid, `table-scroll`, panel, and form-grid primitives; no disconnected theme was added.

## Verification performed

- `npm run build` in `frontend`: passed (Vite production build).
- `npm test -- --run` in `frontend`: passed — 3 test files, 14 tests.
- `mvn -q -DskipTests compile` in `backend`: passed.

The first build attempt exposed the broken Hospital Details import above; after correction the build passed.

## Not verified live

No authenticated SUPER_ADMIN session, running backend response log, or disposable Gmail recipient was supplied in this run. Therefore browser checks against `localhost:5173`, creation against the supplied test UUID, live delivery, and Gmail SMTP delivery are not claimed as verified. SMTP credentials and invitation tokens were not read or exposed.

## Unsupported or authorization-dependent modules

Storage, backups/recovery, and platform settings remain explicitly unavailable where the backend exposes no corresponding authorized operational API. Audit/alerts now distinguish unavailable from empty. Billing, storage allocation, backup status, and invitation delivery status are not fabricated.

## Production-readiness blockers

- Execute authenticated browser/API tests against a running environment, including direct navigation to `683146b9-53cc-4bd6-9e11-711626c05019` if the account can access it.
- Add mounted-SUPER_ADMIN component/router tests for direct details routes, API-denied optional metrics, and Create Hospital validation/retry states.
- Verify the notification outbox/Gmail delivery with approved disposable credentials outside the provisioning transaction.
