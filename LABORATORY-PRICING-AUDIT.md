# Laboratory implementation audit — 2026-10-25

Audit completed before code changes.

- Existing: laboratory test/sample masters, order/item snapshots, samples, results, reports, catalog CRUD and soft deactivation; shared owner service price history; PostgreSQL/Flyway; audit service; persisted notification queue with retry/read/clear semantics; owner pricing UI and invoice/payment services.
- Security gaps: catalog list is unscoped, get lacks explicit organization check, catalog mapper accepts financial amounts. Existing catalog is organization-wide, without branch ownership. Changing it to branch ownership would require a catalog-sharing policy and legacy-data mapping.
- Pricing gaps: lab pricing ignores branch scope, has no optional MRP/selling fields, effective resolution depends on owner reads writing catalog projections, order creation reads the projection. Bulk lacks durable preview/idempotency. Existing service versions can be reused, with a new immutable PUBLISHED lab variant rather than rewriting old migrations.
- Packages: no laboratory package catalog/composition history exists. IPD packages are a distinct product and must not be reused as laboratory packages.
- Billing: generic patient charges reference service masters rather than laboratory order items. No verified mapping from laboratory tests to service masters exists. A dedicated order-item charge association is needed to prevent duplicate charges without suppressing independent orders.
- Reuse: AuthorizationService, AuditService, JdbcTemplate transactions, service_price_versions, NotificationService enqueue/dispatch/retry, global notification inbox, React Query, existing layouts/API client.
- Required changes: forward migration after V72; immutable lab versions, durable bulk preview rows, optional price fields, catalog metadata/master foundations, package composition persistence, billing version references. Dedicated /api/v1 laboratory pricing API avoids conflicting legacy routes.
- Policy dependencies: discount stacking/eligibility/approval and legally verified laboratory tax treatment are not established by catalog pricing. Do not publish invented tax or discount rules. Future cancellation remains governed by existing policy and must not edit new immutable versions.
- Compatibility: working tree contains extensive pre-existing staged and unstaged changes; preserve them. Repository uses Java 25 despite prompt naming Java 21; retain existing toolchain. Preserve historical catalog prices, orders, invoices and migrations. New resolution must consider legacy effective versions while preventing future override suppression of central rates.
- Frontend: existing owner generic pricing screen is reusable infrastructure, but laboratory requires dedicated scoped preview/history and admin catalog pages. Add navigation using existing router/layout.

This audit is a gap inventory, not a claim that missing capabilities are implemented or verified.
