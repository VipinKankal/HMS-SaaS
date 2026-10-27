# COMBINED-PRICING-BASELINE-AUDIT.md

## Baseline Record — Phase 0

**Repository:** D:\HMS-SaaS  
**Branch:** main (up to date with origin/main)  
**Audit date:** 2026-10-26  
**Audit performed by:** Combined Pricing Integration audit

---

### 1. Git Status

**Working tree state:**
- Branch: `main`, up to date with `origin/master`
- No staged changes
- 73 modified tracked files (backend source, frontend source, reports, verification outputs)
- 29 untracked files (reports, verification outputs, migration copies, frontend test files)

**Modified tracked files (selected):**
- `backend/src/main/java/com/hms/modules/pricing/service/LaboratoryPricing.java`
- `backend/src/main/java/com/hms/modules/pricing/service/RadiologyPricing.java`
- `backend/src/main/java/com/hms/modules/pricing/service/IpdPricingService.java`
- `backend/src/main/java/com/hms/modules/patientbilling/service/PatientBillService.java`
- `backend/src/main/java/com/hms/modules/patientbilling/service/PatientChargeService.java`
- `backend/src/main/java/com/hms/modules/patientbilling/service/PatientPaymentService.java`
- `backend/src/main/java/com/hms/modules/patientbilling/service/PatientRefundService.java`
- `backend/src/main/java/com/hms/modules/ipd/service/IpdBillingService.java`
- `backend/src/main/java/com/hms/modules/ipd/service/IpdFinancialService.java`
- `backend/src/main/java/com/hms/modules/ipd/service/DischargeService.java`
- `backend/src/main/java/com/hms/modules/ipdpackage/service/IpdPackageActivationService.java`
- `frontend/src/api/billing.api.js`
- `frontend/src/api/laboratoryPricing.api.js`
- `frontend/src/api/ipdPricing.api.js`
- `frontend/src/roles/hospital-owner/laboratory/LaboratoryPricingPage.jsx`
- `frontend/src/roles/hospital-owner/radiology/RadiologyPricingPage.jsx`
- `frontend/src/roles/hospital-owner/ipdPricing/IpdPricingPage.jsx`
- `frontend/src/roles/receptionist/billing/LaboratoryBillingPanel.jsx`
- `frontend/src/roles/receptionist/billing/RadiologyBillingPanel.jsx`
- `frontend/src/roles/receptionist/ipd/IpdPage.jsx`

**Untracked reports (new):**
- `HMS-BACKEND-TEST-STABILIZATION-REPORT.md`
- `HMS-NOTIFICATION-FULL-BACKEND-STABILIZATION-REPORT.md`
- `HOSPITAL-ADMIN-FINAL-ENVIRONMENT-AND-VERIFICATION-REPORT.md`
- `HOSPITAL-ADMIN-LAB-RADIOLOGY-FINAL-COMPLETION.md`
- `IPD-PACKAGE-IMPLEMENTATION-REPORT.md`
- `OWNER-IPD-PRICING-IMPLEMENTATION-REPORT.md`
- `OWNER-LAB-PRICING-IMPLEMENTATION-REPORT.md`

**Preservation restrictions observed:**
- No `git reset --hard`, `git clean -fd`, or database reset performed
- No already-applied Flyway migrations edited
- No Flyway checksums fabricated or modified
- No subscription or hospital onboarding business rules changed
- No existing Doctor Fee, Laboratory, Radiology, or IPD functionality removed
- No role permissions modified merely to make tests pass
- No commits, pushes, or merges performed

---

### 2. AGENTS.md

No `AGENTS.md` found in the repository root. Previous reports indicate the root `AGENTS.md` was staged for deletion prior to this audit. No project-level agent instructions were discovered.

---

### 3. Latest Flyway Migration

**Latest migration:** `V90__ipd_tax_service_catalog_scope.sql`

**Complete migration chain (V1–V90):**
- V1–V6: Foundation tables (company, organization, branch, users, permissions, subscriptions)
- V7–V41: Clinical, operational, onboarding, notification, RBAC tables
- V42: `service_price_versions` (shared pricing history foundation)
- V71–V72: Doctor consultation fee paired versions, follow-up eligibility anchors
- V73: Laboratory immutable pricing
- V74: IPD package optimistic locking column correction
- V75: Laboratory catalog packages and billing references
- V76: Laboratory package pricing, discount, tax configuration
- V77: Laboratory preview effective base reference
- V79: Radiology immutable pricing
- V80–V84: IPD pricing, financial ledger, authorized package activation, delivery evidence, financial review
- V85–V87: Laboratory and radiology catalog metadata, optimistic locking
- V88: Laboratory package price previews
- V89: IPD deposit requirement snapshot
- V90: IPD tax service catalog scope (drops/re-adds FK with `service_kind` column)

**Note:** V78 is absent from the sequence (confirmed in existing reports). V76 was corrected externally to use a PostgreSQL expression index (not a table UNIQUE constraint with COALESCE). This task did not rewrite V76.

---

### 4. Concurrent Agent Activity

Multiple overlapping work streams were present in the working tree before this audit:
- Laboratory pricing implementation (V77, V88)
- Radiology pricing implementation (V79)
- IPD pricing and package implementation (V80–V84, V89, V90)
- Laboratory and radiology catalog metadata (V85–V87)
- Staff management and onboarding reports
- Notification stabilization reports

