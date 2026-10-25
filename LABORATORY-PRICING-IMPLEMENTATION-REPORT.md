# Laboratory Test Management & Pricing — implementation report

Date: 2026-10-25

## Executive summary

The existing laboratory catalog and order module now has a dedicated owner pricing workflow backed by the shared PostgreSQL price history, a persistent preview/publish operation, branch-aware effective price resolution, and immutable financial version records. Catalog and sample master reads are tenant-scoped, catalog writes require Hospital Admin role, and catalog payloads cannot set price. The work is **PARTIALLY IMPLEMENTED**. Package management, full clinical catalog fields, discounts, verified laboratory tax, actual invoice integration, and broad regression coverage remain incomplete; no claim of end-to-end billing readiness is made.

## Repository audit findings

- **IMPLEMENTED:** Existing `lab_test_masters`, sample types, lab orders/items, samples, results, reports, shared `service_price_versions`, audit service, durable notifications, owner pricing UI, and generic patient charge/invoice services were identified and reused.
- **VERIFIED:** Lab catalog requests previously accepted a price, list queries were not tenant-scoped, and new lab orders copied the mutable catalog price. The generic invoice flow has no authoritative lab order item to service master association.
- **PARTIALLY IMPLEMENTED:** Owner pricing has a separate route and API so the shared owner pricing route cannot bypass the laboratory preview flow.
- **BLOCKED:** Package catalogs, composition versions, package pricing, and package duplicate billing prevention do not exist. The existing IPD package is a separate business concept.
- **BLOCKED:** Discount stacking, eligibility, approval thresholds, and verified tax applicability are not established in repository policy. No new billing rules were invented.
- **RISK:** The existing schema has organization-level tests rather than branch-owned clinical definitions. Catalog ownership remains organization-scoped; branch scope applies to pricing only.

## Implemented modules

- **IMPLEMENTED:** Hospital Admin lab catalog routes retain current API paths. Catalog list/detail operations require a supported clinical/admin role and tenant matching; create/update/status operations require Hospital Admin. Catalog requests with a price are rejected. Sample master listing is tenant-scoped and sample master writes require Hospital Admin.
- **PARTIALLY IMPLEMENTED:** Catalog UI supports search on the visible page, status filters, pagination, create/edit, sample type selection, and active status changes. Category, billing unit, estimated turnaround in hours, and preparation instructions are not all represented as approved normalized catalog fields.
- **IMPLEMENTED:** Owner lab pricing UI supports central or branch scope, selection of multiple tests, individual row amounts, an effective date, reason, confirmation, persisted preview, publish, and history.
- **PARTIALLY IMPLEMENTED:** Bulk price publication is transactional and all-or-nothing, with persisted preview rows, stale preview checks, advisory locks, operation identity, retry-safe publication, and append-only price amounts. Percentage/fixed change methods, file import/export, and branch-summary metrics are not implemented.
- **PARTIALLY IMPLEMENTED:** Optional MRP and selling price are stored; the effective amount is `selling_price` when supplied, otherwise `price`. No legal ceiling is assumed.
- **IMPLEMENTED:** Lab orders now snapshot an effective price version reference when one exists; unpriced orders have a null price snapshot rather than an assumed zero. The price version reference is returned in the order item response.
- **PARTIALLY IMPLEMENTED:** Persisted catalog/pricing events are dispatched through the existing notification service and existing global inbox semantics. A dedicated owner alert filter/view and exhaustive recipient/read/clear integration tests remain outstanding.

## Database migrations

- **IMPLEMENTED:** Added forward-only `V73__laboratory_immutable_pricing.sql`; no historical migration or existing production data was modified.
- **VERIFIED:** A Spring/PostgreSQL test context applied the migration successfully on a disposable local cluster. The migration adds MRP/selling amounts, operation and preview-row tables, lab order price-version references, event deduplication records, partial uniqueness constraints, and a trigger preventing mutation/deletion of new published laboratory versions.
- **PARTIALLY IMPLEMENTED:** Database schema does not yet include normalized category/unit masters, package composition structures, or invoice references to laboratory order items.

## Backend APIs and security

- **IMPLEMENTED:** `/api/v1/laboratory/pricing` provides owner catalog, preview, publish, history, and authenticated effective-price endpoints.
- **IMPLEMENTED:** Price resolution occurs on the server, selects the latest applicable branch price first, and falls back to the latest applicable central price. Future versions are filtered by effective date and therefore do not suppress a current central rate.
- **IMPLEMENTED:** Publish checks the authenticated owner and organization, verifies branch/test scope, rechecks each row against its preview base version, locks affected test scopes, writes all versions in one transaction, audits publication, and returns the persisted operation ID.
- **PARTIALLY IMPLEMENTED:** Existing clinical roles may resolve prices only for their trusted authenticated branch context. Owner branch IDs are checked against the owner’s organization.
- **NOT IMPLEMENTED:** Formal permission catalog additions and specific assigned-branch checks beyond the trusted current branch context have not been added for lab catalog administration.

