# Owner laboratory pricing implementation report

Date: 2026-10-26. Overall status: **PARTIALLY IMPLEMENTED**; no production-readiness
claim. The test-pricing and individual-investigation billing paths are implemented
and tested. Financial policy and standalone laboratory package billing remain
explicit boundaries below.

## Already existing

- Laboratory catalog/order/sample/result/report workflows, owner layouts/routes,
  shared service_price_versions, audit service, durable notification delivery,
  generic patient billing and doctor-fee infrastructure.
- V73 test-price previews and immutable versions, V75 package/catalog/billing
  foundations, V76 package prices and draft policy tables.
- Concurrent work supplied package catalog entities/services and draft policy
  pages. These were reused; existing admin catalog pages were not rebuilt.
- Existing IPD package coverage was retained, including its integration into lab
  charges. It is distinct from standalone laboratory package ordering.

## Newly implemented

- Server-calculated exact/fixed/percentage bulk adjustments using BigDecimal;
  individual row pricing; old/new/difference previews and explicit publication.
- Effective central/branch prices shown separately from future scope versions;
  category, scope and publisher fields; pending/configured/scheduled filters;
  selection, pagination, initial/revision actions and immutable history.
- Effective-base preview fingerprints, sorted advisory locks, active-catalog
  revalidation and database row locks. Stale publication remains all-or-nothing.
- Bounded CSV/XLSX templates, validation, persisted preview, confirmation and
  current/pending/upcoming/history export.
- Database-backed order/invoice analytics. The existing analytics route now uses
  the actual data component instead of placeholder totals.
- Package catalog reads include unpriced packages. Package pricing now has a
  persisted preview/confirmation flow bound to active composition, included tests,
  current/effective versions and authenticated owner. Prices are append-only.
- Test and package publication/effective events use the existing durable queue;
  deduplication is transactional and recipients are assigned active branch staff.
- Laboratory charges preserve order amounts/version IDs, return the same charge
  on retry, validate branch scope and obtain valid service-master identities.
  Invoice items retain laboratory source IDs. Generic charging cannot bypass the
  laboratory order workflow. Nonzero unapproved laboratory bill adjustments fail.
- Receptionist billing workspace includes laboratory preview, charge confirmation,
  draft invoice creation and explicit invoice issuance.
- Draft discount/tax inputs validate tenant/branch ownership. Live application is
  still blocked; no tax rate or discount approval policy was invented.

## Screen coverage

| Requested function | Implementation |
|---|---|
| Overview, pending setup, all/current tests | Existing owner pricing workspace with summary/filter/table |
| Single/bulk initial pricing and revisions | Row selection, individual/exact/fixed/percentage methods and shared persisted confirmation |
| Package pricing | Existing owner package route, now persisted preview and composition review |
| Discounts and taxes | Existing draft configuration routes; live activation BLOCKED |
| Scheduled changes and version history | Temporal catalog filter and per-test/package history |
| Import/export | Owner workspace CSV/XLSX transfer panel |
| Analytics | Database-backed owner panel and existing analytics route |

These functions reuse the owner workspace rather than create thirteen duplicate
routes. Owner routes: `/hospital-owner/laboratory-pricing`, `/package-pricing`,
`/discounts`, `/tax-rules`, `/pricing-analytics` (the latter four share the
`/hospital-owner` prefix). Receptionist integration is in the existing billing
workspace.

## Database and API

- **V77__laboratory_preview_effective_base.sql:** effective test-price base
  reference on persisted preview rows.
- **V88__laboratory_package_price_previews.sql:** persisted package preview
  operations, effective/scope base references and immutable package-price trigger.
- Latest migration at completion: **V88**. V78 is absent from the existing
  sequence; no historical file was renumbered. Other intervening migrations belong
  to concurrent work and were preserved.
- V71/V72 and doctor-fee implementation were not rewritten by this task. V76's
  initially invalid constraint was corrected externally during the task; this
  report does not attribute that rewrite to this implementation.
- Endpoint contracts, examples and compatibility changes are documented in
  `backend/docs/OWNER-LAB-PRICING-API.md`. All price publication remains owner-only.

## Verified

