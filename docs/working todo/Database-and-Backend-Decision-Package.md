# HMS SaaS Consolidated Database and Backend Decision Package

Updated: 2026-10-10

**Status:** Recommendations for owner review only. This package does not approve a schema or product decision and does not amend Document 02 or the existing decision register. Current D-01/D-01A, D-02 Stage 1/Table 19, Batch 1, and Batch 2 approvals remain the only recorded approvals.

## Approval rule

For each item, the accountable owner should record **approve**, **reject**, or **revise**, the exact scope and any exceptions. After approval, update the existing decision register through the project's normal review process, then update migrations, entities, validation, API contracts, and tests. Until then, keep source requirements, currently implemented defaults, and pending decisions separate.

Source authority: Document 02 remains authoritative for schema statements. The Backend Specification and Security/RBAC Specification define application behavior. The Database Design Decision Register records which implementation policies have owner approval.

## Consolidated decisions

### D-02 — Nullability for source-unmarked columns

- **Issue/status:** Requiredness remains unspecified for unmarked columns (including Tables 19–21 and 23–103 except the approved Table 19 fields). Implemented nullable columns are conservative implementation defaults, not business approvals.
- **Source evidence:** Document 02 marks Required on Tables 01–18 and 22; its other table definitions give only name/type. Register D-02 explicitly prohibits inferring nullability from omission.
- **Impact/dependencies:** Inserts, API validation, entity optionality, migration compatibility, and clinical/financial record completeness. Coordinate with FK optionality (D-03), conditional rules (D-06), and tenant rules (D-10).
- **Recommended option:** Approve nullability field by field within one review decision per domain, recording source markers, owner rationale, exceptions, and compatibility/backfill needs. Keep unreviewed fields unresolved.
- **Alternatives:** Approve a documented shared policy with named exceptions; or leave affected fields nullable pending workflow review.
- **Approval owners:** Product/domain owner for each domain, with clinical/privacy, finance, security, and database architecture review as applicable.

### D-05 — Uniqueness and comparison scopes

- **Issue/status:** Only Batch 1 and Batch 2 scopes have explicit owner approval. D-05 leaves the other listed constraints, vague scopes, normalization, and case behavior unresolved. The source says `gender_masters.code` “should” be unique; that is not an approved constraint. `doctor_profiles.user_id` is described as “usually” unique and its prior hard constraint was removed in V8. Existing constraints on other tables must not be mistaken for approval.
- **Source evidence:** Document 02 table-level Unique sections and §117; decision register D-05 lists affected columns and explicit boundaries.
- **Impact/dependencies:** Duplicate identities/codes, login lookup ambiguity, migration failure on existing duplicates, and repository lookup assumptions. Coordinate email uniqueness with authentication; coordinate concurrency checks with D-12.
- **Recommended option:** Approve exact stored-value or composite scopes per source statement, explicitly classify “should/usually/appropriate scope” cases, and decide case/whitespace/Unicode behavior. Keep `gender_masters.code` and `doctor_profiles.user_id` unconstrained until exact policy is approved.
- **Alternatives:** No constraint with application duplicate warnings; exact global uniqueness; or a specifically scoped composite/partial unique rule after its scope and null behavior are approved.
- **Approval owners:** Product/domain owner, identity/security owner for login identities, and database architecture.

### D-03 — Additional FK targets and optionality

- **Issue/status:** Document 02 explicitly names 11 FK targets. Register approval covers only the five Batch 1/2 targets; the six involving subscriptions, user_credentials, and patients are not yet covered by an approved D-03 subdecision. Other relationship-map UUIDs remain candidates, not FK requirements.
- **Source evidence:** Document 02 table-level FK lists and relationship maps; D-03 explicitly limits approved implementation scope to Batch 1/2.
- **Impact/dependencies:** Referential integrity, nullable fields, delete/update actions (D-04), and tenant consistency (D-10). V4–V7 currently implement additional explicitly listed FKs, but their existence in the migration is not owner approval.
- **Recommended option:** Record the complete explicit-FK inventory as approved targets, including each column's optionality, while separately reviewing inferred actor/domain references. Preserve UUID type compatibility.
- **Alternatives:** Approve only the existing five FK targets and keep six explicit targets for a separate approval; or approve selected explicit targets only.
- **Approval owners:** Data/domain owner plus database architecture; security/privacy for identity references.

