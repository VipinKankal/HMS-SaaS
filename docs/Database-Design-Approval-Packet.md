# HMS SaaS Database Design — Approval Packet

**Status:** D-01, D-01A, D-02 Stage 1, the Table 19 `hospital_settings` field-level record, and the Batch 1 Tables 01–03 and Batch 2 Tables 04–06 subdecisions are **APPROVED** as database design decisions. Batch 2 covers its three approved FKs, restrictive non-deferrable actions, three approved unique constraints, no non-ID defaults, application-owned UTC `TIMESTAMPTZ` timestamps, and plan company ownership. Its code-normalization policy, domain validations, extra indexes, and downstream subscription eligibility remain deferred. All other D-03–D-13 matters remain **PROPOSED — NOT APPROVED**.
This packet is for human review only. It does not amend the canonical specification, approve a design, or authorize SQL generation. No database or migration changes are included.

**Sources read completely:** [Canonical Database Specification](02-Database-Specification-103-Tables/Database-Specification-103-Tables.md) (§§1–125; 103 table entries) and [Database Design Decision Register](Database-Design-Decision-Register.md) (13 decisions plus D-01A; 103 table mappings; 1,104 column entries). Evidence references below point to the canonical specification unless they name a decision-register entry. Appendix A maps every table to the relevant decision IDs.

## D-01 — Primary-key columns and ID assignment policy — APPROVED

- **Canonical specification explicitly says:** §2.1 prefers UUID business keys and illustrates `id UUID PRIMARY KEY`; Table 01 explicitly identifies `id` as its PK. All 103 table lists contain an `id UUID` column.
- **Canonical-document gap:** The canonical document does not specify UUID version or generation API; approved sub-decision D-01A resolves that project-level choice.
- **Approved policy:** All 103 tables use `id UUID PRIMARY KEY`; the application generates IDs; there is no database ID-generation default; foreign keys referencing IDs use UUID-compatible columns.
- **Benefits / risks / compatibility:** A consistent key shape, ID availability before insert, and compatible FK types. PostgreSQL supports native UUID values. The exact UUIDv4 generation is approved under D-01A.
- **Affected tables/columns:** `id` in all 103 tables; generation behavior for all inserts.
- **Impact:** Tenant isolation: indirect; patient privacy: no direct effect; financial integrity: indirect; auditability: indirect.
- **Review:** Database architect.
- **Approval status:** **APPROVED** (PK/ID assignment policy only; no SQL implementation authorized).

## D-01A — UUID version and Java generation strategy — APPROVED

- **Canonical specification explicitly says:** §2.1 prefers UUID business keys and gives `id UUID PRIMARY KEY` as an example; it does not name a UUID version, generator, or library.
- **Project compatibility evidence:** `backend/pom.xml` targets Java 21 and Spring Boot 4.1.1 with Spring Data JPA. Java 21 documents `java.util.UUID.randomUUID()` as a type 4 UUID factory ([Java SE 21 UUID API](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/UUID.html)). The proposed approach does not depend on Hibernate-specific ID generation.
- **Canonical-document gap:** The canonical document leaves UUID version and generator unspecified; the project decision is settled here.
- **Approved strategy:** Generate UUIDv4 using `java.util.UUID.randomUUID()` in application code and assign the ID before persistence. No dependency change is required.
- **Alternative:** UUIDv7 via a vetted, maintained library. It is time ordered and may improve index locality, but Java 21 has no standard UUIDv7 factory; a library adds maintenance/dependency review and its timestamp component reveals approximate creation time.
- **Benefits / risks / compatibility:** UUIDv4 relies on the existing JDK, adds no package, and does not encode time/node information. Random key order can reduce B-tree locality at high insert rates. UUIDs are identifiers, not authorization secrets. PostgreSQL stores either UUID version in its native UUID type.
- **Affected tables/columns:** `id` in all 103 tables and all application insert paths.
- **Review:** Application architect and database architect.
- **Approval status:** **APPROVED** by the user.

## D-02 — Column nullability

