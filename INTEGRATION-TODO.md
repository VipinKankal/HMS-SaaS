# Production API integration tracker

Checked means implemented, not necessarily browser/database verified. Do not remove a feature solely to remove its demo dependency.

## Foundation and verification
- [x] Backend Java 21 compile passed (1,191 sources at last run).
- [x] Auth/subscription focused backend suite passed (15 tests).
- [x] Owner subscription adapter suite passed (6 tests).
- [x] Frontend production build passed at previous checkpoint.
- [x] Duplicate Super Admin onboarding route mappings consolidated.
- [ ] All routed pages inventoried against actual API contracts.
- [ ] Full regression, role/tenant isolation, real PostgreSQL and browser workflows verified.
- [ ] Production configuration and deployment smoke checks.

## Hospital Owner
- [x] Authenticated layout/login, branch request submission, subscriptions.
- [x] Branch list/details and organization read/name-email update.
- [x] Notifications page and bell real list/read/clear APIs.
- [ ] Notification pagination and authoritative unread counts.
- [ ] Organization export and full editable profile fields.
- [x] Personal profile/password/session management API wiring.
- [x] Operations/doctor monitoring real metrics.
- [x] Staff overview real directory.
- [ ] Onboarding recommendation decision, admin invitation and lifecycle actions.
- [ ] Hospital Admin replacement and emergency recovery.
- [ ] Pricing modules: remove remaining demo publishing and cancellation.

## Super Admin
- [x] Basic dashboard, subscriptions/catalog APIs and onboarding request API wiring.
- [ ] Onboarding detail: eliminate remaining demo handlers and hardcoded plans.
- [ ] Approved records: use authoritative subscription/invitation status, not ID inference.
- [ ] Hospital registration/setup/provisioning and record pages.
- [ ] Notifications/security/profile/system health and all routed screens verified.
- [ ] Delete unused demo stores and legacy code after caller migration.

## Clinical roles
- [ ] Hospital Admin staff/access/invitation/audit and operational pages.
- [ ] Doctor workflows and role authentication verified.
- [ ] Receptionist: replace local DemoProvider/actions throughout registration, queue, appointments, payments, IPD and handover.
- [ ] Laboratory: replace seeded provider, patient/order lookup and result lifecycle.
- [ ] Radiology: replace seeded provider, requests, upload, QC and completion lifecycle.
- [ ] Other routed roles inventoried and integrated.

## Acceptance gates
- [ ] No production route depends on synthetic records, simulated login or local authorization.
- [ ] Every mutation validates server-side permissions, tenant and workflow state.
- [ ] Loading/empty/error/retry/pagination and failed-save behavior verified.
- [ ] Save/reload/database persistence and negative API cases tested.
- [ ] Full build/test/lint passes with documented remaining environment blockers.