### D-04 — FK delete/update actions

- **Issue/status:** RESTRICT/RESTRICT/NOT DEFERRABLE is approved for Batch 1/2 only. Current V4–V7 use restrictive actions for additional FKs, but those actions remain unapproved.
- **Source evidence:** Document 02 generally discourages physical deletion and says company cannot be deleted while organizations exist, without specifying actions per FK. Register D-04 records exact boundaries.
- **Impact/dependencies:** Data loss/retention, deletion workflows, migration compatibility, and FK indexes (D-07). Depends on D-03 and lifecycle/retention (D-11).
- **Recommended option:** Prefer RESTRICT/NO ACTION plus explicit status/archival workflows for retained records, then approve exceptions one relationship at a time.
- **Alternatives:** CASCADE for explicitly owned disposable children; SET NULL for approved optional references; soft-delete-only application behavior.
- **Approval owners:** Product/domain owner, compliance/records owner for clinical/financial data, and database architecture.

### D-10 — Tenant and branch consistency

- **Issue/status:** The source requires a branch associated with a record to belong to the same organization where both scopes apply. The exact affected table list, optional-branch cases, and enforcement mechanism are unresolved. Independent FKs do not enforce the pairing.
- **Source evidence:** Document 02 §§3 and 118; subscription narrative; D-10.
- **Impact/dependencies:** Cross-tenant exposure, query filters, repository/service contracts, and composite FK/index design. Depends on D-03, D-02, D-05, and D-07.
- **Recommended option:** Approve a complete table/column inventory and optionality rules, then enforce `(organization_id, branch_id)` consistency with composite FKs where practical and matching service-level authorization. Do not trust client-supplied tenant IDs.
- **Alternatives:** Database composite constraints; centralized tenant-aware repositories/services with documented compensating database controls; staged enforcement after data cleanup.
- **Approval owners:** Security/tenant-isolation owner, product/domain owners, and database architecture.

### D-08 — Non-ID database defaults

- **Issue/status:** IDs are application-assigned UUIDv4 with no DB default. No general non-ID default policy is approved outside Batch 1/2.
- **Source evidence:** Table definitions provide no `DEFAULT` clauses; D-08 prohibits assuming zero, false, current time, or a status.
- **Impact/dependencies:** Creation workflows, old-data migrations, service defaults and API omitted-field semantics. Coordinate with state/lifecycle (D-06) and timestamps (D-09).
- **Recommended option:** Keep non-ID SQL defaults absent unless a field's exact default and owning layer are approved. Prefer explicit service/application assignments where the workflow defines a value.
- **Alternatives:** Field-specific database defaults; application defaults; required caller input.
- **Approval owners:** Domain owner and application/database architecture; finance owner for monetary values.

### D-09 — Timestamp ownership, UTC, and audit actors

- **Issue/status:** All timestamps are typed as `TIMESTAMPTZ` where specified. Application-owned UTC `created_at`/`updated_at` behavior is approved for Tables 01–06 only. Ownership and update behavior elsewhere remain unresolved; local `DATE`/`TIME` values need the associated hospital/branch timezone at interpretation.
- **Source evidence:** Document 02 §2.2–2.3; D-09; approved B1-D09-01 and B2-D09-01.
- **Impact/dependencies:** ORM lifecycle, API serialization, scheduled jobs, audit accuracy, and timezone conversion. Depends on actor FK approvals (D-03) and timezone semantics.
- **Recommended option:** Extend application-owned UTC instants only after domain approval; define which fields are mandatory, who sets them, and whether updates are immutable/triggered. Interpret schedule wall-clock times with the selected branch timezone.
- **Alternatives:** Application ownership; database trigger ownership; mixed ownership by table with an explicit contract.
- **Approval owners:** Application architecture, operations/timekeeping owner, and each domain owner.