- **Canonical specification explicitly says:** Tables 01–18 and 22 mark columns `Required: YES` or `NO`; §1 says nullability is part of the intended table definition.
- **Missing or ambiguous:** Tables 19–21 and 23–103 omit the `Required` marker for their listed columns. Omission does not state `NULL` or `NOT NULL`.
- **Approved Stage 1 — explicit markers:** The user approved mapping `Required: YES` to `NOT NULL` and `Required: NO` to nullable, preserving each marker and its evidence. This is a database design decision only; implementation is not authorized.
- **Approved field-level record — `hospital_settings` (Table 19):** The user approved `organization_id`, `hospital_name`, `legal_name`, `default_language`, `timezone`, `currency_code`, `date_format`, `time_format`, `created_at`, and `updated_at` as `NOT NULL`; `logo_url` is approved nullable. The Table 19 source markers remain `UNSPECIFIED`. This record settles nullability only for these eleven columns; it does not authorize implementation or settle D-03, D-06, D-08, D-09, or D-10.
- **Narrative qualification — `user_roles.branch_id` (Table 15):** Preserve the marker `NO` and nullable mapping. Separately record that branch-level roles require a branch while organization-level roles may have a NULL branch. Column-level nullability and conditional business-rule enforcement are separate concerns: a nullable column does not enforce branch-level requiredness. The enforcement mechanism remains undecided and must be reviewed with D-03, D-06, and D-10.
- **Narrative qualification — `opd_visits.appointment_id` (Table 34):** Record that NULL is permitted for walk-in visits. Keep overall nullability unresolved because the specification does not fully define the non-walk-in case; do not infer enforcement behavior.
- **Unmarked columns:** Keep every other column without explicit nullability `UNRESOLVED`, unless an explicit source rule or separately approved decision resolves it. Use field-by-field review by default. A shared policy is permitted only when its scope, rationale, exceptions, and approval are recorded explicitly. Approved D-01 independently makes `id` primary keys NOT NULL; it does not create a `Required` marker in Document 02.
- **Review workflow proposal — assignments pending confirmation:** Group review by settings/holidays (Tables 19–21); patient demographics/identifiers (23–26); doctor/scheduling/OPD (27–35); numbering/clinical records (36–44); IPD (45–52); laboratory (53–60); radiology/DICOM (61–70); patient billing (71–82); SaaS billing (83–92); notifications/portal (93–98); and documents/audit/service masters (99–103). Proposed reviewers are the relevant product, tenant-security, clinical/privacy, scheduling, IPD, laboratory, imaging/PACS, finance, platform, communications, and records/compliance owners, with database/application architecture review as appropriate. Assignments await confirmation.
- **Dependencies:** Keep D-03 foreign-key target/optionality, D-06 checks and conditional-rule enforcement, D-08 non-ID defaults, D-09 timestamp ownership, and D-10 tenant/branch isolation separate and undecided; coordinate affected reviews with them.
- **Benefits / risks / compatibility:** Explicit-marker mapping avoids assuming nullability from omissions. Field-level review protects clinical, tenant, financial, and audit semantics; its cost is review effort. PostgreSQL supports both nullable and `NOT NULL` columns, so this is a design decision rather than a type limitation.
- **Affected tables/columns:** All columns in Appendix A; explicit markers in Tables 01–18 and 22, unspecified markers in Tables 19–21 and 23–103.
- **Impact:** Tenant isolation: yes for tenant keys; patient privacy: yes for identity/clinical records; financial integrity: yes; auditability: yes.
- **Review:** Database architect plus domain owners for clinical, billing, identity, and audit fields.
- **Approval status:** **D-02 Stage 1 and the Table 19 `hospital_settings` field-level record APPROVED — database design decisions only; implementation not authorized.** Remaining unmarked-column decisions are unresolved. The domain review workflow is proposed, and reviewer assignments remain pending confirmation.

## D-03 — Explicit foreign keys versus relationship-map candidates

- **Canonical specification explicitly says:** FK sections name `organizations.company_id → companies.id`; `branches.organization_id → organizations.id`; `plans.company_id → companies.id`; `plan_features.plan_id → plans.id` and `feature_id → features.id`; `subscriptions.organization_id → organizations.id`, `branch_id → branches.id`, `plan_id → plans.id`; `user_credentials.user_id → users.id`; and `patients.gender_id → gender_masters.id`, `blood_group_id → blood_group_masters.id`. Relationship maps §§108–115 add conceptual relationships; §118 requires tenant consistency.
- **Missing or ambiguous:** Only seven table sections specify FK targets. The maps do not enumerate every column reference, optionality, or actor-field reference. UUID names such as `doctor_id`, `assigned_by`, or `entity_id` do not alone determine target or semantics.
- **Recommended option:** Enforce the explicitly listed 11 column-level FK relationships. Review all other UUID references in Appendix A against §§108–115 in a separate target matrix; do not infer them from names alone. Alternative: use the relationship diagrams to propose additional FKs, each explicitly marked as a candidate for approval.
- **Benefits / risks / compatibility:** Explicit FKs protect referential integrity. Missing targets left unresolved can permit orphans; guessed targets can encode the wrong user/doctor model. PostgreSQL supports the listed and composite FKs.
- **Affected tables/columns:** The explicit references above plus every other UUID-valued column in Appendix A that may be a reference; `documents.entity_id` and `audit_logs.entity_id` need separate treatment under D-13.
- **Impact:** Tenant isolation: yes; patient privacy: yes; financial integrity: yes; auditability: yes.
- **Review:** Database architect; security reviewer for identity, audit, and patient-reference FKs.
- **Approved Batch 1 subdecisions — Tables 01–03 only:** `B1-D03-01` approves the physical FK `organizations.company_id → companies.id`; `B1-D03-02` approves the physical FK `branches.organization_id → organizations.id`.
- **Approved Batch 2 subdecisions — Tables 04–06 only:** `B2-D03-01` approves `plans.company_id → companies.id`; `B2-D03-02` approves `plan_features.plan_id → plans.id`; `B2-D03-03` approves `plan_features.feature_id → features.id` as physical FKs.
- **Approval boundary:** The two approved targets do not approve any other listed or candidate FK target, optionality rule, tenant-scope enforcement, index, or migration.
- **Approval status:** **APPROVED** only for the Batch 1 and Batch 2 subdecisions above; all other D-03 matters remain **PROPOSED — NOT APPROVED.**

