# Owner laboratory pricing API

Updated: 2026-10-26. All paths below start with `/api/v1`. Use the application's
existing authenticated session/JWT and branch context. Responses use the existing
`{success,data,message,...}` envelope. Hospital identity is never accepted from a
pricing request. Price publication requires `HOSPITAL_OWNER`.

## Test pricing

| Method | Path | Purpose |
|---|---|---|
| GET | `/laboratory/pricing?branchId=&search=` | Catalog, latest scope version, current effective price, upcoming amount, category and publisher |
| POST | `/laboratory/pricing/preview` | Validate and persist 1–500 individual price rows |
| POST | `/laboratory/pricing/adjustments/preview` | Calculate exact/fixed/percentage adjustments on the server and persist a valid preview |
| POST | `/laboratory/pricing/operations/{id}/publish` | Confirm a preview; transactional and retry-safe |
| GET | `/laboratory/pricing/history/{testId}?branchId=` | Immutable history for the selected scope |
| GET | `/laboratory/pricing/effective/{testId}?branchId=` | Current effective price; clinical/front-desk roles use their authenticated branch |

Individual preview example:

```json
[{"testId":"<test UUID>","branchId":null,"price":"100.0000","mrp":null,
  "sellingPrice":null,"effectiveFrom":"2026-12-01T04:30:00Z",
  "reason":"Approved initial pricing","baseVersionId":null}]
```

For a revision, use `latest_version_id` from the catalog as `baseVersionId`.
Adjustment rows replace `price`/`mrp`/`sellingPrice` with `method` and `amount`.
Methods: `EXACT`, `FIXED_INCREASE`, `FIXED_DECREASE`, `PERCENT_INCREASE`,
`PERCENT_DECREASE`. Relative methods require a current effective rate. Monetary
results use BigDecimal with four-place HALF_UP rounding. Negative amounts,
overflow and percentage decreases greater than 100 are rejected.

Previews return `operationId`, `valid`, and rows containing `change`, `errors`,
`oldPrice`, `newPrice`, `difference`. Invalid batches never publish partially.
Previews expire after 30 minutes. Publication rechecks both the latest scope
version and effective branch/central base, catalog status and tenant scope.
Examples of actionable error codes: `LAB_PREVIEW_STALE`, `LAB_PREVIEW_EXPIRED`,
`LAB_BRANCH_ACCESS_DENIED`, `LAB_BATCH_INVALID`, `LAB_AMOUNT_INVALID`.

## Import, export and analytics

| Method | Path | Purpose |
|---|---|---|
| GET | `/laboratory/pricing/template?format=csv` | Download CSV or XLSX template |
| POST | `/laboratory/pricing/import/preview` | Multipart `file`; validated persisted preview only |
| GET | `/laboratory/pricing/export?branchId=&view=CURRENT&format=csv` | CSV/XLSX; views CURRENT, PENDING, UPCOMING, HISTORY |
| GET | `/laboratory/pricing/analytics?branchId=&from=&to=` | Actual order activity, invoice revenue and historical price changes |

Template columns: `Test ID,Branch ID,Price,MRP,Selling Price,Effective Date,Reason,Base Version ID`.
Dates require an explicit timezone. Transfers are bounded to 2 MB and 500 data
rows; XLSX additionally limits expanded content to 10 MB and 100 ZIP entries,
disables external XML entities and rejects formula cells. Exported text is
protected against spreadsheet formula interpretation. CURRENT/PENDING exports
require an explicit effective date and reason before being imported for changes.
Large exports exceeding the transfer row bound fail rather than truncate.

Analytics defaults to the last 30 days; `from`/`to` accept ISO instants. Results
include `summary`, `activity`, `revenue`, `priceChanges` and an attribution note.
Collections/refunds use the existing invoice-line-share analytics convention;
they are labelled attributed amounts, not direct test-level cash allocations.

## Package pricing

| Method | Path | Purpose |
|---|---|---|
| GET | `/laboratory/package-pricing/catalog?branchId=&search=` | Existing packages including unpriced definitions and current composition |
| GET | `/laboratory/package-pricing?branchId=&search=` | Existing price-version list |
| POST | `/laboratory/package-pricing/preview` | Persist a price preview and return included clinical tests |
| POST | `/laboratory/package-pricing/operations/{id}/publish` | Revalidate and publish the persisted preview |
| GET | `/laboratory/package-pricing/{priceId}` | Read a package price version |
| GET | `/laboratory/package-pricing/history/{packageId}?compositionVersion=&branchId=` | Package price history |

Package preview fields: `packageId`, `compositionVersion`, `branchId`,
`packagePrice`, optional `mrp`, optional `hospitalSellingPrice`, `effectiveFrom`,
`reason`. Amounts may be sent as decimal strings. The preview returns its ID,
old/new prices, request and `includedTests`. Publication is bound to the current
active composition and authorized active tests. Scope/effective-base changes
invalidate the preview. Published package prices cannot be updated or deleted.

The previous direct POST to `/laboratory/package-pricing` is replaced by the
preview/confirmation endpoints; the owner caller is migrated accordingly.

## Receptionist laboratory billing

| Method | Path | Purpose |
|---|---|---|
| GET | `/laboratory/billing/order-items/{id}/charge-preview` | Authorized order snapshot and existing charge amount |
| POST | `/laboratory/billing/order-items/{id}/charge` | Create or return the same source-linked charge |
| GET | `/laboratory/billing/order-items/{id}/billable` | Compatibility endpoint: true means a charge already exists |

`HOSPITAL_ADMIN`/`RECEPTIONIST` may create charges; an owner may preview/read.
Non-owners must match the authenticated branch. Prices come from the stored order
snapshot and version, never client amounts or later catalog revisions. Unpriced
legacy orders require pricing review rather than silent repricing. Use existing
`POST /patient-bills` and `POST /patient-bills/{id}/issue` for invoices. Existing
billing permissions remain required. Laboratory invoice items retain the source
order-item ID. Generic laboratory service charging is rejected to prevent bypass.

Discount/tax draft endpoints remain owner-only. Drafts validate hospital/branch
scope. Activation and nonzero laboratory bill adjustments remain blocked until
approved policy exists. Standalone laboratory package ordering/billing is not
introduced by these endpoints; IPD package coverage remains a separate workflow.