### D-06 — Checks, status values, and lifecycle transitions

- **Issue/status:** No table defines a concrete SQL CHECK or complete allowed-value list. Narrative examples and status names are not complete state machines.
- **Source evidence:** Document 02 §1 and table narratives; D-06; Backend Specification's state-transition and validation requirements.
- **Impact/dependencies:** API validation, persistence rules, transitions, historical corrections, and concurrent updates. Depends on domain owners and D-12.
- **Recommended option:** For each implemented workflow, approve allowed values, transition graph, terminal states, null semantics, and whether DB CHECK constraints are appropriate. Keep generic migrations free of guessed checks.
- **Alternatives:** DB CHECK for stable enumerations; lookup/master tables for configurable values; service-only transition rules backed by constraints for race-sensitive invariants.
- **Approval owners:** Domain/product owner; clinical owner for clinical state; finance owner for payment/refund state; database architecture.

### D-07 — Index set

- **Issue/status:** No concrete standalone index set is approved. Document 02 names access-pattern categories without a query inventory.
- **Source evidence:** Document 02 §116; D-07.
- **Impact/dependencies:** Search latency, tenant filtering, write amplification, storage, and FK action costs. Depends on D-03, D-05, D-10, workload/query plans, and D-12.
- **Recommended option:** Approve an index matrix from actual endpoint queries and measured plans; include FK coverage, tenant filters, and exact uniqueness indexes only after their scopes are approved.
- **Alternatives:** Minimal FK/unique coverage first; workload-driven phased indexes; broader indexes only after measured evidence.
- **Approval owners:** Database/application architecture with product query owners and operations.

### D-11 — Audit immutability, sensitive data, and retention

- **Issue/status:** Source requirements prohibit plaintext password/token storage, credentials in audit snapshots, and DICOM image binaries in PostgreSQL; audit logs are append-only. Retention, access policy, redaction, and encryption/tokenization choices are unresolved.
- **Source evidence:** Document 02 Tables 09–10, 26, 70, 97–98, 102 and §§120–121; Security/RBAC Specification §§62–70; D-11.
- **Impact/dependencies:** Privacy/regulatory compliance, storage, delete workflows, access review, audit evidence, and operational cost. Coordinate patient billing and SaaS billing retention independently.
- **Recommended option:** Enforce append-only behavior using restricted DB/application permissions, define an allowlist/redaction policy for audit snapshots, and approve domain-specific retention and crypto policies before production data use.
- **Alternatives:** DB role/trigger enforcement; append-only service with separate audit store; immutable external archive plus database index.
- **Approval owners:** Security/privacy, legal/compliance/records owner, and each clinical/finance domain owner.

### D-12 — Concurrency invariants

- **Issue/status:** The source requires race-safe appointment booking, active bed assignment, number allocation, coupon limits, payment/refund, and subscription transitions, but exact predicates and mechanism are unresolved.
- **Source evidence:** Document 02 Tables 33, 36, 50, 87 and §122; Backend Specification §§50, 53, 55; D-12.
- **Impact/dependencies:** Duplicate booking, double assignment, number collisions, over-redemption, and duplicate financial operations. Depends on D-05, D-06, D-07 and idempotency contracts.
- **Recommended option:** Approve each invariant's predicate first (including time overlap and active-state definitions), then select transaction isolation, lock, exclusion/unique index, compare-and-set, or idempotency mechanism and test it against PostgreSQL.
- **Alternatives:** Optimistic locking; pessimistic row locks; database uniqueness/exclusion constraints; transactionally stored idempotency keys.
- **Approval owners:** Scheduling/operations owner, IPD owner, finance/platform owner, and database architecture.