## D-04 — FK `ON DELETE` and `ON UPDATE` behavior

- **Canonical specification explicitly says:** §4 generally avoids physical deletion for healthcare/financial records and prefers lifecycle/status states. Table 01 says a company cannot be deleted if organizations exist.
- **Missing or ambiguous:** No per-FK delete/update actions are specified; the company rule does not say whether enforcement is FK `RESTRICT`, service validation, or both.
- **Recommended option:** Prefer `RESTRICT`/`NO ACTION` for FK deletes and updates; retain business records through status/archive behavior. Consider `SET NULL` or `CASCADE` only with an explicit relationship-specific approval. Alternative: approve cascades only for disposable association rows where history is not required.
- **Benefits / risks / compatibility:** Protects clinical, financial, credential, and audit history. Cascades can cause broad irreversible loss; restrictive actions can complicate retention workflows. PostgreSQL supports these actions.
- **Affected tables/columns:** All FKs approved under D-03 and D-10, including `companies` to `organizations`.
- **Impact:** Tenant isolation: yes; patient privacy: yes; financial integrity: yes; auditability: high.
- **Review:** Database architect plus security/compliance reviewer for clinical, financial, and audit history.
- **Approved Batch 1 subdecision — Tables 01–03 only:** `B1-D04-01` sets `ON DELETE RESTRICT`, `ON UPDATE RESTRICT`, and `NOT DEFERRABLE` for both approved Batch 1 FKs.
- **Approved Batch 2 subdecision — Tables 04–06 only:** `B2-D04-01` sets `ON DELETE RESTRICT`, `ON UPDATE RESTRICT`, and `NOT DEFERRABLE` for all three approved Batch 2 FKs.
- **Approval boundary:** No action or deferrability policy is approved for another relationship.
- **Approval status:** **APPROVED** only for the Batch 1 and Batch 2 subdecisions above; all other D-04 matters remain **PROPOSED — NOT APPROVED.**

## D-05 — Unique constraints and scopes

