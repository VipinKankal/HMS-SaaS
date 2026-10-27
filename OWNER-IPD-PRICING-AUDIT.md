# Owner IPD pricing audit

Audit date: 2026-10-25. Baseline is the existing, extensively modified working tree, not HEAD. No existing changes were reverted. The root AGENTS.md is staged as deleted and no applicable on-disk AGENTS.md was found.

## Reusable infrastructure

| Area | Evidence and baseline result |
|---|---|
| Inventory | `modules/ipd` has Admin ward, room, bulk room, bed and bulk bed management with hospital/branch fields and allocation eligibility. Preserve these forms. |
| Packages | `modules/ipdpackage` has Admin catalog, immutable definition versions and included-service quantities. It does not implement patient package billing. |
| Owner pricing | `OwnerPricingService` supports only DOCTOR_FEE, LAB_TEST and RADIOLOGY_PROCEDURE. `service_price_versions` and doctor/laboratory persisted preview workflows provide reusable architecture. No IPD price kind or Owner IPD screen exists. |
| Admissions | `AdmissionRequestService.finalizeAdmission` requires privileged admission and bed assignment permissions and active Doctor advice. Canonical AdmissionService creates the admission. Existing request finalization uses durable idempotency. |
| Occupancy/transfers | `BedAssignmentService` uses server assignment/release times and locks target beds. No tariff snapshot or room charge calculation exists. Transfer approval invokes the actual assignment workflow, independently of request creation time. |
| Discharge | Medical clearance requires DOCTOR and billing clearance requires IPD_BILLING_CLEARANCE_APPROVE. However `DischargeClearanceService.clear` does not verify financial settlement or canonical admission scope; canonical discharge paths also need clearance enforcement. |
| Billing | PatientCharge, PatientBill, item snapshots, discounts and tax records exist. Bill creation takes client discount and tax values; no IPD policy resolution. Partial payments, row-locked payments, receipts and permission-separated refunds exist. No admission deposit ledger, patient package coverage, IPD credit/debit note service or insurance/TPA authorization workflow was found. |
| Notifications | NotificationService.enqueue and durable delivery worker exist. Doctor/laboratory pricing use committed event scanners with deduplication. Reuse the same mechanism; notification delivery must not gate billing. |
| Audit | AuditService and V11 append-only audit protections exist. |

## Migrations and known schema issue

Latest migration before this task: V76 (laboratory package pricing/discount/tax). V70 creates `ipd_packages` without `row_version`, while IpdPackage maps an optimistic lock to that column. Existing uncommitted V74 already adds BIGINT NOT NULL DEFAULT 0 safely. Do not duplicate or edit V70/V74. Actual configured database metadata and isolated Flyway/schema validation must still be checked; an old Doctor Fee report alone is not evidence of current live drift.

## Missing requirements and decisions

Missing: IPD initial/bulk effective-dated pricing, central/override resolution, persisted stale-safe previews, tariff locking, admission-once charge, rolling occupancy billing, deposits, IPD discounts/tax policy, patient package application/expiry/conversion, insurance responsibility, append-only notes, reconciliation and Owner UI.

The approved request specifies rolling 24 hours, final two-hour grace and weighted hourly transfers, but provides no formula for allocating the grace or rounded final cycle among multiple tariffs. No such implementation/policy was found in the inspected services. User clarification requested. Do not invent that allocation or issue transfer occupancy charges until resolved. Package coverage-start text is free-form in the catalog; arbitrary text cannot safely determine patient coverage timestamps. Package conversion/extension and insurance approval rules also require explicit policy rather than assumptions.

## Working tree preservation

Existing changes cover Admin inventory/packages, doctor pricing, lab/radiology, router/layout, API documentation, tests and extensive staged report deletions. All are baseline work. Changes for this task will use new IPD-specific files and narrowly scoped integration edits, with actual check outcomes recorded in the implementation report.

## Verification plan

Run focused pricing/security/financial tests against a disposable loopback PostgreSQL cluster with Flyway; verify immutable versions, concurrent publish, stale previews, exact dates, tenant/branch checks and snapshots. Run frontend tests and production build. Record full-suite failures and authenticated browser status honestly. Never reset or truncate the application database.

## Follow-up evidence and approved policy

The user resolved the rolling-transfer policy: preserve admission-wide 24-hour cycles; waive the entire final partial cycle when it is at most two hours; otherwise weight one full day over the actual partial-cycle segment durations. Never subtract grace from a completed cycle or restart it at transfers.

The user subsequently approved package Option A: coverage begins only at successful authorized activation using server time. Structured coverage and price are snapshotted, pre-activation fees are not silently absorbed, and services need actual clinical performance evidence. Conversion effective-time and consumed-benefit treatment remain explicit decision gaps; do not invent them.

Read-only inspection of the configured application PostgreSQL database found Flyway at V66, before the package table migrations. The existing V74 is the confirmed safe forward correction for V70's missing optimistic-lock column; no duplicate fix was added. Isolated PostgreSQL verification has since passed with Hibernate `ddl-auto=validate` enabled. The configured application database was not reset or migrated by these checks.

Other lab/radiology work changed concurrently during implementation. The IPD pricing migration moved to V80; financial/package additions follow it. Preserve the concurrent V77/V79/V85–V88 work. A mechanical LabPackage callback correction merged invocation of its existing two PrePersist behaviors into one, because Hibernate rejects duplicate callbacks. No laboratory pricing/catalog business rule was changed by that correction.

See `OWNER-IPD-PRICING-IMPLEMENTATION-REPORT.md` for final implementation classifications and executed checks, and `backend/docs/OWNER-IPD-PRICING-API.md` for the actual API contract.
