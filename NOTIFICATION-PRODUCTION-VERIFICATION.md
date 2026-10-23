# Notification Production Verification

Date: 2026-10-23

## Role-wise, page-wise integration

| Authenticated role / shell | Shared bell | Shared inbox route | Page coverage |
|---|---|---|---|
| SUPER_ADMIN | `SuperAdminLayout` shared top bar | `/super-admin/alerts` | All `/super-admin/:page` pages and `/super-admin/hospital-details/:organizationId` inherit the same layout. Alerts page uses the shared paginated inbox. |
| HOSPITAL_OWNER | `OwnerLayout` shared top bar | `/hospital-owner/notifications` | Dashboard, Branches, Staff, Organization, Subscriptions, Hospital Admins, Service & Pricing, Reports, Alerts & Notifications, OPD/IPD Monitoring, Doctor Monitoring, Profile & Security. Bell also links to existing `/hospital-owner/alerts` for branch setup/invitation actions. |
| HOSPITAL_ADMIN | `HospitalAdminLayout` shared header | `/hospital-admin/notifications` | Overview, directory/profile, onboarding, invitations, access, roles, departments, shifts, documents, checklist, audit and profile/security. |
| RECEPTIONIST | `ReceptionistLayout` shared header | `/receptionist/notifications` | Dashboard, patient list/detail, registration, appointments, schedule, queue, IPD, billing, worklist, tasks and profile/settings. |
| DOCTOR / other routed staff roles | `StaffHome` shared header | `/staff/notifications` | Doctor dashboard and the current generic staff home route. Receptionists redirect to their dedicated shell. |
| PATIENT | Not integrated | Not applicable | No authenticated patient dashboard/page route exists in the current frontend router. |
| LAB / RADIOLOGY | Uses StaffHome only when authenticated under generic staff routes | `/staff/notifications` | No role-specific lab/radiology dashboard shell exists in the current router. |

Public login, forgot/reset password, invitation acceptance, access-denied and not-found routes do not mount the bell.

## API verification map

- `GET /api/v1/notifications`: paginated authorized in-app records; optional `unreadOnly` filter.
- `GET /api/v1/notifications/unread-count`: aggregate unread/not-cleared count for authenticated user, tenant and branch.
- `POST /api/v1/notifications/{id}/read`, `POST /api/v1/notifications/read-all`, `POST /api/v1/notifications/clear-all`.
- The existing clear migration stores persistent recipient state. Detail, list, count and read-all share filtering rules.

## Tests executed

| Check | Result |
|---|---|
| Backend notification test classes on Java 25 with isolated PostgreSQL | **37 passed, 0 failed, 0 errors, 0 skipped** in the full notification suite with fresh isolated PostgreSQL. Includes V63, clear persistence, account/branch separation, concurrent clear, broadcast read privacy, unread count, clear-aware Mark All Read and private-recipient isolation. |
| Frontend Vitest suite | **41 passed across 5 files**. Includes shared bell backend-count/99+ rendering, notification details and mark-read action. |
| Frontend production build | **Passed**. Vite reports a large JavaScript chunk warning (941.70 kB minified); build output is successful. |
| Targeted ESLint | **0 errors**. Three warnings: router and DemoStore Fast Refresh exports, plus Hospital Admin branch-switcher effect dependencies. |
| Browser E2E across live roles, multiple signed-in devices, reconnect and click-through links | **Not run**. No live authenticated test accounts/browser server context was supplied; API-driven unit/integration coverage ran instead. |

The backend requires Java 25 for the current generated/compiled test classes (class-file version 69); a default Java 21 run failed before executing tests. The successful backend tests used the configured Java 25 JDK and a disposable local PostgreSQL test cluster, not the user's database.

## Real-time and production readiness

- Same-browser tabs synchronize through BroadcastChannel; active inboxes and unread counts refresh every 30 seconds and on focus. This is eventual near-real-time polling, not SSE/WebSocket push.
- The shared generic notification experience is integrated across the routed authenticated shells. Owner onboarding is still an actionable domain feed from its owner APIs, linked from the bell; it is not merged into generic notification rows or the generic unread count.
- No patient-specific route exists, and current backend producer coverage does not include the full requested clinical event catalogue. Do not mark those unimplemented event types as production-ready.
- **Status: shared inbox, persistent clear/read, aggregate count and authenticated shell integration are implemented and verified. Full notification production readiness remains partial** until role-specific domain publishers, owner-action read persistence, real push/scale-out, deep-link metadata and live browser E2E coverage are addressed.