- **Canonical specification explicitly says:** Exact scopes include `companies.code`; `(organizations.company_id, code)`; `(branches.organization_id, code)`; `features.code`; `(plan_features.plan_id, feature_id)`; `user_credentials.user_id`; `permissions.code`; `(role_permissions.role_id, permission_id)`; `(user_branches.user_id, branch_id)`; `(user_departments.user_id, department_id)`; `(departments.branch_id, code)`; `hospital_settings.organization_id`; `branch_settings.branch_id`; `(patients.organization_id, uhid)`; and `(document_versions.document_id, version_number)`. Table 23 says gender code “should” be unique; Table 27 says `doctor_profiles.user_id` is “usually” unique; Tables 49 and 68 use vague bed and DICOM scopes; Tables 07, 08, and 96 describe policy-dependent uniqueness. §117 gives examples.
- **Missing or ambiguous:** Whether qualified wording is mandatory; exact bed scope (branch or room); DICOM UID integration/PACS scope; email uniqueness and case normalization; subscription uniqueness predicate; portal identity lifecycle; collation and whitespace/case rules.
- **Recommended option:** Preserve exact explicit composite/global scopes. Separately approve the conditional scopes and canonicalization rules before indexing. Alternative: stricter global uniqueness, or narrower organization/branch uniqueness, only where product policy confirms it.
- **Benefits / risks / compatibility:** Prevents duplicates at the right tenant boundary. Wrong scope can block legitimate records or allow collisions. PostgreSQL unique indexes support the scopes; case-folding/partial uniqueness must be explicitly designed.
- **Affected tables/columns:** The columns listed above; `users.email`; `subscriptions.branch_id/status`; `gender_masters.code`; `doctor_profiles.user_id`; `beds.bed_number`; `dicom_studies.study_instance_uid`; `patient_portal_accounts.patient_id` and identity fields.
- **Impact:** Tenant isolation: high; patient privacy: high for email/UHID; financial integrity: high for subscriptions/invoices; auditability: indirect.
- **Review:** Database architect and product/domain owners; security reviewer for sign-in email and patient identifiers; imaging/PACS owner for DICOM scope.
- **Approved Batch 1 subdecisions — Tables 01–03 only:** `B1-D05-01` approves `UNIQUE(companies.code)`; `B1-D05-02` approves `UNIQUE(organizations.company_id, code)`; `B1-D05-03` approves `UNIQUE(branches.organization_id, code)`; `B1-D05-04` approves stored-value uniqueness with no automatic trimming, case normalization, or Unicode normalization. PostgreSQL collation and actual comparison behavior must be verified before implementation.
- **Approved Batch 2 subdecisions — Tables 04–06 only:** `B2-D05-01` approves `UNIQUE(plans.company_id, plans.code)`; `B2-D05-02` approves `UNIQUE(features.code)`; `B2-D05-03` approves `UNIQUE(plan_features.plan_id, plan_features.feature_id)`. These approvals do not extend Batch 1's stored-value comparison policy or approve any normalization policy for Tables 04–06.
- **Approval boundary:** No conditional or vague uniqueness scope, additional index, or canonicalization rule beyond the stored-value policy is approved.
- **Approval status:** **APPROVED** only for the Batch 1 and Batch 2 subdecisions above; all other D-05 matters remain **PROPOSED — NOT APPROVED.**

## D-06 — Check constraints and domain values

- **Canonical specification explicitly says:** §1 expects check constraints. Table descriptions contain examples and workflow rules, but no explicit SQL `CHECK` expression or exhaustive value set is given.
- **Missing or ambiguous:** Allowed values for status/type fields; amount, rate, quantity, and duration ranges; date/time ordering; definitions of “active,” “final,” and “valid.” Examples may not be exhaustive.
- **Recommended option:** Add no check constraints until each domain has an approved exhaustive rule. Alternative: define enumerated value catalogs or checks for narrowly specified invariants; do not derive allowed states from examples alone.
- **Benefits / risks / compatibility:** Database checks can reject invalid writes from every code path. Incomplete domains can reject legitimate future states or fail to protect meaningful rules. PostgreSQL 14 supports checks.
- **Affected tables/columns:** All status/type/value/date/amount fields listed in Appendix A; exact candidate columns require domain approval.
- **Impact:** Tenant isolation: indirect; patient privacy: indirect; financial integrity: high; auditability: medium.
- **Review:** Database architect plus clinical, finance, subscription, and workflow owners as applicable.
- **Approval status:** **PROPOSED — NOT APPROVED.**

## D-07 — Indexes

- **Canonical specification explicitly says:** §116 calls for FK and tenant-query support, and indexes for search, status, and operational dates; it lists examples such as UHID, patient name, email, phone, appointment date, doctor, accession/invoice/receipt/report number.
- **Missing or ambiguous:** No per-table index list, exact query workload, sort order, composite-prefix choices, partial-index predicates, or acceptable write/storage cost.
- **Recommended option:** After D-03, D-05, and D-10 are approved, create an index matrix from actual query patterns and approved FK/unique keys. Ensure FK-side indexes where needed; add partial/expression indexes only for approved predicates. Alternative: minimum FK/tenant indexes first, then workload-driven additions.
- **Benefits / risks / compatibility:** Supports tenant scoping, joins, and search. Over-indexing increases write cost/storage; under-indexing harms query latency and FK operations. PostgreSQL supports B-tree, partial, and expression indexes.
- **Affected tables/columns:** Approved FK columns; `organization_id`/`branch_id`; search/date fields listed in §116; keys identified under D-05/D-10.
- **Impact:** Tenant isolation: high; patient privacy: indirect; financial integrity: medium; auditability: indirect.
- **Review:** Database architect/DBA, informed by backend query owners.
- **Approval status:** **PROPOSED — NOT APPROVED.**

## D-08 — Defaults other than the approved ID-generation policy

