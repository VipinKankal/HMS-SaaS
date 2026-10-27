# Owner IPD pricing implementation report

Updated 2026-10-26. This report distinguishes implemented behavior from remaining limits. Full production readiness is not claimed.

## Existing work reused and preserved

The existing Admin ward/room/bed/bulk inventory forms and package catalog remain the inventory source. Existing JWT/RBAC, hospital/branch authorization, service price history, audit service, durable notification delivery, admission advice/finalization, clinical orders, patient charges, invoices, receipts, payments and refund approvals are reused. Doctor consultation, laboratory/radiology pricing, subscription and onboarding changes from other work were preserved.

The initial working tree contained extensive staged/unstaged work and report deletions. Other lab/radiology changes continued during this task. This is a session implementation manifest, not a claim that the whole current Git diff belongs to IPD.

## Implemented behavior

| Requirement | Result |
|---|---|
| Owner screens | Existing Owner layout now has IPD overview, admission, ward, room, bed, bulk initial/revision, packages, discounts/taxes, deposits/payments, insurance/TPA, history/upcoming, notes, analytics and reconciliation views. Authenticated API data, loading/errors/empty states, responsive tables, page-scoped bulk selection and explicit financial/publication confirmations are used. |
| Initial/bulk pricing | Explicit nonnegative prices; no invented zero defaults. Existing inventory remains visible while unpriced. Server-side fixed/percentage calculations use BigDecimal. All-row validation, persisted previews, actor/hospital scope, expiry, atomic publication, stale checks, concurrent serialization and idempotent publication retries. |
| Central/branch pricing | Central versions and validated branch overrides for existing records. Effective bed resolution uses bed, then room, then ward; branch override precedes central within each level. A central price does not create equivalent inventory/category entities in other branches. |
| Immutable history | Existing `service_price_versions` is extended with IPD kinds, operation/version identifiers and package definition references. Database triggers reject published IPD price mutation/deletion. Scheduled prices resolve by exact effective timestamp. |
| Rule 01/04 | Admission-wide rolling 24-hour cycles; actual authorized occupancy/transfer timestamps; weighted completed cycles; entire final partial cycle waived at <=2h; otherwise one weighted full day over that partial cycle. Transfers never restart the clock. BigDecimal rounding and explicit residual allocation reconcile line/cycle totals. |
| Rule 02/03 | Admission and occupancy snapshots retain tariff version, amount, currency, scope and time. Transfers close/start segments at the same server timestamp. Locked tariffs and closed occupancy timestamps are immutable. |
| Rule 05/06 | The canonical admission transaction posts its standard admission fee once using its new snapshot. Transfers have no surcharge. A configured emergency admission uses the same standard fee. Existing authorized IPD viewers have branch-derived read-only admission/bed effective-price APIs; the receptionist tracking screen displays the admission fee. |
| Emergency care | Existing privileged emergency admission/assignment can continue without pricing, with null/unresolved financial snapshots and durable review records. No automatic zero price is invented. Missing historical evidence remains a financial-clearance blocker. |
| Rule 07 | Locked configurable deposit requirement; append-only collection/application/refund records; partial payments use existing patient payment infrastructure. Applying a deposit consumes its liability and creates one ordinary patient payment. Deposit collections are not counted again as revenue. |
| Rule 08/16 | Positive IPD invoice discounts require Owner and an audit reason. Client tax-rate overrides are rejected. Explicit verified service/date tax versions, including verified zero rates where applicable, are snapshotted per invoice item. Existing lab and imaging identities are supported without duplicate inventory. |
| Rule 09 | Medical clearance remains Doctor-only. Financial clearance requires the existing restricted permission and reconciled full settlement, or an explicit Owner-authorized outstanding-balance exception. Canonical discharge finalization rechecks medical/billing clearance and settlement. |
| Rule 10 | Durable source scanning and deduplication reuse NotificationService/delivery retries for inventory pending pricing, publication, future activation, financial review, ledger, transfer-segment and financial-clearance events. Financial notifications omit patient/clinical content. |
| Rule 11/12 | Structured package coverage requires explicit validation; legacy free text is not interpreted. Authorized activation starts at server time, locks price/definition/coverage/service limits/category/duration/base tariff and authorization evidence, and posts one package charge. Accommodation coverage splits existing rolling cycles; eligible upgrades use a nonnegative locked differential, with no automatic downgrade refund. Clinical performance evidence and quantity consumption prevent duplicate included lab/imaging charges. |
| Rule 13 | Billing requests require fresh Doctor eligibility-change evidence. Owner can reject requests. Supported cancellation reconciliation reprices consumed services/accommodation using historical locked evidence and appends a credit/debit note, preserving issued totals. Approval checks the exact preview amount and retries safely. See active-stay and conversion limits below. |
| Rule 14 | Append-only payer/authorization/co-pay history distinguishes pending/rejected coverage from approved amounts. Current invoice responsibility and reported outstanding claim are derived; authorization/status does not create a payment or silently clear a bill. |
| Rule 15 | Owner notes preserve issued gross/tax/discount/grand totals while updating the outstanding projection. Subsequent IPD payments and approved refunds preserve note-adjusted balances. Payment currency must match immutable IPD financial snapshots; no automatic FX conversion is assumed. Payment selectors read active methods only in the authenticated hospital. No automatic refund is performed. |
| Rule 17/18 | Database-backed admission counts, occupied hours, posted charges, actual occupancy/ward/room/version allocations, package gross, invoice/discount/tax/payment/refund/outstanding totals and pricing history. Reconciliation flags missing/overlapping/gapped occupancy evidence, missing/unbilled charges, calculation mismatch, invoice/ledger differences and unapplied deposits. No historical transaction is silently repaired. |