## Frontend routes/pages

- **IMPLEMENTED:** `/hospital-admin/laboratory-catalog` and `/hospital-owner/laboratory-pricing` are integrated into existing layouts and navigation.
- **PARTIALLY IMPLEMENTED:** Loading, empty, error, preview, confirmation, history, and query invalidation states exist. Dedicated tabs for bulk revision methods, discounts/tax, analytics, and dedicated pricing notifications are still absent.

## Verification

- **VERIFIED:** Clean isolated backend compile with Java 25 succeeded.
- **VERIFIED:** Targeted backend run succeeded: 11 lab/order/unit tests, 0 failures, 0 errors. A separate disposable PostgreSQL-backed run passed all 9 existing doctor pricing integration tests plus the lab money validation test; the same context applied V73 successfully.
- **VERIFIED:** Frontend production build succeeded. Vite emitted its existing large-chunk advisory.
- **VERIFIED:** Frontend test suite passed: 11 files, 87 tests.
- **PARTIALLY VERIFIED:** `npm run lint` reports four errors in existing JSX text quoting (`OwnerBranches.jsx`, `OwnerManagementPages.jsx`, and `BranchActionDialogs.jsx`) plus eight warnings. No new pricing page errors were reported.
- **NOT VERIFIED:** Full backend regression, end-to-end UI behavior against a running HMS deployment, pricing publication integration tests for laboratory-specific central/override/concurrency cases, and production-database migration application.

## Billing, packages, and policies

- **BLOCKED:** Lab order-item charges are not connected to `PatientCharge`/`PatientBill`; no invoice snapshot or persistent duplicate-charge constraint links a bill line to a lab order item. Existing invoices remain untouched.
- **NOT IMPLEMENTED:** Laboratory package catalog, composition revision history, composition-bound package pricing, package billing deduplication, and package screens.
- **BLOCKED:** Discount rule publication/application requires approved stacking, eligibility, and approval rules.
- **BLOCKED:** Laboratory tax publication/application requires verified service-specific tax treatment. Existing generic bill tax inputs are not treated as a laboratory tax policy.
- **NOT IMPLEMENTED:** Actual-billing-based laboratory volume/revenue analytics, CSV/Excel transfer, percentage/fixed bulk adjustment, and scheduled activation-specific notification coverage.

## Modified files

- `LABORATORY-PRICING-AUDIT.md`
- `LABORATORY-PRICING-IMPLEMENTATION-REPORT.md`
- `backend/src/main/resources/db/migration/V73__laboratory_immutable_pricing.sql`
- `backend/src/main/java/com/hms/modules/pricing/service/LaboratoryPricing.java`
- `backend/src/main/java/com/hms/modules/pricing/service/LaboratoryPricingNotifications.java`
- `backend/src/main/java/com/hms/modules/pricing/controller/LaboratoryPricingController.java`
- Existing laboratory catalog, sample, order, and response classes noted in the working tree changes
- `backend/src/test/java/com/hms/modules/laboratory/LabTestMasterServiceTest.java`
- `backend/src/test/java/com/hms/modules/laboratory/LabOrderServiceTest.java`
- `backend/src/test/java/com/hms/modules/pricing/service/LaboratoryPricingPolicyTest.java`
- `frontend/src/api/laboratoryPricing.api.js`
- `frontend/src/roles/hospital-admin/laboratory/LaboratoryCatalogPage.jsx`
- `frontend/src/roles/hospital-owner/laboratory/LaboratoryPricingPage.jsx`
- `frontend/src/roles/hospital-owner/laboratory/PricingPreview.jsx`
- Existing router and role layout navigation

## Manual end-to-end test instructions

1. Sign in as a Hospital Admin and create a test from `/hospital-admin/laboratory-catalog`; confirm the owner receives the persisted catalog notification.
2. Sign in as a Hospital Owner and open `/hospital-owner/laboratory-pricing`; set and publish a central price, then inspect history.
3. Add a future central version and verify the current amount remains in effect before its timestamp.
4. Publish a branch override and verify that branch resolves to the override while other branches use central pricing.
5. Create a doctor lab order for a priced test and verify its response contains the persisted price snapshot and version ID. Confirm an unpriced test produces a null snapshot and that billing remains unavailable until the billing integration is implemented.
6. Open the global notification bell as affected branch staff and verify persisted events and existing read/clear behavior.