- **Canonical specification explicitly says:** Table definitions specify columns/types and some requiredness; no SQL `DEFAULT` clauses or ID-generation mechanism are defined.
- **Missing or ambiguous:** Defaults for status, flags, counters, amounts, and timestamps; whether application or database owns each value. ID generation/default is settled by D-01; UUIDv4 generation is approved under D-01A.
- **Recommended option:** Use no implicit defaults in initial DDL unless separately approved per non-ID field; approve any default with its lifecycle semantics. Alternative: narrowly defined database defaults for invariant values or timestamps, with application behavior aligned.
- **Benefits / risks / compatibility:** Avoids silent behavior and makes inserts explicit. No defaults can require more application input; hidden defaults can produce inconsistent behavior. PostgreSQL supports defaults for these types.
- **Affected tables/columns:** All Appendix A columns where a default might be considered, especially `status`, booleans, `created_at`, sequence counters, and financial amounts. The ID default policy is approved in D-01.
- **Impact:** Tenant isolation: indirect; patient privacy: indirect; financial integrity: high; auditability: high for timestamps.
- **Review:** Database architect and application architect; finance owner for monetary defaults.
- **Approved Batch 1 subdecision — Tables 01–03 only:** `B1-D08-01` approves no non-ID database default for any Batch 1 column unless a field and exact default are separately approved.
- **Approved Batch 2 subdecision — Tables 04–06 only:** `B2-D08-01` approves no non-ID database default for any Batch 2 column.
- **Approval boundary:** This does not decide non-ID defaults outside Tables 01–03.
- **Approval status:** **APPROVED** only for the Batch 1 and Batch 2 subdecisions above; all other D-08 matters remain **PROPOSED — NOT APPROVED.**

## D-09 — Timestamp, timezone, and audit-user behavior

- **Canonical specification explicitly says:** §2.2 requires timezone-aware timestamps and recommends PostgreSQL `TIMESTAMPTZ`; §2.3 says applicable `created_by`/`updated_by` IDs reference users. Tables include timezone fields and schedules using `DATE`/`TIME`.
- **Missing or ambiguous:** UTC/session convention; application versus database timestamp ownership; whether all `created_at`/`updated_at` fields are required; update automation; DST handling for local schedules; which actor columns are actual FKs.
- **Recommended option:** Store instants using `TIMESTAMPTZ` with a UTC convention; interpret schedule `DATE`/`TIME` in the branch timezone. Approve ownership/default/update behavior and actor-reference scope. Alternative: app-managed UTC timestamps versus database-managed timestamps, but use one consistent policy.
- **Benefits / risks / compatibility:** Preserves event instants and hospital-local scheduling separately. Inconsistent timezone or write ownership can shift appointment, billing, and audit times. PostgreSQL 14 supports `TIMESTAMPTZ` natively.
- **Affected tables/columns:** Every `TIMESTAMPTZ`, `TIME`, `DATE`, timezone, `created_at`, `updated_at`, `created_by`, and `updated_by` field in Appendix A.
- **Impact:** Tenant isolation: indirect; patient privacy: medium; financial integrity: high; auditability: high.
- **Review:** Database architect, security/audit reviewer, and hospital scheduling owner.
- **Approved Batch 1 subdecision — Tables 01–03 only:** `B1-D09-01` approves application-owned `created_at` and `updated_at` UTC instants stored as `TIMESTAMPTZ`; the application supplies `created_at` and updates `updated_at` on applicable updates.
- **Approved Batch 2 subdecision — Tables 04–06 only:** `B2-D09-01` approves application-owned `created_at` and `updated_at` UTC instants stored as `TIMESTAMPTZ`; the application supplies `created_at` and updates `updated_at` on applicable updates.
- **Approval boundary:** Display-timezone policy, timestamp behavior outside Tables 01–06, audit-user FKs, and database-owned timestamp automation remain unresolved.
- **Approval status:** **APPROVED** only for the Batch 1 and Batch 2 subdecisions above; all other D-09 matters remain **PROPOSED — NOT APPROVED.**

## D-10 — Tenant and branch integrity