| Check | Result / evidence |
|---|---|
| Backend compilation plus related unit regressions | **61 passed**, zero failures/errors/skips; `verification/owner-lab/backend-unit-final.log` |
| Disposable PostgreSQL integration | **19 passed**: 10 lab and 9 existing doctor-fee tests; `verification/owner-lab/postgres-integration.log` |
| Full frontend suite | **104 passed**, 18 files; `verification/owner-lab/frontend-all-final.log` |
| Frontend production build | Passed; `verification/owner-lab/frontend-build.log` |
| Targeted frontend lint | Passed; `verification/owner-lab/frontend-lint.log` |

PostgreSQL tests exercise fresh Flyway application, central/future/branch price
resolution, SQL immutability, stale/competing publication, idempotency, tenant/role
denials, catalog deactivation, composition changes, draft policy scope, branch
notification delivery/deduplication, charge snapshots, invoice source references
and actual revenue queries. Tests use authenticated service principals and a
disposable loopback cluster. This is not a browser/JWT login journey.

The original broad frontend attempt had timing failures during concurrent work;
the final single-worker full suite passed. Earlier backend compilation failures
also occurred while overlapping source changes were being written; the final run
compiled the full source and test trees successfully. No unrelated production
module was modified just to suppress those failures. Build output retains Vite's
large-chunk advisory and existing test-runtime warnings.

## Partially implemented / not implemented / blocked

- **PARTIALLY IMPLEMENTED:** Package prices and composition-bound history work.
  **NOT IMPLEMENTED:** standalone laboratory package purchase/order-to-invoice
  linkage and its package-versus-individual-test duplicate suppression. **BLOCKED:**
  no existing clinical/order contract identifies which tests an independent lab
  package purchase covers. Catalog membership must not silently suppress a charge.
- **PARTIALLY IMPLEMENTED:** Discount/tax draft configuration. **BLOCKED:** live
  application requires approved eligibility, stacking, approval and service tax
  treatment. Nonzero ad hoc laboratory invoice adjustments are rejected.
- **BLOCKED:** Unpriced legacy orders have no authorized monetary/version snapshot.
  A policy for their explicit review is needed; they are not silently repriced.
- **PARTIALLY IMPLEMENTED:** Monetary analytics use actual invoices; collection and
  refund attribution is proportional using the existing convention. Direct
  service-level payment allocation does not exist and is not claimed.
- Catalog pagination is currently in the existing frontend architecture; the
  catalog API returns the filtered scope list. Transfer validation/export is
  bounded to 500 rows per file; oversized exports fail without truncation.

## Not verified

- Authenticated browser/JWT end-to-end operation against a running HMS deployment.
- Production/existing-database Flyway checksum compatibility or deployment. Fresh
  migration success does not establish compatibility with an already-applied V76.
- Full Hibernate validation of every unrelated module or the entire backend test
  suite. Applicable laboratory tables/constraints are exercised by PostgreSQL
  integration, with ORM DDL generation disabled.
- External notification provider outages, actual cash allocation by test,
  independent lab-package execution/billing, and concurrent charge retries beyond
  the database uniqueness/advisory-lock implementation and sequential retry test.

## Task files

Backend: LaboratoryPricing, LaboratoryPricingController,
LaboratoryPricingTransfer/Controller, LaboratoryWorkbookReader,
LaboratoryPricingAnalytics/Controller, LaboratoryPricingNotifications,
LabPackagePricingService/Controller, LabPackagePriceRepository,
LabDiscountService, LabTaxRuleService, LabOrderBillingService/Controller,
PatientChargeService and PatientBillService; migrations V77/V88.

Frontend: laboratoryPricing.api.js, billing.api.js, owner LaboratoryPricingPage,
PricingPreview, PricingTransfer, PricingAnalytics, PricingAnalyticsPage,
PackagePricingPage, DiscountsPage, TaxRulesPage, receptionist
LaboratoryBillingPanel and ReceptionistScreenRouter.

Tests: LaboratoryPricingPolicyTest, LaboratoryPricingTransferTest,
LaboratoryBillingSnapshotTest, LaboratoryPricingIntegrationTest and frontend
laboratory owner/package/billing tests. Other working-tree laboratory tests and
doctor-fee tests were retained and exercised in the related regressions.

Documentation: this report, OWNER-LAB-PRICING-AUDIT.md and the API document.
Verification uses `backend/owner-lab-verification.pom.xml` only to isolate build
output from the IDE, and `verification/owner-lab/Invoke-Postgres.ps1` creates and
stops a disposable cluster. Neither changes production application configuration.
