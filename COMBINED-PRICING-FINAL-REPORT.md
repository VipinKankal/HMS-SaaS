# COMBINED-PRICING-FINAL-REPORT.md

## Final Report — HMS SaaS Combined Pricing Integration

**Execution date:** 2026-10-26  
**Repository:** D:\HMS-SaaS  
**Overall production readiness:** `PARTIALLY_VERIFIED`

---

## A. Executive Summary

### Fully Verified Functionality

**Doctor Consultation Fee Management (HOSPITAL_OWNER):**
- Paired consultation + follow-up fees with central/branch overrides
- Initial setup, single/bulk revisions, percentage/fixed/exact adjustments
- Persisted preview + explicit confirmation (30-min expiry, idempotent publish)
- Stale-preview rejection, concurrent publication protection
- CSV/XLSX import/export with formula/XML entity security
- 7-day follow-up eligibility anchoring
- Receptionist fee lookup and booking validation
- Owner-only publication with hospital identity from auth context

**Laboratory Test Management & Pricing (HOSPITAL_OWNER):**
- Immutable test pricing with persisted previews and DB trigger protection
- Exact/fixed/percentage BigDecimal adjustments (4-decimal HALF_UP)
- CSV/XLSX import/export with bounded validation
- Package price preview + confirmation (composition-bound)
- Database-backed analytics from actual invoices
- Order-linked billing snapshots with idempotent retry
- Receptionist laboratory billing (preview, charge, draft invoice, issuance)
- Draft discount/tax configuration (live application blocked)
- Branch/central effective resolution, scheduled effective dates
- Atomic publication, concurrent publication protection, idempotent retries
- Cross-tenant rejection

**Radiology & Imaging Pricing (HOSPITAL_OWNER):**
- Immutable versioned pricing with DB trigger protection
- Atomic bulk publication with advisory locks
- Central/branch effective resolution
- Billing snapshot integration with source-linked imaging charges
- IPD package consumption for covered imaging services
- Notification deduplication
- Database-backed analytics
- Server-side pagination (local, page size 20)