- **Canonical specification explicitly says:** §3 defines company → organization → branch. Table 07 requires organization/branch match. §118 says FKs must preserve tenant consistency, including branch-to-organization consistency on billing records.
- **Missing or ambiguous:** Exact list of child tables where both IDs must match; handling of optional `branch_id`; whether all branch-scoped tables also carry `organization_id`; full target keys and FK actions.
- **Recommended option:** For each approved child pair, enforce a composite FK `(organization_id, branch_id)` to a matching unique key on `branches(organization_id, id)`, alongside approved direct FKs. Do not infer the affected table list from names alone. Alternative: retain only individual FKs plus application checks, which is weaker than the stated DB-integrity goal.
- **Benefits / risks / compatibility:** Prevents cross-tenant branch references even if application validation is bypassed. Adds parent/child keys and indexes; wrong optionality can reject valid rows. PostgreSQL supports composite keys/FKs.
- **Affected tables/columns:** All `organization_id`/`branch_id` pairs, especially `subscriptions`, departments, appointments, admissions, lab/radiology, billing, documents, notifications, and audit rows; candidate parent key `branches(organization_id,id)`.
- **Impact:** Tenant isolation: critical; patient privacy: critical; financial integrity: critical; auditability: high.
- **Review:** Database architect and security/tenant-isolation reviewer.
- **Approved Batch 2 subdecision — Table 04 only:** `B2-D10-01` records that `plans` are company-owned through `plans.company_id`. Downstream organization/branch subscription eligibility and tenant-pair enforcement remain deferred and are not implemented by this decision.
- **Approval status:** **APPROVED** only for the stated Batch 2 subdecision; all other D-10 matters remain **PROPOSED — NOT APPROVED.**

## D-11 — Audit history and sensitive data

- **Canonical specification explicitly says:** Tables 09–10 and 97–98 require hashes, not plaintext credentials/tokens. Table 26 says sensitive identifiers require protection. Table 102 says audit rows are append-only. §§120–121 allow JSONB metadata/snapshots and prohibit credentials in audit snapshots. Table 70 excludes DICOM image binaries from the database.
- **Missing or ambiguous:** Retention durations, access/immutability enforcement, audit snapshot allowlist, encryption/tokenization approach, treatment of identifiers in search/indexes, and DICOM UID/PACS-reference access policy.
- **Recommended option:** Preserve explicit prohibitions; approve audit retention and update/delete controls, sensitive-field allowlists/redaction, access boundaries, and encryption/tokenization where required. Alternative protection mechanisms must be reviewed for lookup and uniqueness impacts.
- **Benefits / risks / compatibility:** Reduces credential, patient, and financial-data exposure while retaining auditability. Encryption/tokenization can affect search/uniqueness and migration complexity. PostgreSQL JSONB is compatible with the specified snapshot use.
- **Affected tables/columns:** `user_credentials.password_hash`; `refresh_tokens.token_hash`; `patient_portal_credentials.password_hash`; `patient_portal_sessions.token_hash`; patient identifiers/contacts/clinical fields; `audit_logs.old_values/new_values`; financial history; DICOM UID/PACS references; document storage references.
- **Impact:** Tenant isolation: high; patient privacy: critical; financial integrity: high; auditability: critical.
- **Review:** **Security/privacy reviewer required**, plus database architect and compliance/audit owner.
- **Approval status:** **PROPOSED — NOT APPROVED.**

## D-12 — Concurrency enforcement

- **Canonical specification explicitly says:** Table 33 requires concurrency-safe appointment booking; Table 36 prohibits `MAX(number)+1` and calls for transactional/atomic allocation; Table 50 requires at most one active assignment per admission and bed; Table 87 says coupon limits must be concurrency-safe; §122 says application checks alone are insufficient for racing operations and lists appointments, beds, numbering, coupons, payments, refunds, and subscriptions.
- **Missing or ambiguous:** Slot-overlap definition; active-assignment predicate; sequence key/reset scope; coupon counter semantics; payment/refund/subscription state predicates; locking/isolation strategy.
- **Recommended option:** Approve each invariant and predicate first, then select transactions plus appropriate DB enforcement (unique/partial/exclusion constraints, row locks, or atomic updates). Alternative: serializable/locking strategies where constraints cannot express the invariant, with retry behavior specified.
- **Benefits / risks / compatibility:** Prevents double-booking, over-allocation, duplicate numbering, and financial races. Wrong predicates can reject valid workflows; isolation alone without retry/error handling may not be sufficient. PostgreSQL offers transactions, constraints, and locking mechanisms.
- **Affected tables/columns:** `appointments` schedule/status fields; `bed_assignments` bed/admission/status/times; `numbering_sequences` scope/counter/reset fields; `saas_coupon_usages` and coupon limits; patient/SaaS payment, transaction, refund, and subscription state fields.
- **Impact:** Tenant isolation: high; patient privacy: indirect; financial integrity: critical; auditability: high.
- **Review:** Database architect plus appointment, IPD, billing, subscription, and platform workflow owners.
- **Approval status:** **PROPOSED — NOT APPROVED.**

## D-13 — Polymorphic document and audit references

