# Owner Radiology Pricing Audit

Audit date: 2026-10-25. Baseline inspected before implementation.

## Existing functionality

- `RadiologyProcedureService` implements hospital-admin catalog CRUD, rejects catalog prices, and sends owner catalog notifications. Preserve these forms and records.
- `OwnerPricingService` and `/api/v1/owner/pricing` provide basic radiology version creation/history. Its radiology write path discards branch scope, updates the legacy catalog price, and lacks persisted preview, idempotency and concurrent initial-publication protection.
- `service_price_versions` provides shared financial history. Doctor and laboratory extensions are already present in the dirty working tree and must be preserved.
- Radiology orders, studies, reports and PACS workflows already exist. Orders currently have no pricing snapshot or dedicated idempotent billing adapter.
- Patient charges, bills, payments, refunds, audit records and durable notification delivery exist. Generic service-master charges do not identify a radiology order.
- Owner service-pricing UI contains a radiology tab, but lacks a complete branch-aware preview/publication workflow.

## Partial and missing requirements

Initial/bulk pricing, branch fallback, authoritative revision calculations, scheduled resolution, immutable publication, stale-preview protection, billing snapshots, durable pricing notifications, import/export and dedicated owner navigation require completion. Read-only analytics must distinguish attributable amounts from whole-invoice payments.

## Policy and infrastructure gaps

- No dedicated radiology package catalog/composition or billed package membership exists. IPD packages and laboratory packages have different clinical contracts. Do not invent imaging package definitions or change their inclusion rules.
- Patient discount/tax tables store transaction records; laboratory rules are laboratory-specific. No approved imaging tax classification or restricted-discount approval policy was found. Configuration/application is blocked pending those policies; do not assume a GST rate or exemption.
- Procedure catalog has category but no procedure-to-modality relationship. Modalities belong to studies. A modality price filter requires an approved catalog mapping.
- Highest migration is V76. Its existing `uq_lab_package_price` table constraint contains a `COALESCE` expression, which PostgreSQL does not permit in a table UNIQUE constraint. Historical migrations must remain unchanged under this request. Record the actual migration validation result.

## Working tree and scope

The tree contains extensive staged and unstaged modifications/deletions, including Doctor Fee, Laboratory, IPD and reports. No reset, checkout, cleanup or staging will be performed. New radiology files and narrowly targeted integration edits will be recorded in the implementation report.

## Verification plan

Focused policy and real PostgreSQL tests for pricing, isolation, publication, snapshots and retries; frontend interaction tests, lint and production build. Authenticated browser E2E and schema validation must be reported separately. Production readiness is not established by compilation or mocked tests.

## Subsequent workspace changes observed during execution

The findings above describe the initial audit. Concurrent work added Laboratory V77 and IPD V80–V84; the radiology migration is V79. Concurrent work also corrected the original V76 expression constraint. This radiology task did not edit V76 or reset any migrations. The later full-chain smoke test applied 83 migrations through V84 successfully on PostgreSQL 18.6. This does not establish upgrade compatibility for an existing database whose V76 checksum differs.

The new IPD package-consumption service is now called by radiology charging. It requires clinical performance evidence and records package consumption before a zero-payable covered-service snapshot is posted. Dedicated imaging package catalog/pricing remains unavailable. See the implementation report for final verified behavior and limitations.

Final follow-up on 2026-10-26: concurrent V86 supplied the modality mapping, and pricing now displays and filters it; analytics applies the same mapping. The complete chain of 87 migrations through V88 and real JPA schema validation passed on disposable PostgreSQL. Focused backend regression passed 111 tests; the final overlapping pricing/database run passed 22 tests; the complete frontend suite passed 103 tests. Authenticated browser E2E and existing-installation upgrade validation remain unverified. Imaging-specific package definitions and approved discount/tax policy remain blocked.