### D-13 — Polymorphic document and audit ownership

- **Issue/status:** `documents.entity_type/entity_id` and `audit_logs.entity_type/entity_id` are polymorphic. A conventional single FK cannot enforce these targets; allowed types and retention/deletion behavior are unresolved.
- **Source evidence:** Document 02 Tables 100 and 102, §115; D-13; Backend Specification DTO/authorization requirements.
- **Impact/dependencies:** Orphan references, authorization, queryability, and retention. Depends on domain inventory, D-03/D-04, and D-11.
- **Recommended option:** Keep the polymorphic pair without pretending it is a relational FK, but validate entity type against an explicit registry and authorize against the resolved owner. Consider a link table if stronger relational integrity is required.
- **Alternatives:** Explicit nullable FKs for a small stable type set; normalized document-link table; registry-backed polymorphism plus periodic orphan checks.
- **Approval owners:** Document/audit domain owner, security/privacy, compliance, and database architecture.

### Backend identity, authentication, and RBAC contract

- **Issue/status:** JWT creation/validation and protected routes exist, but login, refresh, logout, password-change, RBAC lookup, and organization/branch APIs do not. The backend spec's login-by-email flow depends on user identity scope; D-05 leaves `users.email` uniqueness/normalization policy open. Refresh rotation says revoke according to policy but does not define lifetime, reuse detection, grace period, or all-device logout. Login also depends on lockout thresholds, status meanings, role/permission and branch-scope resolution. Code now supplies BCrypt strength 12 as an adaptive `PasswordEncoder` option allowed by the security specification; this code choice is not recorded as an owner approval and needs production cost/compatibility acceptance before credential workflows rely on it.
- **Source evidence:** Backend Specification §§10–15, 43–52; Security/RBAC Specification §§4–14, 27–35, 86–90; Tables 08–10; D-05, D-09, D-10, D-11.
- **Impact/dependencies:** Account ambiguity, token invalidation, credential stuffing protection, authority freshness, branch access, and tenant isolation. An access token containing roles alone does not implement granular permission/resource checks.
- **Recommended option:** Approve identity lookup scope and canonicalization, lockout/rate-limit values, password encoder and migration/rehash behavior, access/refresh lifetimes and rotation/reuse policy, revocation/token-version semantics, exact claims, and current role/permission/branch resolution before enabling auth endpoints. Keep patient-portal identity separate.
- **Alternatives:** Globally unique normalized email; organization-scoped email with an organization selector; opaque refresh sessions with rotation; short-lived access tokens backed by a revocation/version check.
- **Approval owners:** Identity/security product owner, security engineering, tenant/product owner, and privacy/compliance.

### Organization and branch API contract

- **Issue/status:** No production organization/branch controllers or services exist. Their hierarchy is defined, but create/update lifecycle, editable fields, soft-delete semantics, scoped codes, caller authority, and tenant enforcement are not a complete endpoint contract.
- **Source evidence:** Backend Specification §§3, 9, 66–67; Security/RBAC Specification §§3–5, 16–19; Document 02 Tables 01–03; D-04, D-05, D-10.
- **Impact/dependencies:** Cross-company access, duplicate codes, organization ownership, branch moves, user assignments, and data retention.
- **Recommended option:** Approve request/response DTOs, role/permission matrix, code scopes, allowed status transitions, branch reassignment policy, and audit requirements; then implement service authorization before controllers.
- **Alternatives:** Company-admin-only creation with immutable organization ownership; staged admin endpoints with no branch moves; lifecycle through support tooling.
- **Approval owners:** Product/platform owner, tenant security owner, and company/hospital operations owner.

## Billing separation invariant

Patient/Hospital Billing and Company-to-Hospital SaaS Billing stay separate, including their tax records, permissions, lifecycle, retention, and approval owners. This package makes no cross-billing recommendation and authorizes no shared tax or payment workflow.