- **Canonical specification explicitly says:** Table 100 uses `entity_type`/`entity_id` and allows links to multiple business entity types; Table 102 has generic entity identity; §115 lists document relationships to reports, discharges, bills, receipts, prescriptions, and other entities.
- **Missing or ambiguous:** Allowed entity types, whether references must be database-enforced, what happens when target records are archived, and how cross-tenant references are prevented.
- **Recommended option:** Keep the specified polymorphic columns and do not invent new tables/columns. Approve an allowlist and application integrity checks plus tenant validation; document that no conventional single-table FK can enforce the polymorphic target. Alternative: later approve explicit typed FKs or another model, recognizing that it changes the schema design.
- **Benefits / risks / compatibility:** Preserves the canonical generic relationship model. Application-only checks can miss orphans; replacing it with typed FKs may constrain the extensibility described by the source. PostgreSQL cannot express one ordinary FK target across multiple tables.
- **Affected tables/columns:** `documents.entity_type`, `documents.entity_id`; `audit_logs.entity_type`, `audit_logs.entity_id`; tenant scope on those rows.
- **Impact:** Tenant isolation: high; patient privacy: high; financial integrity: medium; auditability: critical.
- **Review:** Database architect and **security/privacy reviewer required**.
- **Approval status:** **PROPOSED — NOT APPROVED.**

## Dependencies and prioritized approval sequence

1. **D-01:** PK pattern, application ID assignment, no database ID default, and UUID-compatible FK columns are approved. **D-01A:** UUIDv4 via Java 21 `UUID.randomUUID()` is approved under D-01A. D-08 remains open for non-ID defaults.
2. **D-02:** Stage 1 explicit-marker mappings are approved as a design decision only. Resolve remaining unmarked nullability before final FK, unique, check, and concurrency constraints because `NULL` changes their semantics.
3. **D-09 and D-11:** Approve timestamp ownership/timezone and sensitive-data/audit policies before defining audit and historical-record constraints.
4. **D-03:** Complete exact FK targets and optionality; this is prerequisite to referential actions, tenant composite keys, and FK indexes.
5. **D-04:** Choose delete/update action per approved FK, respecting the retention policy.
6. **D-10:** Decide the exact composite organization/branch constraints after D-02/D-03; then record any required parent candidate keys.
7. **D-05 and D-06:** Approve unique scopes, case/normalization rules, and domain value/range rules. These predicates feed later partial indexes and checks.
8. **D-13:** Decide polymorphic reference integrity and tenant checks, coordinated with D-03 and D-11.
9. **D-12:** Define concurrency invariants/predicates after nullability, statuses, uniqueness, and tenant scope are settled.
10. **D-07:** Approve concrete index coverage last, based on final FKs, uniqueness, tenant predicates, and query patterns.

## Appendix A — Table-to-decision coverage

Every row shows D-01 and D-01A as **APPROVED**; the other listed decision areas remain pending. A mapped ID means the table is affected by that decision area; it does not mean a proposed rule has been approved.

