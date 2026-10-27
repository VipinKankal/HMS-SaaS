# Owner laboratory pricing audit

Audit date: 2026-10-25. This audit precedes changes made for this request.

## Existing implementation

The working tree already contains LaboratoryPricing, LaboratoryPricingController,
LaboratoryPricingNotifications, owner LaboratoryPricingPage/PricingPreview, admin
catalog pages, and laboratory billing endpoints. These are pre-existing changes,
including untracked files, and must be preserved. The shared OwnerPricingService,
service_price_versions, audit service, durable notification queue, patient billing,
and doctor fee preview/version infrastructure already exist.

V71/V72 implement doctor fee/follow-up behavior. V73 adds laboratory immutable
versions and persisted preview operations; V74 belongs to IPD. V75 adds catalog
metadata, package composition tables and billing references. V76 is the latest
migration and adds package prices and draft financial policy tables. No active
AGENTS.md was found; the root file is already staged for deletion.

## Confirmed gaps

- Owner pricing supports individual bulk rows, scope, preview, publish and history;
  percentage/fixed adjustments, import/export, analytics and package pricing flows
  are absent. Catalog currently labels the latest scheduled scope price without
  separately showing the effective branch/central price.
- Billing SQL selects a nonexistent result column, does not fall back to central
  pricing and throws on an empty result. Billing recalculates historical rates
  instead of using the order snapshot. Charge service IDs incorrectly reference
  test IDs despite the service-master foreign key. Retries conflict, and several
  billing reads lack branch/role checks. Invoice items do not propagate lab IDs.
- V76 uses COALESCE inside a table UNIQUE constraint. PostgreSQL requires an
  expression index for this form. An additive migration cannot repair a preceding
  migration that fails to parse. V76 is preserved pending an authorized migration
  correction; schema integration is blocked until resolved.
- Package definitions have schema foundations but no complete ordering/billing
  lifecycle or clinical package inclusion contract. No package charge suppression
  should be inferred from unrelated test orders.
- Discount stacking, eligibility and tax applicability are unapproved. No rates
  or financial application rules will be invented.
- Existing notification reconciliation implements publication/effective events;
  full recipient and deduplication integration verification remains necessary.

## Preservation and verification boundary

Extensive staged/unstaged changes and deleted reports predate this task. No reset,
historical migration rewrite or doctor fee refactor is authorized. Verification
must distinguish unit/build checks from authenticated application and PostgreSQL
schema checks. No production readiness claim is warranted by existing reports.

## Follow-up audit, 2026-10-26

Other work changed this workspace during execution. The user agreed to pause
overlapping edits. The initial findings above describe the initial snapshot,
not the final implementation. V76 was corrected externally to use an expression
index; this task did not rewrite it. Existing deployment checksums remain
unverified. Additional external migrations reached V87 before this task added
V88. V77 and V88 are this task's additive preview changes.

The final tree also contains pre-existing/concurrent package catalog, discount,
tax and owner pages. These were inspected and reused. Confirmed remaining gaps
were direct package publication without persisted confirmation, inability to
select unpriced packages, draft policy scope validation, placeholder analytics,
and missing receptionist laboratory billing UI. These gaps are addressed as
described in OWNER-LAB-PRICING-IMPLEMENTATION-REPORT.md.

Standalone laboratory packages still have no package purchase/order-to-invoice
association. Catalog membership alone cannot safely prove that an investigation
has already been purchased in a package. Existing IPD package coverage is a
separate workflow and was preserved. A laboratory package billing contract is
required before implementing independent laboratory package charge suppression.
