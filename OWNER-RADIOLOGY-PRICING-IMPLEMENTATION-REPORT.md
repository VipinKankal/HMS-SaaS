# Owner Radiology & Imaging Pricing — Implementation Report

Final verification date: 2026-10-26. **Production readiness is not established.**

## Implemented behavior

- Added an authenticated owner workspace at `/hospital-owner/radiology-pricing`, integrated with the Owner navigation and the existing service-pricing selector.
- Added thirteen view selections covering overview, pending/current services, single/bulk initial pricing and revisions, scheduled prices, immutable history, import/export and analytics. Package and tax/discount views explicitly explain blocked configuration rather than presenting demo functionality.
- Reused the existing radiology catalog. No administrator Create Forms or View Records were rebuilt. Categories and modalities come from configured catalog records. The modality column and catalog/analytics filters use the procedure mapping added by the concurrent V86 work.
- Added multi-select pricing with individual amounts, applying one amount to selected rows, fixed and percentage increases/decreases, optional exact row overrides, explicit effective dates and mandatory reasons.
- Preview calculates from authoritative scope versions using `BigDecimal`, four-decimal `HALF_UP` rounding and database precision bounds. It returns old/new prices, differences, currency and row errors. Invalid batches persist nothing.
- Valid previews persist the calculated rows and authenticated actor. Publication locks the preview, checks a 30-minute expiry, revalidates authorization/scope/currency, serializes service publications with transaction-scoped PostgreSQL advisory locks, checks stale base version IDs, and inserts every version atomically.
- Repeating publication of the same operation returns success without creating another version or audit entry. Competing initial previews cannot both publish.
- Effective billing resolution selects an applicable branch version first and otherwise the central version. Future branch overrides do not displace current central prices. Reads resolve timestamps directly; billing correctness does not depend on owner visits or notification activation.
- Published radiology amounts/history are immutable at the database layer, including legacy radiology versions. Old direct radiology writes and cancellation through generic Owner Pricing are rejected; corrections use compensating revisions.
- Added a Receptionist imaging-order billing panel to the existing billing overview. It previews the backend price, creates an idempotent charge snapshot, and passes that charge to the existing invoice and payment workflows.
- Charge snapshots retain version, amount, currency and service name. Billing validates hospital, branch, patient and linked visit/admission. A missing price blocks paid charging while the clinical order remains available.
- Reused the concurrently added IPD package-consumption service for admission-linked imaging. Covered services consume the package allowance and create a zero-payable snapshot; extra services remain billable under the existing coverage contract. Clinical delivery evidence is required by that shared service. No package content is changed.
- Invoice creation recognizes radiology snapshots, preserves service names and amounts, checks branch/currency, and locks radiology charges against competing invoices. Generic service-master radiology charges are redirected to the order workflow.
- Published pricing operations are durable event sources. A transactional retrying scanner enqueues branch-authorized pricing notifications separately from financial publication, using database deduplication keys. Central notifications are suppressed where an override applies; scheduled activation notifications exclude superseded prices.
- CSV/XLSX uploads validate only and produce persisted previews. Publication requires a separate explicit confirmation. Parsing reuses bounded existing CSV/XLSX utilities: 2 MB uploads, 500 data rows, at most 100 ZIP entries, 10 MB expanded content, no formula evaluation and disabled XML external entities. Exports escape spreadsheet formula prefixes.
- Added database-backed service/branch order volumes and charged/billed amounts. Issued-bill collections/refunds are reported only when every invoice item belongs to the selected imaging scope; mixed-bill allocations are explicitly unavailable. Date filters use an exclusive upper bound. Price history supports before/after review without claiming causality.

## Existing functionality preserved

Radiology catalog administration, clinical order/study/report/PACS permissions, Doctor Fee and follow-up rules, Laboratory pricing, subscription/onboarding logic, existing payment/refund authorization and notification inbox state remain in their existing modules. The working tree was already extensively modified. No staging, reset, checkout, migration reset or database reset was performed.

Concurrent work changed shared files and introduced additional Laboratory/IPD modules during execution. This report attributes only the radiology changes described here; it does not claim authorship or verification of every working-tree modification.

## Actual API contracts