| # | Canonical table | Column entries in register | Source line | Decision areas | Approval status |
|---:|---|---:|---:|---|---|
| 01 | `companies` | 18 | 72 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 02 | `organizations` | 19 | 114 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 03 | `branches` | 17 | 160 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 04 | `plans` | 12 | 195 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01, D-01A, D-02 and applicable approved Batch 2 decisions APPROVED; deferred items remain pending |
| 05 | `features` | 8 | 224 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01, D-01A, D-02 and applicable approved Batch 2 decisions APPROVED; deferred items remain pending |
| 06 | `plan_features` | 7 | 251 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01, D-01A, D-02 and applicable approved Batch 2 decisions APPROVED; deferred items remain pending |
| 07 | `subscriptions` | 15 | 278 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 08 | `users` | 12 | 311 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 09 | `user_credentials` | 9 | 345 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 10 | `refresh_tokens` | 7 | 373 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 11 | `login_audit_logs` | 11 | 390 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 12 | `roles` | 11 | 415 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 13 | `permissions` | 8 | 438 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 14 | `role_permissions` | 4 | 466 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 15 | `user_roles` | 8 | 480 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 16 | `user_branches` | 7 | 498 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 17 | `user_departments` | 5 | 516 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 18 | `departments` | 9 | 531 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 19 | `hospital_settings` | 12 | 557 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 20 | `branch_settings` | 9 | 580 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 21 | `holidays` | 9 | 599 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 22 | `patients` | 15 | 616 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 23 | `gender_masters` | 6 | 647 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 24 | `blood_group_masters` | 6 | 661 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 25 | `patient_contacts` | 8 | 684 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 26 | `patient_identifiers` | 8 | 704 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 27 | `doctor_profiles` | 11 | 725 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 28 | `doctor_fees` | 11 | 748 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 29 | `doctor_schedules` | 13 | 767 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 30 | `doctor_leaves` | 9 | 787 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 31 | `doctor_blocked_slots` | 9 | 804 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 32 | `appointment_types` | 10 | 820 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 33 | `appointments` | 16 | 843 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 34 | `opd_visits` | 15 | 868 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 35 | `visit_types` | 8 | 891 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 36 | `numbering_sequences` | 10 | 912 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 37 | `consultations` | 13 | 934 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 38 | `clinical_notes` | 11 | 955 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 39 | `diagnosis_masters` | 8 | 974 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 40 | `diagnoses` | 13 | 989 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 41 | `prescriptions` | 10 | 1011 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 42 | `prescription_items` | 12 | 1028 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 43 | `patient_vitals` | 16 | 1047 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 44 | `patient_consents` | 11 | 1070 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 45 | `admission_types` | 7 | 1089 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 46 | `admissions` | 13 | 1108 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 47 | `wards` | 9 | 1128 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 48 | `rooms` | 9 | 1144 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 49 | `beds` | 10 | 1160 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 50 | `bed_assignments` | 10 | 1179 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 51 | `admission_doctors` | 10 | 1200 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 52 | `discharges` | 14 | 1217 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 53 | `sample_types` | 8 | 1239 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 54 | `lab_test_masters` | 11 | 1260 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 55 | `lab_orders` | 14 | 1279 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 56 | `lab_order_items` | 10 | 1300 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 57 | `lab_samples` | 12 | 1317 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 58 | `lab_results` | 13 | 1339 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 59 | `lab_result_values` | 11 | 1359 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 60 | `lab_reports` | 10 | 1380 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 61 | `modality_types` | 7 | 1397 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 62 | `radiology_modalities` | 11 | 1418 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 63 | `radiology_procedure_categories` | 8 | 1436 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 64 | `radiology_procedures` | 10 | 1457 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 65 | `radiology_orders` | 15 | 1474 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 66 | `radiology_studies` | 9 | 1498 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 67 | `radiology_reports` | 13 | 1514 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 68 | `dicom_studies` | 12 | 1534 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 69 | `dicom_series` | 10 | 1555 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 70 | `dicom_instances` | 9 | 1572 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 71 | `patient_charges` | 15 | 1590 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 72 | `patient_bills` | 17 | 1612 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 73 | `patient_bill_items` | 13 | 1636 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 74 | `patient_discounts` | 9 | 1656 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 75 | `patient_tax_records` | 9 | 1673 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 76 | `patient_adjustments` | 9 | 1690 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 77 | `payment_methods` | 7 | 1712 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 78 | `patient_payments` | 11 | 1733 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 79 | `patient_payment_transactions` | 13 | 1751 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 80 | `refund_methods` | 7 | 1772 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 81 | `patient_refunds` | 11 | 1791 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 82 | `patient_receipts` | 6 | 1810 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 83 | `saas_invoices` | 19 | 1823 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 84 | `saas_invoice_items` | 10 | 1849 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 85 | `saas_discounts` | 8 | 1866 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 86 | `saas_coupons` | 14 | 1881 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 87 | `saas_coupon_usages` | 8 | 1902 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 88 | `saas_tax_records` | 9 | 1918 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 89 | `saas_payments` | 10 | 1935 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 90 | `saas_payment_transactions` | 13 | 1952 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 91 | `saas_refunds` | 10 | 1972 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11, D-12 | D-01 and D-01A APPROVED; remaining decisions pending |
| 92 | `saas_receipts` | 6 | 1989 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 93 | `notification_templates` | 10 | 2002 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 94 | `notifications` | 15 | 2024 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 95 | `notification_logs` | 10 | 2046 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09 | D-01 and D-01A APPROVED; remaining decisions pending |
| 96 | `patient_portal_accounts` | 10 | 2063 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 97 | `patient_portal_credentials` | 8 | 2081 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 98 | `patient_portal_sessions` | 9 | 2098 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 99 | `document_types` | 9 | 2114 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |
| 100 | `documents` | 18 | 2138 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11, D-13 | D-01 and D-01A APPROVED; remaining decisions pending |
| 101 | `document_versions` | 10 | 2165 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11 | D-01 and D-01A APPROVED; remaining decisions pending |
| 102 | `audit_logs` | 16 | 2185 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11, D-13 | D-01 and D-01A APPROVED; remaining decisions pending |
| 103 | `service_masters` | 14 | 2210 | D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10 | D-01 and D-01A APPROVED; remaining decisions pending |


