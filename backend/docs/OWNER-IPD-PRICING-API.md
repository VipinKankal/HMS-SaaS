# Owner IPD pricing and financial APIs

Updated 2026-10-26. All routes use existing staff JWT authentication and the normal `ApiResponse` envelope. Hospital identity comes from authentication. Owner reporting may select a branch belonging to that hospital; other staff are restricted to their authenticated branch. No default grants of pricing, package activation or billing-clearance authority are added.

## Owner pricing

Prefix: `/api/v1/owner/ipd-pricing`. All operations in this table require `HOSPITAL_OWNER`.

| Method | Suffix | Purpose |
|---|---|---|
| GET | `/branches` | Hospital branch choices |
| GET | `/billing-services` | Existing billing/catalog identities for verified tax setup |
| GET | `/payment-methods` | Active payment methods in the authenticated hospital |
| GET | `/catalog` | Search/paginate inventory independently from occupancy status |
| GET | `/pending` | Inventory requiring direct initial pricing |
| GET | `/packages` | Package price catalog tied to definition versions |
| GET | `/overview`, `/analytics` | Database-backed activity, occupancy allocations, invoice/payment/refund totals and observed price history |
| POST | `/initial/preview`, `/bulk-initial/preview` | Persist all-row validated INITIAL publication |
| POST | `/revisions/preview`, `/bulk-revision/preview` | Persist all-row validated REVISION publication |
| POST | `/adjustments/preview` | Server-calculated fixed/percentage revisions |
| POST | `/publish` | Atomically publish a persisted preview |
| GET | `/history`, `/upcoming` | Immutable published/future versions |
| GET | `/reconciliation` | Paginated admission financial review candidates |
| GET, POST | `/taxes` | Verified, service-wise, effective-dated tax history/publication |
| POST | `/package-coverage` | Publish explicitly validated structured package coverage |
| GET | `/package-coverage/{packageId}` | Coverage configuration history |

Catalog parameters: `kind`, optional `branchId`, `search`, `status`, `page`, `size`. Page size is capped at 100. Kinds: `IPD_ADMISSION`, `IPD_WARD`, `IPD_ROOM`, `IPD_BED`, `IPD_PACKAGE`, `IPD_DEPOSIT`. Standard admission/deposit service ID is the authenticated hospital UUID, returned by the catalog. Ward, room, bed and package IDs are existing Admin inventory IDs. A null publication branch means central pricing for that record; it does not create inventory in other branches. Accommodation resolution uses a bed tariff first, then its room, then its ward, with branch overrides before central prices within each level.

Preview request:

```json
{
  "mode": "INITIAL",
  "rows": [{
    "kind": "IPD_BED", "serviceId": "existing-bed-uuid", "branchId": null,
    "price": "2400.0000", "effectiveFrom": "2026-11-01T04:30:00Z",
    "reason": "Owner-approved initial tariff", "baseVersionId": null,
    "definitionVersionId": null
  }]
}
```

`REVISION` requires the catalog's exact `base_version_id`. Package rows also require `definition_version_id`. Maximum 500 rows. Invalid rows yield `valid=false`, per-row errors and no operation ID. A valid response contains `operationId`. Publish body: `{"operationId":"preview-uuid"}`. Preview lifetime is 30 minutes. Reusing a published operation safely returns its result; stale concurrent previews fail atomically. Published rates are database-protected against update/delete. Prices are explicit nonnegative BigDecimals with four-decimal money precision. Immediate publication allows a bounded 30-minute preview/confirmation window; arbitrary historical backdating is rejected.

Adjustment rows use `action` and `value`, rather than client-calculated prices. Actions: `SET`, `INCREASE_FIXED`, `DECREASE_FIXED`, `INCREASE_PERCENT`, `DECREASE_PERCENT`. Resolution and publication occur on the server. Future prices become effective by timestamp; no activation job is required for billing correctness.

## Admission billing

Existing authorized IPD viewers can read `GET /api/v1/ipd-pricing/admission` and `GET /api/v1/ipd-pricing/beds/{bedId}`. These derive branch/hospital from authentication, return explicit `PRICING_REQUIRED` when unconfigured, and cannot publish prices. The receptionist IPD tracking screen displays the effective admission fee using this read-only boundary.

Prefix: `/api/v1/admissions/{admissionId}/billing`.

| Method | Suffix | Authority / behavior |
|---|---|---|
| GET | `/preview` | Owner or existing bill/admission read permission; immutable admission tariff and final accommodation breakdown |
| POST | `/charges` | `PATIENT_CHARGE_CREATE`; idempotent final rolling-cycle charge posting |
| GET | `/reconciliation` | Owner or bill-view/billing-clearance permission; charge, invoice, payment, note and refund checks |
| GET | `/ledger` | Owner or existing financial read permission; deposit requirements, entries, payments and refunds |
| POST | `/ledger` | Permission-separated deposit, application, refund, note or outstanding-balance exception |
| GET, POST | `/payers` | Read authorization history; Owner-only authorization changes |