## Package policy and explicit limitations

Coverage follows the user's approved **AUTHORIZED_ACTIVATION** policy. Activation is transactional and idempotent, with concurrency tests. Pre-activation admission fees and services are not automatically absorbed, even when the package explicitly includes an admission-fee benefit. Earlier financial history remains intact.

**Blocked by the explicit policy gap:** conversion financial posting. Replacement effective-time and treatment of previously consumed benefits are not configured. Request history/rejection are available; preview/approval refuses to invent those rules.

**Partially implemented:** active-stay cancellation involving accommodation. Its financial posting requires a completed authoritative occupancy timeline; cancellation of packages without accommodation and cancellation after completed occupancy can reconcile consumed benefits. The current implementation does not cut off an active accommodation package mid-stay and settle that provisional timeline.

**Other limits:**

- Emergency missing-tariff review does not manufacture a historical tariff. An operational/manual financial resolution process is still needed before such stays can clear billing. Outstanding-balance exceptions do not waive missing calculation evidence.
- Discount approval is performed through the existing invoice workflow, not a new reusable discount-rule catalog. The Owner tax/discount view documents this separation.
- Invoice/payment/claim histories are actual database reads; not every long financial/history table has remote search and pagination. Package and accommodation dropdowns are capped at 100 records. Some reports show observed version allocations rather than a dedicated before/after experimental comparison. No causality is implied.
- The legacy direct admission creation route retains its existing unkeyed request semantics; the existing approved admission-request finalization flow remains durably idempotent. A repeated direct creation request can represent another admission. Each resulting admission's fee/source remains once-only.
- Package activation permission is seeded without default grants. Provisioning authorized actors is required; no receptionist/Admin pricing permission was added to make a screen work.
- Clinical delivery evidence has an authenticated clinical endpoint; a complete dedicated clinical delivery-entry screen was not added to the Doctor/Lab/Radiology layouts.
- Authenticated browser E2E against a running application was not executed. The existing application database was not migrated by this verification.

## Database changes and known schema issue

Session migrations: **V80, V81, V82, V83, V84, V89 and V90**. They add IPD pricing/preview protections, snapshots, finance/tax/payer ledgers, structured activation/coverage, clinical delivery evidence, emergency review, deposit requirement snapshots and typed tax catalog scope. No historical migration was edited. Concurrent lab/radiology V77/V79/V85–V88 are separate work.

Read-only inspection during the audit found the configured application database at V66, before the package migrations. V70 omits `ipd_packages.row_version`; the existing V74 already supplies the safe additive correction. No duplicate row-version migration was added. Isolated tests run with Hibernate `ddl-auto=validate`, rather than suppressing validation. The active-assignment uniqueness migrations intentionally fail if existing data violates the invariant; they never delete conflicting historical records.

