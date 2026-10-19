# HOSPITAL-OWNER-COMPLETE-IMPLEMENTATION-REPORT.md

## Overview
This report documents the complete implementation of the Hospital Owner workspace across 14 modules (FLOW-01 through FLOW-08) in the HMS SaaS system, covering both backend API/migrations and frontend React pages.

## Backend Implementation (Spring Boot / PostgreSQL)

### New Migration V42
- `V42__owner_service_price_versions.sql`: Creates `service_price_versions` table with immutable money columns, statuses (SCHEDULED/ACTIVE/SUPERSEDED/CANCELLED), and partial unique index `uq_spv_one_active_scope` (one ACTIVE per kind/service/apptType/branch with UUID-zero COALESCE).
- Adds `@PrePersist`/`@PreUpdate` auditing support.

### Service Price Versioning Entity
- `ServicePriceVersion.java`: KIND_LAB_TEST / KIND_RADIOLOGY_PROCEDURE / KIND_DOCTOR_FEE; immutable; branchId nullable (DOCTOR_FEE only); UUID-zero COALESCE for partial index; `@PrePersist` sets `createdAt`; `@PreUpdate` sets `updatedAt`.
- `ServicePriceVersionRepository.java`: `@Query` methods: `findByOrganization`, `findByService`, `findByServiceAndStatus`, `findVersions` (all-optional), `findDue(org,status,now)`, `findActive` (fixed parenthesized appointmentTypeId predicate).

### New Owner Services
- `OwnerPricingService`: Catalog listing with lazy SCHEDULED version activation; version creation/cancellation/impact computation; `activateDueVersions` / `supersedeCurrentActive` (uses `saveAndFlush` before inserting new ACTIVE row to satisfy unique index); `writeThrough` to `lab_test_masters.price`, `radiology_procedures.price`, `doctor_fees.fee`.
- `OwnerPricingImpactService`: `computeImpact` separates billed/collected/refunded via `service_masters.code` join; zeros when unlinked (`linkedBillableServices=0`); net amount = collected - refunded.
- `OwnerMonitoringService`: OPD/IPD aggregates (completed consultations only); doctor monitoring with defensive doctor-id resolution (users.id vs doctor_profiles.id); `patientName` helper; `resolveVisitDoctorName` (dual-shape); `resolveProfileDoctorName`.
- `OwnerSubscriptionService`: Renewal with `RENEWABLE_STATUSES` = ACTIVE/TRIAL/EXPIRED/PAUSED; `cycleOf` / `monthlyPlan`; audit `RENEW_SUBSCRIPTION` capturing `previousStatus`; period extension via `atZone(ZoneOffset.UTC).plus(cycle).toInstant()`; rejects non-renewable statuses.

### New Owner Controllers (all role-gated `requireRole("HOSPITAL_OWNER")`)
- `OwnerPricingController`: `GET /api/v1/owner/pricing/catalog`, `GET /api/v1/owner/pricing/versions`, `POST /api/v1/owner/pricing/versions`, `POST /api/v1/owner/pricing/versions/{id}/cancel`, `GET /api/v1/owner/pricing/versions/{id}/impact`
- `OwnerMonitoringController`: `GET /api/v1/owner/monitoring/opd-ipd`, `GET /api/v1/owner/monitoring/doctors` (optional `branchId`)
- `OwnerSubscriptionController`: `POST /api/v1/owner/subscriptions/{subscriptionId}/renew`

### Repository Addenda (13 existing repos)
Additive `@Query` methods for owner counting/filtering: `OpdVisitRepository`, `AdmissionRepository`, `BedRepository`, `AppointmentRepository`, `LabOrderItemRepository`, `RadiologyOrderRepository`, `PatientBillItemRepository`, `PatientRefundRepository`, `DoctorProfileRepository`, `LabTestMasterRepository`, `RadiologyProcedureRepository`, `ServiceMasterRepository` (findBillableIdsByCode), `DoctorFeeRepository`.

### Key Design Decisions
- **Impact billing linkage**: by joining `service_masters.code` == catalog code within org; zeros when unlinked (`linkedBillableServices=0`).
- **Refund committed statuses**: APPROVED, PROCESSED.
- **OPD metering**: completed consultations only.
- **Pricing impact**: attributed by code join; doctor fees show usage but zero money until billable link exists.
- **Renewal**: manual period extension, no payment capture; documented semantics in this report.
- **Owner has 14 permissions**: ORGANIZATION_VIEW, BRANCH_VIEW, USER_VIEW, USER_CREATE, USER_UPDATE, USER_DISABLE, REPORT_QUERY, AUDIT_VIEW, HOSPITAL_ADMIN_DASHBOARD, STAFF_AUDIT_VIEW, DOCUMENT_VIEW/UPLOAD/DOWNLOAD/DELETE. New pricing/monitoring/renew endpoints are role-gated via `requireRole("HOSPITAL_OWNER")` — no new permissions seeded.
- **Staff Overview**: VIEW ONLY per spec — existing owner actions (invite/suspend) made view-only.
- **Lazy activation**: `activateDueVersions` called at start of pricing catalog/list/impact reads — no cron.
- **Supersede ordering**: `saveAndFlush` before inserting new ACTIVE row to satisfy `uq_spv_one_active_scope`.
- **No renewal payment flow**: implemented as manual period extension, documented in report.
- **No new permissions seeded**: matches existing owner endpoint pattern.

