# IPD package implementation report

Updated 2026-10-26. Approved policy: **Option A — Authorized Package Activation**.

## Implemented

- Existing Admin catalog and immutable catalog definition versions are reused.
- Owner explicitly validates structured admission-fee inclusion, accommodation category/duration, upgrade eligibility and approval reference. Ambiguous free text is never converted into authoritative coverage.
- Activation requires existing Doctor confirmation for the exact package definition and the separate `IPD_PACKAGE_ACTIVATE` permission. No default role grant was added.
- The server resolves the applicable published package price and stores immutable hospital/branch/admission, definition/coverage/price versions, price/currency, included services/quantities, accommodation terms/base tariff, actor, reference and server activation/expiry times.
- Activation is transactional and idempotent. Concurrent retries create one snapshot and one package charge. Coverage never starts at admission, selection or payment.
- Pre-activation admission charges remain separately billable. The inclusion flag does not silently reverse earlier fees.
- Covered accommodation is removed from duplicate base-rent charging. Activation/expiry split the existing admission-wide rolling cycles. Eligible upgrades use the locked positive differential; downgrades do not trigger automatic refunds.
- Authorized clinical staff provides actual service performance evidence, tied to canonical lab/imaging source and scope. Included quantities are consumed once, at eligible times; pre-activation services and extras remain outside coverage. Clinical orders are never created by activation.
- Billing adjustment requests require fresh Doctor eligibility-change evidence. Owner decisions and reconciliation are audited and immutable. Supported cancellations append notes using historical delivered-service/accommodation tariffs and preserve issued invoice totals. Refunds use the existing approval/process workflow; none are automatic.
- Owner package coverage/activation previews/history and financial adjustment decisions are connected to authenticated APIs.

## Explicitly blocked / partial

**Conversion posting is blocked**, as instructed, until replacement effective-time and consumed-benefit treatment are explicitly approved/configured. Requests and Owner rejection are available; no backdated replacement coverage is invented.

**Active-stay accommodation cancellation is partial:** its financial posting requires completed authoritative occupancy. Packages without accommodation and completed-occupancy cancellation can be reconciled. A provisional active-occupancy settlement workflow is not implemented.

Newly documented historical services after an approved cancellation require a separate financial review, rather than silently changing the approved reconciliation. Clinical performance evidence has an authenticated API; dedicated evidence-entry screens in clinical layouts remain to be added.

## Database and API

Package-specific additions are V82 and V84, with shared pricing/financial protections in V80/V81/V83/V89/V90. The existing V74 corrects the package optimistic-lock column; no historical migration was edited. Existing legacy packages remain review-required until structured validation.

Actual routes, permissions and bodies are documented in [OWNER-IPD-PRICING-API.md](backend/docs/OWNER-IPD-PRICING-API.md). Financial operations stay within admission/package/billing boundaries. No existing application database was reset or migrated for tests.

## Verification

The focused backend run passed **82 tests**, including **24 real PostgreSQL IPD integration tests** with Flyway and Hibernate schema validation and **10 rolling-cycle calculator tests**. Package cases cover ambiguous legacy rejection, activation after admission/server time, immutable snapshots, repeat/concurrent activation, pre-activation versus exact-boundary service delivery, quantities, coverage expiry, upgrade differential, no downgrade refund, cancellation before/after service consumption, stale cancellation approval and invoice preservation. Tests also cover hospital/branch pricing restrictions, financial separation and notification deduplication.

The final fresh-source rerun passed **25/25 PostgreSQL IPD integration tests**, **10/10 calculator tests** and **15/15 payment/refund regressions**, including case-insensitive category matching, rejection of missing category evidence, receptionist branch scope and locked payment currency. Log: `.verification-ipd/ipd-confirmed-verification.log`.

The final OpenAPI check passed separately after reconciling concurrent route additions: **792 operations verified**, JSON/YAML exported, `.verification-ipd/ipd-openapi-confirmed.log`. All 51 selected backend checks have passing final results across those two runs; the broader backend suite remains subject to the failures documented in the Owner report.

The final complete frontend run passed **109 tests in 18 files**, including **10 IPD UI tests** covering explicit package flags, legacy activation blocking, financial confirmations and receptionist pricing states. Targeted lint and the production frontend build passed. Authenticated browser E2E was not run. Broader regression and final rerun evidence are recorded in [OWNER-IPD-PRICING-IMPLEMENTATION-REPORT.md](OWNER-IPD-PRICING-IMPLEMENTATION-REPORT.md).

Production readiness is not claimed while the stated partial workflows, conversion policy and browser/regression gates remain unresolved.