## Actual API contract

See [Owner IPD API documentation](backend/docs/OWNER-IPD-PRICING-API.md) for every implemented route, request format, permission and formula. Owner operations use `/api/v1/owner/ipd-pricing`; patient financial operations remain under `/api/v1/admissions/{admissionId}/billing`, the existing patient bill/payment/refund routes and `/api/v1/admissions/{admissionId}/packages`. New controllers have OpenAPI summaries/descriptions and the route inventory is updated.

## Session file manifest

New backend files:

- `modules/pricing/service/IpdPricingService.java`, `IpdPricingAnalytics.java`, `IpdPricingNotifications.java` and `controller/IpdPricingController.java`.
- `modules/ipd/service/IpdAccommodationCalculator.java`, `IpdTariffSnapshots.java`, `IpdBillingService.java`, `IpdBillingIdentities.java`, `IpdBillPolicy.java`, `IpdFinancialService.java`, `IpdDischargeGate.java` and `controller/IpdBillingController.java`.
- `modules/ipd/controller/IpdEffectivePricingController.java` supplies the branch-derived read-only admission/accommodation price boundary.
- `modules/ipdpackage/service/IpdPackageActivationService.java`, `IpdPackageAccommodation.java`, `IpdPackageServiceCoverage.java` and `controller/IpdPackageActivationController.java`.
- The seven IPD migrations listed above; `scripts/Test-IpdPostgres.ps1`; `docs/OWNER-IPD-PRICING-API.md`; `IpdAccommodationCalculatorTest` and `IpdPricingPostgresTest`.

Narrow integration edits: AdmissionService, BedAssignmentService, BedAssignment, DischargeService, RoomRepository, DischargeClearanceService, PatientChargeService, PatientBillService, PatientPaymentService, PatientRefundService, PatientTaxRecord, LabOrderBillingService and RadiologyBillingService. Related service tests and BedInventoryIntegrationTest fixtures were updated. The LabPackage duplicate PrePersist callback was mechanically corrected to retain both existing behaviors and allow Hibernate startup.

Frontend: `api/ipdPricing.api.js`; Owner `ipdPricing/IpdPricingPage.jsx`, `IpdPricingComponents.jsx`, `IpdPriceEditor.jsx`, `IpdFinancialPanel.jsx`, `IpdPackagePanel.jsx`, `IpdPackageAdjustments.jsx`; Owner router/navigation; `__tests__/ipd-pricing.test.jsx`. `.gitignore` excludes isolated verification output. This audit/report and the package report are also deliverables.

The receptionist IPD tracking page now includes `roles/receptionist/ipd/IpdAdmissionPrice.jsx`; its approval, finalization and assignment controls were not rebuilt or broadened.

## Executed verification

All PostgreSQL runs use new loopback `hms_test` clusters under `.verification-ipd`, isolated Maven output and the repository's current Java 21 configuration. No application database reset, truncation or recreation occurred.

| Check | Executed result |
|---|---|
| Focused IPD + existing admission/payment/refund/billing regressions | **82 passed, 0 failures, 0 errors, 0 skipped** in `ipd-final-financial.log` |
| IPD PostgreSQL tests within that run | **24 passed**, with Flyway and Hibernate schema validation; prices, scopes, snapshots, emergency care, payments/notes/refunds, package activation/delivery/expiry/upgrades/cancellation/concurrency and notification deduplication |
| Rolling-cycle calculator | **10 passed**, including exact 2h boundary, 2h+1ns, 50h/multiple transfers, weighted final day, gaps/overlaps and exact allocation totals |
| Complete frontend suite before the final three additional UI cases | **104 passed in 18 files** |
| Final IPD UI suite | **8 passed**, including pricing confirmation/staleness/scope, explicit package validation/activation blocking and deposit application confirmation |
| Frontend production build | **Passed**; existing Vite >500kB chunk advisory |
| Targeted IPD lint | **Passed** before the last added UI tests; final targeted rerun recorded below |
| Initial full backend regression | **1,042 run: 1,026 passed, 10 failures, 5 errors, 1 skipped** |
| Authenticated browser E2E | **Not executed** |

