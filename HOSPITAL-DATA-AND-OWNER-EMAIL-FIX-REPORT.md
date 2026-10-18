# Hospital data and owner email fix report

## Root causes

1. The mounted Super Admin UI is `frontend/.super-admin-source`, imported by `ZipSuperAdmin.jsx`. Its store made eight parallel calls and treated *any* rejected call as a directory failure. Tenant-scoped notifications/users/audit calls can correctly reject a SUPER_ADMIN without an organization context, producing the misleading “Some platform data…” message even when organizations loaded.
2. The detail page was a demo-only screen: it substituted organization `code` for `slug`, showed invented storage/billing data, hid the organization-level FLOW-01 subscription behind “No active plan”, and did not call the real invitation API.

## Implemented fixes

- Directory refresh now depends only on authorized organization, branch, plan, and subscription endpoints. Optional profile loading does not invalidate the directory.
- Organization API responses expose the persisted tenant slug (with a source-compatible DTO constructor for older callers).
- Main branches in FLOW-01 inherit the visible organization subscription for display; pending selected plans are displayed instead of “No active plan”.
- Replaced the demo Hospital Details screen with real API-derived organization, branch, subscription, and invitation data. Unsupported billing/storage/delivery fields are explicitly identified as unavailable rather than fabricated.
- Login URL is derived from the organization slug and local tenant URL configuration; legacy organizations without a slug are identified clearly.
- Removed the hard-coded “DEMO MODE” and “Static preview” labels from the mounted shell.

## Owner invitation and delivery

The existing atomic provisioning path persists the owner invitation and durable notification before commit, then dispatches after commit. Subscription status remains `PENDING`; this change does not activate paid entitlements. Invitation list now shows actual invitation state/timestamps. The current invitation API does not expose per-invitation notification delivery status, so the UI correctly labels it unavailable rather than claiming sent/failed.

Gmail delivery was not verified in this session: `HMS_MAIL_PASSWORD` is unavailable and no disposable recipient was supplied. Gmail TCP port 587 was previously reachable; authentication, queue-to-`SENT`, and mailbox receipt remain unverified.

## Tests executed

| Test | Result |
|---|---|
| `mvn -q -DskipTests compile` | Passed |
| `npm run build` | Passed |
| Earlier focused invitation/notification tests | Passed |

PostgreSQL integration, real SMTP receipt, browser E2E, invitation acceptance through a live tenant hostname, and FLOW-01/FLOW-02 against a running database were not run because no isolated database, local hosts mapping, disposable recipient, or Gmail app-password environment variable was available.

## Changed files

- `backend/src/main/java/com/hms/organization/dto/response/OrganizationResponse.java`
- `backend/src/main/java/com/hms/organization/mapper/OrganizationMapper.java`
- `frontend/.super-admin-source/frontend/src/context/DemoStore.jsx`
- `frontend/.super-admin-source/frontend/src/pages/super-admin/HospitalDetails.jsx`
- `frontend/.super-admin-source/frontend/src/layouts/Header.jsx`
- `frontend/.super-admin-source/frontend/src/layouts/Sidebar.jsx`