All Owner endpoints require `HOSPITAL_OWNER`; hospital identity comes from authentication.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/owner/radiology-pricing/services?branchId=&search=` | Catalog with effective, scheduled and latest scope versions |
| POST | `/api/v1/owner/radiology-pricing/preview` | Initial/revision single or bulk persisted preview |
| POST | `/api/v1/owner/radiology-pricing/operations/{id}/publish` | Atomic, idempotent confirmation |
| GET | `/api/v1/owner/radiology-pricing/history?procedureId=&branchId=` | Scope-specific immutable history |
| GET | `/api/v1/owner/radiology-pricing/import-template` | Eight-column CSV template |
| POST | `/api/v1/owner/radiology-pricing/import/validate` | Multipart `file` and `mode`; validates CSV/XLSX without publication |
| GET | `/api/v1/owner/radiology-pricing/export?view=&branchId=` | CSV CURRENT, PENDING, UPCOMING or HISTORY |
| GET | `/api/v1/owner/radiology-pricing/analytics?branchId=&procedureId=&modalityId=&from=&to=` | Read-only database metrics and history |
| GET | `/api/v1/radiology/billing/orders/{id}/preview` | Branch-authorized charge preview |
| POST | `/api/v1/radiology/billing/orders/{id}/charge` | Admin/Receptionist with `PATIENT_CHARGE_CREATE`; idempotent snapshot |
| GET | `/api/v1/radiology/billing/effective/{id}` | Effective price for an authorized clinical/billing role in the authenticated branch |

Preview body: `mode` INITIAL or REVISION, `adjustment` EXACT / INCREASE / DECREASE / PERCENT_INCREASE / PERCENT_DECREASE, and 1–500 `rows`. Each row has `procedureId`, nullable central `branchId`, `amount`, timezone-aware `effectiveFrom`, `reason`, nullable `baseVersionId`, and optional `overridePrice`. The browser never supplies the authoritative old price. Revisions are based on the latest published version in the exact selected scope, including scheduled versions.

CSV/XLSX columns: Procedure ID, Scope, Branch ID, Amount, Effective Date, Reason, Base Version ID, Adjustment. Scope is CENTRAL or BRANCH. One adjustment type is accepted per upload. Export is CSV; XLSX upload is supported.

## Database

`backend/src/main/resources/db/migration/V79__radiology_immutable_pricing.sql` adds the radiology version flag and constraints, unique scope/date and scope/version indexes, immutable version trigger, preview operation/row tables, durable notification deduplication tables, charge snapshot columns, a unique order-charge index and immutable financial snapshot trigger.

The initial migration sequence ended at V76. Concurrent Laboratory work occupied V77 and the radiology file became V79; concurrent IPD/catalog/Laboratory work subsequently added V80–V88. This task did not edit historical migrations. Concurrent correction of V76 means existing installations still require checksum/upgrade review by the owner of that change; a fresh-database pass does not validate an upgrade from an already-applied different V76.

## Security verification and limits

Real PostgreSQL tests exercise owner-only writes, foreign hospital rejection, foreign branch rejection, immutable amount/delete enforcement, central fallback, future overrides, stale previews, publication retries and competing publication. Billing tests exercise missing-price rejection, branch isolation, immutable snapshots and preservation after revisions. Durable notification deduplication is tested against database event records; those scanner tests mock delivery and do not certify external providers.

The existing notification read/unread/Clear All implementation is reused without alteration. No role-permission expansion was added for radiology pricing. Pricing publication is independent of notification delivery failures.

## Verification results

- Full-source focused backend regression: **111 passed**, zero failures/errors/skips. Includes radiology catalog/order/report/study services, clinical transition policies, Owner pricing readiness, patient billing and the database-free HTTP/security envelope suite. Evidence: `backend/.radiology-verification/focused-current.log`.
- Final radiology database/policy verification after modality integration: **22 passed**, zero failures/errors/skips. Includes 8 policy cases, 10 PostgreSQL pricing/import/concurrency/isolation/analytics cases, 1 package-consumption unit test, 1 migration-chain test and 2 real application/JPA invoice tests. This run overlaps the preceding regression run; the counts must not be added together. Evidence: `backend/.radiology-verification/final-database.log`.
- Full migration chain: **87 migrations through V88 passed on PostgreSQL 18.6** in disposable schemas. The final pricing fixture runs the complete available chain. Earlier V1–V75 plus V79 isolation was temporary and has been replaced.
- Real Spring application startup with **`spring.jpa.hibernate.ddl-auto=validate` passed** against the migrated PostgreSQL database. The real invoice tests verify issued invoice amount/name preservation after a revision, charge retry idempotency and rejection of an unapproved Receptionist discount. These use authenticated service contexts, not browser login.
- Frontend final regression run: **103 passed**, zero failures, across 17 files. New radiology tests comprise 4 pricing interactions (including modality filtering) and 2 billing interactions. Earlier Bed/Staff failures were resolved by concurrent work; they are not outstanding in this run. Evidence: `frontend/radiology-regression-current.log`; targeted six-test evidence: `frontend/radiology-tests-current.log`.
- Frontend production build: **passed**, with the existing large-chunk warning.
- Targeted ESLint covering pricing/billing/API/tests and edited navigation/routing: **zero errors**, one existing Fast Refresh warning in `frontend/src/app/router.jsx:67`. Evidence: `frontend/radiology-lint-current.log`.
- Earlier broad backend attempts encountered missing shared compiler output and unrelated Laboratory package/request/response compilation errors. Those attempts are not counted as successful tests and are superseded by the successful full-source focused run above.
- Authenticated browser E2E: **not verified**. The repository's authenticated suite requires explicitly authorized owner credentials; component tests and SecurityContext/JDBC integration tests are not a browser login/payment journey.
- The entire backend regression suite and external notification delivery providers were not run. No live deployment or existing-database migration was performed.

## Remaining requirements and risks

1. Dedicated imaging package creation/composition definitions and a corresponding package-pricing contract are absent. The Package Pricing view remains blocked. Existing IPD inclusion is reused, and does not establish a new outpatient imaging-package product.
2. Approved imaging tax classification, effective tax rules, and restricted-discount approval policy are absent. No GST rate or exemption was invented. Nonzero ad hoc imaging invoice discounts/taxes are rejected pending an approved policy. Base-price invoices retain existing billing behavior; this is not a legal tax determination.
3. Mixed-invoice service-level payment/refund allocation is unavailable. No synthetic allocation is presented as revenue.
4. The services/history API currently returns scope lists and the UI paginates locally in pages of 20. Large-catalog server pagination and performance/load verification remain follow-up work. Branch selection loads the first 100 branches.
5. The billing panel loads the first 100 imaging orders. A larger searchable/paginated billing order picker remains follow-up work.
6. Full authenticated Doctor order → Receptionist invoice/payment → Radiology worklist/report → Doctor review, external delivery, existing-database upgrade checks and production rollout are not certified by this work.

## Files added

- `OWNER-RADIOLOGY-PRICING-AUDIT.md`, this report.
- `backend/src/main/java/com/hms/modules/pricing/service/RadiologyPricing.java`
- `backend/src/main/java/com/hms/modules/pricing/service/RadiologyPricingImport.java`
- `backend/src/main/java/com/hms/modules/pricing/service/RadiologyPricingAnalytics.java`
- `backend/src/main/java/com/hms/modules/pricing/service/RadiologyPricingNotifications.java`
- `backend/src/main/java/com/hms/modules/pricing/controller/RadiologyPricingController.java`
- `backend/src/main/java/com/hms/modules/radiology/service/RadiologyBillingService.java`
- `backend/src/main/java/com/hms/modules/radiology/controller/RadiologyBillingController.java`
- `backend/src/main/resources/db/migration/V79__radiology_immutable_pricing.sql`
- `backend/src/test/java/com/hms/modules/pricing/service/RadiologyPricingPolicyTest.java`
- `backend/src/test/java/com/hms/modules/pricing/service/RadiologyPricingPostgresTest.java`
- `backend/src/test/java/com/hms/modules/pricing/service/RadiologyMigrationChainTest.java`
- `backend/src/test/java/com/hms/modules/pricing/service/RadiologyPackageBillingTest.java`
- `backend/src/test/java/com/hms/modules/pricing/service/RadiologyBillingIntegrationTest.java`
- `frontend/src/api/radiologyPricing.api.js`
- `frontend/src/roles/hospital-owner/radiology/RadiologyPricingPage.jsx`
- `frontend/src/roles/receptionist/billing/RadiologyBillingPanel.jsx`
- `frontend/src/__tests__/radiology-pricing.test.jsx`
- `frontend/src/__tests__/radiology-billing.test.jsx`

## Existing files integrated

- `OwnerPricingService.java`: radiology write/cancel guard and time-based-read compatibility; preserve concurrent Laboratory guards.
- `PatientCharge.java`: radiology snapshot mappings.
- `PatientChargeService.java`: order-required guard for radiology service-master types.
- `PatientBillService.java`: radiology snapshot names, branch/currency validation, policy guard and financial charge locking; preserve concurrent IPD billing policy work.
- `frontend/src/app/router.jsx`, Owner `OwnerLayout.jsx`, `OwnerManagementPages.jsx`: navigation to the new workspace.
- `frontend/src/roles/receptionist/ReceptionistScreenRouter.jsx`: additive imaging billing panel alongside existing collection.

Temporary verification POM/output under `backend/.radiology-verification` is diagnostic material, not application configuration. No change to the repository's runtime POM is required for radiology.