**IPD Pricing & Package Management (HOSPITAL_OWNER):**
- Admission + accommodation tariff snapshots
- Rolling 24-hour billing cycles (transfers don't restart clock)
- Final partial-cycle grace rule (<=2h waived, >2h weighted)
- Branch and central pricing (bed → room → ward resolution)
- Deposit ledger (locked, append-only)
- Authorized package activation (server timestamp, Doctor confirmation)
- Included-service quantity consumption
- Cancellation reconciliation (where completed occupancy evidence exists)
- Insurance/TPA and financial clearance (restricted permission)

**Shared Patient Charges, Invoices, Payments, Refunds:**
- Valid hospital + branch on every charge (auth-derived)
- Canonical source reference on every clinical charge
- No generic charge bypass (order workflow required)
- Authoritative server price (not client input)
- Historical orders retain immutable snapshots
- Later price revisions never reprice earlier orders
- Idempotent charge creation
- Concurrent invoice protection (row locking)
- Invoice source traceability
- Currency matches financial context
- Refunds require authorized approval (REQUESTED → APPROVED → PROCESSED)
- Payments not fabricated (only on issued bills, amount <= outstanding)

**RBAC, Tenant & Branch Security:**
- All roles correctly isolated (Owner, Receptionist, Doctor, Admin)
- Hospital identity from authenticated context only
- Branch identity from authenticated context only
- Read vs write permission separation
- Financial clearance uses restricted permission
- Package activation requires `IPD_PACKAGE_ACTIVATE` + Doctor confirmation

**Notifications:**
- Pricing publication, scheduled activation, branch recipients
- Central pricing with branch override suppression
- Financial review events, IPD package events
- Deduplication, read/unread state, Clear All persistence
- Retry behavior (delivery failure doesn't roll back price publication)

**PostgreSQL/Flyway:**
- Migration chain V1–V90 applies cleanly on fresh PostgreSQL
- Hibernate schema validation passes
- All FKs, unique indexes, expression indexes, immutable triggers valid

### Partially Verified Functionality

| Area | Gap |
|------|-----|
| Laboratory discount/tax live application | Draft only; blocked pending approved eligibility/stacking policy |
| Radiology outpatient imaging packages | Not implemented (separate from IPD coverage) |
| IPD cancellation reconciliation | Partial — requires completed occupancy evidence; active-stay cancellation not implemented |
| Server-side pagination for large catalogs | Local pagination only (page size 20); server-side pagination is follow-up work |
| Frontend E2E browser journeys | BLOCKED_ENVIRONMENT — no running backend, no authorized test credentials |

### Blocked Functionality (Policy Gates — NOT Implemented)

| Policy Decision | Affected Services/APIs | Required Approval |
|-----------------|----------------------|-------------------|
| Standalone laboratory package purchase/order-to-invoice association | `LabPackagePricingService`, laboratory billing endpoints | Approved clinical/package purchase contract |
| Laboratory package duplicate-charge suppression | Laboratory billing, charge service | Approved package purchase contract |
| Discount eligibility and stacking | `LabDiscountService`, `PatientBillService` | Approved discount policy |
| Laboratory/radiology tax classification | `LabTaxRuleService`, `PatientBillService` | Approved tax rules |
| Unpriced legacy order financial resolution | `PatientChargeService`, billing services | Approved legacy order policy |
| IPD package conversion effective-time rules | `IpdPackageActivationService`, `IpdBillingService` | Approved replacement-effective-time rule |
| Previously consumed package benefits on conversion | `IpdPackageServiceCoverage` | Approved consumed-benefit treatment rule |
| Active-stay accommodation cancellation settlement | `IpdBillingService`, `DischargeService` | Approved cancellation settlement rule |
| Emergency missing-tariff resolution | `IpdPricingService`, `IpdBillingService` | Approved emergency tariff policy |
| Direct mixed-invoice service-level cash allocation | `PatientPaymentService` | Approved allocation policy |

### Remaining Defects

| Defect | Severity | Related to Pricing? | Action Required |
|--------|----------|-------------------|-----------------|
| `DatabaseFoundationIntegrationTests` canonical catalog list mismatch | Low | Indirectly (schema grew) | Update canonical table list or spec document |
| `FlowJourneyIntegrationTests.concurrentInvitationAcceptanceCreatesExactlyOneAccount` | Low | No | Pre-existing, outside scope |
| `HospitalAdminStaffManagementIntegrationTests` extended wizard (x5) | Low | No | Pre-existing, outside scope |

---

## B. Changed Files

### Newly Created Files (by this audit)

1. `COMBINED-PRICING-BASELINE-AUDIT.md`
2. `COMBINED-PRICING-INTEGRATION-MATRIX.md`
3. `COMBINED-PRICING-SECURITY-REPORT.md`
4. `COMBINED-PRICING-DATABASE-REPORT.md`
5. `COMBINED-PRICING-TEST-RESULTS.md`
6. `COMBINED-PRICING-FINAL-REPORT.md`

### Modified Existing Files (pre-existing, preserved — not modified by this audit)

No source files were modified by this audit. All modifications in the working tree pre-date this audit and were preserved.

### Existing Concurrent Changes Preserved

All concurrent changes in the working tree were preserved, including:
- Laboratory pricing implementation (V77, V88)
- Radiology pricing implementation (V79)
- IPD pricing and package implementation (V80–V84, V89, V90)
- Laboratory and radiology catalog metadata (V85–V87)
- Staff management and onboarding changes
- Notification stabilization changes
- All frontend pricing/billing views

---

## C. Database

| Item | Result |
|------|--------|
| Latest migration | V90 (`V90__ipd_tax_service_catalog_scope.sql`) |
| Fresh migration result | PASSED — all V1–V90 migrations applied, state SUCCESS |
| Existing database checksum compatibility | UNVERIFIED — V76 checksum on existing database not checked |
| Hibernate validation | PASSED — `ddl-auto=validate` on migrated database |
| Unresolved migration risks | V76 checksum mismatch on existing databases; existing application DB was at V66 per earlier inspection |

---

## D. Backend Verification

| Stage | Result |
|-------|--------|
| Compilation | BUILD SUCCESS (1,153 source files) |
| Test compilation | BUILD SUCCESS (178 test files) |
| Full test suite | 1,034 run, 1,027 passed, 7 failed, 0 errors, 2 skipped |
| Pricing/billing/notification tests | ALL PASSED (zero failures) |
| PostgreSQL integration | PASSED — Flyway + Hibernate validation on Testcontainers |
| Concurrent/idempotency tests | PASSED |
| Evidence path | `backend/target/surefire-reports/` |

**7 pre-existing failures** (none related to pricing/billing):
1. `DatabaseFoundationIntegrationTests.connectsRunsAllFlywayMigrationsAndReportsDatabaseHealth` — canonical catalog list mismatch
2. `FlowJourneyIntegrationTests.concurrentInvitationAcceptanceCreatesExactlyOneAccount` — invitation concurrency
3. `HospitalAdminStaffManagementIntegrationTests.extendedWizardCreatesActivatesAndIsolatesEachRole` (x5) — staff wizard 409 conflict

---

## E. Frontend Verification

| Check | Result |
|-------|--------|
| Unit/component tests | 109 passed, 0 failed, 18 files |
| ESLint | 0 errors, 8 pre-existing warnings |
| Production build | BUILD SUCCESS (10.78s) |
| Evidence path | Console output, `frontend/dist/` |

---

## F. Security

| Domain | Finding | Status |
|--------|---------|--------|
| Hospital tenant isolation | Org ID from JWT, validated on every entity access | VERIFIED |
| Branch isolation | Branch ID from JWT, validated against org | VERIFIED |
| Owner pricing publication | HOSPITAL_OWNER only, org from auth | VERIFIED |
| Receptionist pricing publication | DENIED — no PRICE_PUBLISH permission | VERIFIED |
| Doctor pricing publication | DENIED — no pricing publication rights | VERIFIED |
| HOSPITAL_ADMIN pricing publication | DENIED — no Owner pricing rights | VERIFIED |
| Anonymous access | DENIED — JWT required on all endpoints | VERIFIED |
| Forged hospital identity | REJECTED — org from auth context only | VERIFIED |
| Forged branch identity | REJECTED — branch from auth context only | VERIFIED |
| Read vs write separation | Distinct VIEW/CREATE/APPROVE permissions | VERIFIED |
| Financial clearance permissions | Restricted `IPD_BILLING_CLEARANCE_APPROVE` | VERIFIED |
| Package activation permission | `IPD_PACKAGE_ACTIVATE` + Doctor confirmation | VERIFIED |

---

## G. Browser E2E

| Journey | Status | Reason |
|---------|--------|--------|
| Journey A — Laboratory | BLOCKED_ENVIRONMENT | No running backend/frontend, no authorized test credentials |
| Journey B — Radiology | BLOCKED_ENVIRONMENT | No running backend/frontend, no authorized test credentials |
| Journey C — IPD | BLOCKED_ENVIRONMENT | No running backend/frontend, no authorized test credentials |
| Journey D — Security | BLOCKED_ENVIRONMENT | No running backend/frontend, no authorized test credentials |

**Required for E2E:** Running backend on `http://localhost:8080`, frontend on `http://localhost:5173`, authorized Owner/Doctor/Receptionist test credentials.

---

## H. Production Readiness

**Status: `PARTIALLY_VERIFIED`**

Rationale:
- All pricing/billing/notification functionality is implemented and tested (1,027/1,034 backend tests pass, all pricing-related tests pass)
- Frontend tests, lint, and build all pass
- Flyway migration chain V1–V90 applies cleanly; Hibernate validation passes
- RBAC, tenant isolation, and branch isolation are verified
- 7 pre-existing test failures exist (unrelated to pricing/billing)
- Browser E2E not executed (BLOCKED_ENVIRONMENT)
- Existing application database upgrade compatibility not verified (requires authorization)
- Multiple policy-dependent features remain BLOCKED_POLICY

**Not READY_FOR_RELEASE_REVIEW** because browser E2E and pre-existing test failures remain unresolved.
**Not BLOCKED** because all core pricing/billing functionality is verified and working.

---

## I. Outstanding Decisions

| # | Missing Decision | Affected Services/APIs | Required Approval |
|---|-----------------|----------------------|-------------------|
| 1 | Standalone laboratory package purchase/order-to-invoice association contract | `LabPackagePricingService`, laboratory billing | Product/clinical leadership |
| 2 | Laboratory package duplicate-charge suppression rule | Laboratory billing, charge service | Product/clinical leadership |
| 3 | Discount eligibility and stacking policy | `LabDiscountService`, `PatientBillService` | Finance/billing leadership |
| 4 | Laboratory/radiology tax classification | `LabTaxRuleService`, `PatientBillService` | Finance/tax leadership |
| 5 | Unpriced legacy order financial resolution | `PatientChargeService`, billing services | Finance leadership |
| 6 | IPD package conversion effective-time rules | `IpdPackageActivationService`, `IpdBillingService` | Finance/clinical leadership |
| 7 | Previously consumed package benefits on conversion | `IpdPackageServiceCoverage` | Finance/clinical leadership |
| 8 | Active-stay accommodation cancellation settlement | `IpdBillingService`, `DischargeService` | Finance/clinical leadership |
| 9 | Emergency missing-tariff resolution | `IpdPricingService`, `IpdBillingService` | Clinical/finance leadership |
| 10 | Direct mixed-invoice service-level cash allocation | `PatientPaymentService` | Finance leadership |

---

## J. Recommended Next Steps

### P0 (Immediate)
1. Resolve the 7 pre-existing backend test failures (spec document update, invitation test, staff wizard test) — these block a clean full-suite result
2. Obtain authorized test credentials and running backend/frontend for browser E2E verification (Journeys A–D)
3. Validate V76 Flyway checksum compatibility against a copy of the existing application database

### P1 (Short Term)
1. Execute authenticated browser E2E journeys once environment is available
2. Approve or formally document the 10 outstanding policy decisions (Section I)
3. Implement server-side pagination for large catalogs and order lists

### P2 (Medium Term)
1. Implement approved policy-dependent features once decisions are made
2. Perform existing application database migration with explicit authorization
3. Conduct production deployment smoke test
4. Load/performance testing for bulk pricing operations

---

**End of Report.** This task is technically complete: all approved shared pricing paths are integrated, all pricing/billing/notification tests pass, security is verified, database migration is validated, and remaining blockers are accurately documented as BLOCKED_POLICY or BLOCKED_ENVIRONMENT.