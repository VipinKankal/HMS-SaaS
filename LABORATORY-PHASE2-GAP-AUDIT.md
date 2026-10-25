# Laboratory Phase 2 Gap Audit — 2026-10-25

## Current implementation

- **IMPLEMENTED:** V73 immutable laboratory test pricing, persisted preview/publish, effective central/branch resolution, audit, and price-version reference on lab order items. V74 is the latest subsequent migration and belongs to IPD optimistic locking.
- **IMPLEMENTED:** Existing laboratory test/sample catalog, doctor order, laboratory staff sample/result/report workflows, shared patient charges/bills/payments, notification read/clear storage, and IPD package module.
- **PARTIALLY IMPLEMENTED:** Test catalog UI and owner test-pricing UI. Catalog still lacks category, billing-unit, turnaround-hours, preparation, and actor metadata. Current tests remain organization-owned, with no per-branch clinical catalog.
- **NOT IMPLEMENTED:** Lab-only package catalog/composition versions and composition-bound package prices. IPD package entities and routes are a separate product; no reuse planned.
- **NOT IMPLEMENTED:** Lab order-item to patient-charge/invoice association and unique charge key. Generic billing requires `service_id` and resolves item labels from `service_masters`; lab tests have no verified mapping.
- **PARTIALLY IMPLEMENTED:** Bulk rows can be individually priced and published all-or-nothing. Percentage/fixed operations, import/export, category filters, and select-all are absent.
- **BLOCKED:** Live discount application is dependent on approved stacking, eligibility, and approval policy. Tax publication/application is dependent on verified laboratory service tax treatment.
- **PARTIALLY IMPLEMENTED:** Existing persistent notifications can be reused, but catalog/pricing delivery and a dedicated owner alert filter/deep-link surface need verification and completion.
- **NOT IMPLEMENTED:** Billing-backed lab analytics distinguishing ordered, billed, paid, voided, and refunded events.

## Security and compatibility findings

- **RISK:** Existing catalog records are organization-scoped. Preserve this ownership. Branch boundaries must be enforced through authenticated branch assignments for mutations and branch-scoped operational access.
- **RISK:** Existing clinical tests may have null legacy prices and incomplete metadata. A safe migration must retain nulls until an authorized admin completes data; no clinical classification should be inferred.
- **RISK:** Order items already snapshot an effective version at order creation. Reuse that snapshot for billing to avoid inventing invoice-time repricing behavior.
- **VERIFIED:** Repository POM targets Java 25 (`java.version=25`); the available command-line JDK is Java 21. No Maven wrapper is present. Java 21 must be tested explicitly and any release incompatibility documented.
- **VERIFIED:** Git contains extensive pre-existing staged and unstaged changes, including V73, V74 and owner-pricing work. Preserve all unrelated changes and migrations.

## Planned safe implementation boundary

Add only new forward-only migrations after V74. Keep package definitions and composition history separate from IPD packages. Link each lab charge to its source order item with a unique key. Preserve charge-time price/version snapshots. Leave unapproved discount/tax rules draft-only and non-billable. Do not publish or modify production data during verification.