The normal canonical admission creation transaction posts the admission fee once using its locked price. Transfers create no surcharge. Final occupancy posting requires authoritative closed occupancy and discharge timestamps. It rejects gaps, overlaps, missing snapshots and currency inconsistencies. Repeated posting compares existing source amounts with recalculation instead of silently overwriting them.

Ledger body fields: `type`, `amount`, optional `billId`, `reason`, `reference`, `idempotencyKey`, optional `paymentMethodId`. Types: `DEPOSIT`, `DEPOSIT_APPLIED`, `DEPOSIT_REFUND`, `CREDIT_NOTE`, `DEBIT_NOTE`, `FINANCIAL_EXCEPTION`. Collection/application require `PATIENT_PAYMENT_CREATE`; deposit refunds require both refund-approve and refund-process permissions. Notes and financial exceptions require Owner. Collections/refunds require a receipt/transaction reference. Application creates exactly one existing-system patient payment and consumes the deposit liability. Notes preserve issued invoice totals and adjust the outstanding projection. Credit balances require the existing approved refund workflow; there is no automatic refund.

IPD invoice creation remains `POST /api/v1/patient-bills`, with the matching `admissionId` and existing charge IDs. Client tax overrides are rejected. Every IPD item requires a verified service/date tax version, including explicit verified zero rates. Positive discounts require Owner and an audit reason. Existing invoice issue, payment and refund APIs remain the financial boundaries.

## Authorized package activation

Prefix: `/api/v1/admissions/{admissionId}/packages`.

| Method | Suffix | Purpose |
|---|---|---|
| GET | empty | Immutable activation history |
| GET | `/clinical-confirmations` | Authorized eligibility evidence |
| POST | `/{packageId}/clinical-confirmation` | Doctor records eligibility or eligibility change |
| GET | `/{packageId}/preview` | Current published price, structured coverage and posting blockers |
| POST | `/activate` | Requires `IPD_PACKAGE_ACTIVATE` and exact Doctor confirmation |
| POST | `/service-delivery` | Authorized clinical staff confirms actual service performance evidence |
| GET | `/adjustment-requests` | Scoped cancellation/conversion request decisions |
| POST | `/{activationId}/adjustment-requests` | Billing staff requests change with fresh Doctor confirmation |
| GET | `/adjustment-requests/{requestId}/preview` | Owner reconciliation of historical delivered benefits |
| POST | `/adjustment-requests/{requestId}/approve` | Owner confirms the exact reviewed cancellation amount |
| POST | `/adjustment-requests/{requestId}/reject` | Owner rejects an undecided request |

Activation body: `packageId`, `clinicalConfirmationId`, `authorizationReference`, `idempotencyKey`. Browser money is never accepted. Coverage starts at server `activated_at`, never selection, admission or payment time. Snapshot includes scope, package definition, structured coverage, included services/quantities, price/currency, included accommodation tariff/category/duration, explicit admission-fee inclusion, actor and authorization. A pre-activation admission fee is never automatically absorbed, even when the package inclusion flag is true. Old free-text definitions require explicit structured validation before activation. The activation permission is seeded without granting it to any role.

`service-delivery` body: `serviceType` (`LAB`/`RADIOLOGY`), `sourceId`, actual `performedAt`, and `confirmationReference`. Clinical roles and canonical source/hospital/branch/patient are validated. Clinical orders are never created by package activation. The existing lab and imaging charge services consume included quantities idempotently, retain historical tariff evidence and post explicit covered zero amounts instead of duplicate service fees. Unverified service times block affected package charging rather than inferring coverage from order creation or billing time.

Cancellation approval body: `confirmedAdjustment` (use preview `adjustmentExact`) and `reason`. Delivered historical tariff amounts determine the note; invoices remain intact. Cancellation involving accommodation requires completed authoritative occupancy for its reconciliation. Active-stay accommodation cancellation remains a documented limitation. Conversion posting is explicitly blocked pending approved replacement effective-time and consumed-benefit treatment; requests and Owner rejection remain available.

## Approved rolling-cycle formula

Admission-wide 24-hour cycles never restart on transfer. Each completed cycle sums locked daily tariffs weighted by exact segment duration / 24 hours. The final partial cycle is entirely waived when its duration is at most two hours, including every transfer in that partial cycle. Otherwise it charges one full-day amount weighted by each segment duration / the duration of that final partial cycle. Earlier completed cycles are untouched. BigDecimal calculations use deterministic four-decimal rounding with an explicit residual allocation so segment and cycle totals reconcile exactly.

Package-covered intervals are split at activation and expiry while preserving the same admission clock. Included-category base rent is zero for the covered period; eligible upgrades use the nonnegative difference from the package's locked included tariff. No automatic downgrade refund is generated.

## Operational limits

Unpriced emergency admissions/occupancy continue under the existing privileged admission/assignment workflow and create durable financial review records, without invented zero tariffs. Missing historical tariff evidence blocks final financial reconciliation. The generic outstanding-balance exception does not manufacture missing historical tariff snapshots. Published configuration/history is preserved; no application database reset is part of verification.