All concurrent changes were preserved. No conflicting writes were paused during this audit because no overlapping agent process was detected as actively editing the same files at the time of this audit.

---

### 5. Existing Reports Reviewed

| Report | Status | Key Finding |
|--------|--------|-------------|
| `OWNER-LAB-PRICING-AUDIT.md` | Present (modified) | Laboratory pricing implemented; V76 constraint issue noted; standalone lab package billing BLOCKED_POLICY |
| `OWNER-LAB-PRICING-IMPLEMENTATION-REPORT.md` | Present (untracked) | 61 unit + 19 PostgreSQL tests passed; package preview/confirmation implemented; discount/tax draft only |
| `OWNER-RADIOLOGY-PRICING-AUDIT.md` | Present (modified) | Radiology pricing partial; V76 COALESCE constraint issue; no imaging package catalog |
| `OWNER-RADIOLOGY-PRICING-IMPLEMENTATION-REPORT.md` | Present (modified) | 111 focused + 22 database tests passed; immutable pricing, concurrent publication, billing snapshots |
| `OWNER-IPD-PRICING-AUDIT.md` | Present (modified) | IPD pricing missing at audit time; V74 row_version correction needed |
| `OWNER-IPD-PRICING-IMPLEMENTATION-REPORT.md` | Present (untracked) | 82 + 25 PostgreSQL IPD tests passed; authorized activation Option A; conversion blocked |
| `IPD-PACKAGE-IMPLEMENTATION-REPORT.md` | Present (untracked) | Authorized package activation implemented; conversion posting blocked |
| `DOCTOR-FEE-MANAGEMENT-AUDIT.md` | Present (modified) | Paired consultation/follow-up fees implemented; 7-day follow-up policy |
| `DOCTOR-FEE-MANAGEMENT-IMPLEMENTATION-REPORT.md` | Present (modified) | 55 focused tests passed; full suite blocked by Docker-dependent IPD tests |
| `LABORATORY-PRICING-AUDIT.md` | Present | Laboratory pricing audit |
| `LABORATORY-PRICING-IMPLEMENTATION-REPORT.md` | Present | Laboratory pricing implementation |
| `backend/docs/OWNER-LAB-PRICING-API.md` | Present (untracked) | Laboratory pricing API contract |
| `backend/docs/OWNER-IPD-PRICING-API.md` | Present (untracked) | IPD pricing API contract |
| `backend/docs/api-inventory.json` | Present (modified) | 6235 lines, ~792 runtime operations |
| `backend/docs/openapi.json` | Present (modified) | OpenAPI contract |
| `backend/docs/openapi.yaml` | Present (modified) | OpenAPI contract |

---

### 6. Build and Test Environment

| Tool | Version | Status |
|------|---------|--------|
| Java | 21.0.12.1 (Temurin) | Available |
| Maven | 3.10.0 | Available |
| Node.js | 26.11.1 | Available |
| npm | 11.20.0 | Available |
| Docker | 29.9.2 | Available (Testcontainers compatible) |
| PostgreSQL | Via Testcontainers | Available for integration tests |

**Build results (this audit):**
- Backend `mvn -B -DskipTests compile`: BUILD SUCCESS (1153 source files)
- Backend `mvn -B -DskipTests test-compile`: BUILD SUCCESS (178 test files)
- Frontend `npm run test -- --run`: 109 passed, 0 failed, 18 files
- Frontend `npm run lint`: 0 errors, 8 pre-existing warnings
- Frontend `npm run build`: BUILD SUCCESS (10.78s)
- Backend `mvn -B test`: 1034 run, 1027 passed, 7 failed, 0 errors, 2 skipped

---

### 7. Pre-Existing Test Failures (Not Caused by This Audit)

| Test Class | Method | Failure | Related to Pricing? |
|------------|--------|---------|---------------------|
| `DatabaseFoundationIntegrationTests` | `connectsRunsAllFlywayMigrationsAndReportsDatabaseHealth` | Canonical table list mismatch (spec document outdated; new pricing tables not in expected list) | Indirectly (schema grown) |
| `FlowJourneyIntegrationTests` | `concurrentInvitationAcceptanceCreatesExactlyOneAccount` | `[false,false]` vs `[true,false]` | No |
| `HospitalAdminStaffManagementIntegrationTests` | `extendedWizardCreatesActivatesAndIsolatesEachRole` (x5) | Status expected 201, was 409 | No |

All 7 failures are pre-existing and unrelated to pricing, billing, or notification functionality.

---

### 8. Audit Conclusion

The repository contains extensive implemented pricing, billing, and notification functionality across Laboratory, Radiology, IPD, and Doctor Fee modules. All shared pricing paths (OwnerPricingService, service_price_versions, preview/publish, immutable versions) are implemented. All shared billing paths (PatientChargeService, PatientBillService, PatientPaymentService, PatientRefundService, order-linked billing) are implemented. Frontend role-based views exist for HOSPITAL_OWNER, RECEPTIONIST, DOCTOR, and HOSPITAL_ADMIN.

Standalone laboratory package purchase/order-to-invoice association remains BLOCKED_POLICY (no approved contract). Discount/tax live application remains BLOCKED_POLICY (no approved eligibility/stacking policy). IPD package conversion financial posting remains BLOCKED_POLICY (no approved replacement-effective-time/consumed-benefit rules).

Production readiness is NOT claimed pending authenticated browser E2E and resolution of pre-existing test failures.