The initial full regression's errors included two verification working-directory failures (migration files and API inventory), an outdated bed inventory fixture lacking real branch/tariff data, and two PostgreSQL nullable-room-search errors. The harness, IPD fixture and room query were corrected, with a targeted release-gate rerun. Other failures concerned invitation acceptance, onboarding login and staff professional wizard cases; no unrelated onboarding/business permission logic was changed to make them pass. Final rerun results are appended after completion.

Earlier failed attempts are retained: sandbox Maven-cache/esbuild restrictions, concurrent source/class output changes, and the duplicate laboratory lifecycle callback. Only the executed passing runs above are counted as passes.

### Follow-up verification details

- The 102-test release-gate rerun passed **100** checks. The updated bed-inventory fixture and all **6** room-configuration checks passed. Its two remaining results were the missing database specification document and API inventory drift from concurrent laboratory routes.
- The foundation test's working-directory issue was corrected; it now fails because `docs/HMS_SaaS_backend_5_Documents/02-Database-Specification-103-Tables/Database-Specification-103-Tables.md` and its fallback paths are absent. It is not a schema-validation failure. The missing historical document was not fabricated or restored over unrelated work.
- A later parallel frontend run produced **103 passes / 4 failures** (three timeouts and one asynchronous option lookup) during heavy backend verification. A serial rerun passed **107/107** with the same assertions and without changing timeout limits. The final two receptionist cases are verified in the final run below.
- An API-inventory update command briefly produced an incomplete inventory because PowerShell treated a JSON array as one pipeline object. It was corrected from the existing Git baseline, with a minimum-entry guard and preservation of existing routes. The final inventory includes concurrent laboratory route changes and the new scoped IPD reads. An intermediate OpenAPI run also observed source/inventory changes during compilation; it is not counted as a passing gate.
- Final verification uses stable source and separate logs so the latest currency, receptionist and case-insensitive category checks can be distinguished from earlier results.

## Production gate

### Final continuation checks (26 October 2026)

- `frontend/ipd-frontend-confirmed.log`: **109/109 tests passed in 18 files**, including all **10 IPD UI tests**. Two existing tests now await the loaded appointment options and the room-list navigation effect before asserting; production behavior and assertions were preserved.
- Targeted ESLint including all Owner IPD components, receptionist price display and modified tests: **exit 0**, `frontend/ipd-lint-confirmed.log`.
- `frontend/ipd-build-complete.log`: production build completed successfully in 54.86 seconds; the chunk-size advisory remains.
- `ipd-complete-verification.log` did **not complete**. Its recorded checks included a package-category error caused by test edits after main compilation; it stopped during OpenAPI startup. It is not counted as a successful 99-test run. A fresh stable-source focused verification is recorded separately below.
- Fresh compiled-source checks in `.verification-ipd/ipd-confirmed-verification.log`: **25/25 PostgreSQL IPD tests**, **10/10 calculator tests**, **9/9 payment tests** and **6/6 refund tests** passed. These include the latest category, receptionist scope and locked-currency checks. OpenAPI completion is recorded separately.
- That combined run finished **51 run, 50 passed, 1 failed**: OpenAPI inventory comparison found concurrent lab/radiology routes absent from the static inventory. Runtime OpenAPI already matched Spring MVC mappings. The inventory was reconciled to all **792 runtime operations** using the generated contract, with a minimum-count guard; no controller behavior was changed.
- Final OpenAPI rerun: **1/1 passed, BUILD SUCCESS**, `.verification-ipd/ipd-openapi-confirmed.log`. Verified **792 runtime operations**, required documentation, schema references, security declarations and Swagger resources; exported `backend/docs/openapi.json` and `backend/docs/openapi.yaml`. Existing inventory metadata was retained for matching routes. Together with the fresh financial run, all **51 selected checks now have passing final results across the two runs**; this is not a new full-backend regression run.
- Final scoped `git diff --check`: **exit 0**. No application database migration, deployment or authenticated browser E2E was performed.

Do not promote this as a fully verified production release. Conversion policy, active accommodation cancellation, emergency financial resolution, complete authenticated browser journeys and the broader repository regression results remain material gates. Apply migrations through the normal reviewed deployment process after checking real-data uniqueness and package/configuration readiness.