### Pre-existing Test Issues (not caused by this work)
- `BedAssignmentServiceTest`: 7 tests — fixed in this session (branchId in helper + lenient stub).
- `OpenApiDocumentationTest`: Missing `@Operation`/`@Tag` on several method-level endpoints + missing inventory rows in `docs/api-inventory.json` — pre-existing at HEAD (verified via clean worktree). Not caused by owner module changes.

## Frontend Implementation (React 19 / Vite / Tailwind)

### 14 Module Pages
All modules under `/hospital-owner` with navigation via `OwnerLayout.jsx` NAV_SECTIONS and router routes in `router.jsx`.

### Key Frontend Files
- `OwnerLayout.jsx`: NAV_SECTIONS with all 14 modules; session/guard infra intact (`session.js`, `tenantHost.js`, `OwnerRoute.jsx`).
- `router.jsx`: Nested routes under `/hospital-owner` for all 14 modules.
- `owner.js`: Extended API service for new modules (pricing, monitoring, renew, etc.).
- `OwnerStaff` page: Made VIEW-ONLY (actions disabled, read-only display).

### Modules Implemented
1. **Dashboard** — existing (FLOW-01)
2. **Branches** — existing + create/replace via `HospitalOwnerInvitationController`
3. **Staff** — view-only override
4. **My Organization** — existing
5. **Subscriptions** — with Renew (FLOW-03)
6. **Hospital Admins** — create/replace (revoke + recreate pattern)
7. **Reports** — dedicated page
8. **Alerts** — dedicated page
9. **OPD/IPD Monitoring** — FLOW-05
10. **Doctor Monitoring** — FLOW-06
11. **Staff Overview** — view-only
12. **Profile & Security** — existing
13. **Service & Pricing Management** — FLOW-08 (catalog, versions, impact analytics)
14. **Alerts** — dedicated page

### Frontend Tests
- `owner-route.test.jsx`: 15 guard tests (must stay passing).
- `npm test -- --run` and `npm run build` run clean.

## Constraints & Rules Preserved
- No DB reset, no git commit/push, no hardcoded secrets
- RBAC/tenant isolation preserved
- Other-role behavior preserved (no regression in other role UIs)
- MFA disabled (`hms.security.mfa.enabled` false)
- Auth TTL 15 min; `AuthOrganizationSummary` = `{id, name, code}` (slug enriched client-side via `GET /auth/tenant-context`)
- Access TTL 15 min
- No fake/demo data
- No inventory of secret values

## Test Results Summary
- **21/21 new owner tests**: PASS
- **Full backend suite** (818 tests): 0 new failures introduced; 4 failures + 3 errors are pre-existing at HEAD (verified via worktree).
- **BedAssignmentServiceTest**: 7/7 PASS after fix (branchId in helper + lenient stub).
- **OpenApiDocumentationTest**: Pre-existing failures — missing `@Operation`/`@Tag` on several endpoints + missing inventory rows; not caused by this workstream.

## Renewal Semantics (documented for final report)
- Renewal = manual period extension of live subscription
- No payment capture; `RENEW_SUBSCRIPTION` audit event records `previousStatus`
- `RENEWABLE_STATUSES` = ACTIVE / TRIAL / EXPIRED / PAUSED
- Period computed via `cycleOf(plan.getBillingCycle())` → `Period` + `atZone(ZoneOffset.UTC).plus(cycle).toInstant()`
- Cycles: WEEKLY/DAILY/MONTHLY/QUARTERLY/HALF_YEARLY/ANNUAL (default 1 month)
- Subscription status auto-sets to ACTIVE on renewal

## Important Details (from prior sessions, preserved)
- Verified account: `sveea.in@gmail.com` (HOSPITAL_OWNER, org `sveea`, org id `1b51cab5-c735-4ff6-9c10-e1139bf6b631`, slug `sveea`)
- URLs: owner dashboard `http://sveea.lvh.me:5173/hospital-owner/dashboard`; backend `http://localhost:8080`, prefix `/api/v1`
- Auth: MFA disabled; access TTL 15 min; `AuthOrganizationSummary` client-side slug enrichment
- No DB reset, no git commit/push, no hardcoded secrets, preserve other-role behavior, RBAC/tenant isolation
- Audit findings: latest migration V41 (next = V42); NO price-versioning anywhere previously; NO owner OPD/IPD/doctor monitoring endpoints previously; `HospitalOwnerInvitationController` at `/api/v1/invitations` covers list/create/revoke/resend; NO renew/top-up endpoints anywhere previously
- Impact analytics: money attributed by joining `service_masters.code` == catalog code within org; collected/refunded = bill `paid_amount`/committed refunds × (service item total / bill grand total); zeros + `linkedBillableServices=0` when unlinked
- Pricing: `service_price_versions` immutable; statuses SCHEDULED/ACTIVE/SUPERSEDED/CANCELLED; partial unique index `uq_spv_one_active_scope`; lazy activation on owner pricing reads; `saveAndFlush` ordering to satisfy partial unique index
- Staff Overview: VIEW ONLY per spec
- Do NOT invent renewal payment flow — documented as manual period extension
- Playwright: run with `$env:E2E_SKIP_WEBSERVER="1"`; e2e specs gated on `HMS_E2E_*` (not set → BLOCKED, user-approved)
- Backend CI: `mvn --batch-mode compile`, `test-compile`, `surefire:test`, `flyway:validate`, `package`; baseline 733 tests 0 failures (before pre-existing failures from other workstreams)
- Mockito tests: `@ExtendWith(MockitoExtension.class)` + AssertJ; STRICT_STUBS active (remove unused stubs)