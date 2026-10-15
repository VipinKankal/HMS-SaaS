# HMS SaaS PostgreSQL Schema — Proposed Decision Register

**Status:** D-01, D-01A, D-02 Stage 1, the Table 19 `hospital_settings` field-level record, and the Batch 1 Tables 01–03 and Batch 2 Tables 04–06 subdecisions are approved as database design decisions. Batch 2 covers its three approved FKs, restrictive non-deferrable actions, three approved unique constraints, no non-ID defaults, application-owned UTC `TIMESTAMPTZ` timestamps, and plan company ownership. Its code-normalization policy, domain validations, extra indexes, and downstream subscription eligibility remain deferred. All other D-03–D-13 matters remain proposed — not approved.
Authority: [Document 02 — Complete Database Specification](02-Database-Specification-103-Tables/Database-Specification-103-Tables.md), PostgreSQL 14+, §§1–125. This register does not amend that specification. It records its explicit requirements separately from proposed implementation policies and unresolved questions. No SQL migration or database change is included.

The specification contains **103 numbered table entries and 1,104 listed columns**. Appendix A transcribes each column name and type and preserves the source `Required` marker (`YES`, `NO`, or `UNSPECIFIED`). “UNSPECIFIED” means the source does not state nullability; it does not mean the column is nullable. Appendix A is the table-by-table coverage map for the decision IDs below.

## How to read this register

- **Explicit requirement** means the source states the rule directly. Implementing the stated rule does not need a design decision, but mapping it to SQL still must preserve exact semantics.
- **Proposal** is a suggested database policy, not a canonical requirement. It must not be implemented until approved.
- **Unresolved** identifies a missing or imprecise source detail. No default is inferred.
- **Approval:** “No” only applies to the explicitly stated part. “Yes” means a decision is needed before generating final DDL.

## Decision register

### D-01 — Primary-key columns and ID assignment policy — APPROVED

- **Affected table/column:** `id` in all 103 tables (Appendix A); generation behavior also affects all inserts.
- **Evidence:** §2.1 says UUID is preferred and gives `id UUID PRIMARY KEY` as an example. Table 01 explicitly identifies `id` as its PK. The other 102 table sections list `id UUID` but do not each declare a PK.
- **Explicit requirement:** §2.1 prefers UUID business keys and gives `id UUID PRIMARY KEY` as an example; Table 01 identifies `id` as its PK. The other 102 entries list `id UUID` but do not individually declare it as a PK.
- **Approved policy:** All 103 tables use `id UUID PRIMARY KEY`; the application generates each ID; no database default generates IDs; every FK referencing an ID uses a compatible UUID column.
- **Decision boundary:** This approval settles PK shape, generation owner, and absence of a database ID default. The UUID version/algorithm is settled separately by approved sub-decision D-01A.
- **Rationale:** Applies one consistent key policy while keeping ID creation in the application and ensuring FK type compatibility.
- **Approval:** **Approved by the user** for the policy above. No SQL or implementation is authorized by this register update.

### D-01A — UUID version and Java generation strategy — APPROVED

- **Affected table/column:** `id` in all 103 tables and all application insert paths that assign IDs.
- **Evidence:** §2.1 specifies UUID as the preferred key type and shows `id UUID PRIMARY KEY`; it does not name a UUID version, generator, or library. The current `backend/pom.xml` uses Java 21 and Spring Boot 4.1.1 with Spring Data JPA; Java 21 documents `java.util.UUID.randomUUID()` as a type 4 factory ([Java SE 21 UUID API](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/UUID.html)).
- **Source-document gap:** The specification does not name UUID version/order characteristics. The project decision is settled by this approved sub-decision.
- **Approved strategy:** Use UUIDv4 through Java 21 `java.util.UUID.randomUUID()` and assign the value in application code before persistence. No dependency change is required.
- **Alternative:** Adopt UUIDv7 via a vetted, maintained library after reviewing compatibility and dependency maintenance; it offers time ordering and may improve index locality, but is not supplied as a standard UUIDv7 factory by Java 21 and reveals approximate creation time.
- **Benefits / risks / compatibility:** UUIDv4 uses the JDK API without adding dependencies and avoids embedding time/node information. Random key order can have poorer B-tree locality than time-ordered IDs at high insert volumes; UUIDs are identifiers, not authorization secrets. Both versions map to PostgreSQL UUID.
- **Approval:** **Approved by the user.** The approved strategy is Java 21 `UUID.randomUUID()` for application-assigned UUIDv4 IDs.

### D-02 — Column nullability

- **Affected table/column:** Every column listed in Appendix A.
- **Evidence:** Table definitions 01–18 and 22 have a `Required` column with `YES`/`NO`; definitions 19–21 and 23–103 list only column/type. §1 says nullability is part of the intended table definition but supplies no general default.
- **Approved Stage 1 — explicit markers:** The user approved mapping each `Required: YES` to `NOT NULL` and each `Required: NO` to nullable. This is a database design decision only; it does not authorize implementation.
- **Approved field-level record — `hospital_settings` (Table 19):** The user approved `organization_id`, `hospital_name`, `legal_name`, `default_language`, `timezone`, `currency_code`, `date_format`, `time_format`, `created_at`, and `updated_at` as `NOT NULL`; `logo_url` is approved nullable. These source markers remain `UNSPECIFIED`. This approval is limited to nullability for these eleven Table 19 columns and does not authorize implementation or settle D-03, D-06, D-08, D-09, or D-10.
- **Narrative qualification — `user_roles.branch_id` (Table 15):** Preserve `Required: NO` and its nullable mapping. Separately record the business rule that branch-level roles require a branch while organization-level roles may have `branch_id` NULL. Column-level nullability and conditional business-rule enforcement are separate concerns: a nullable column does not enforce branch-level requiredness. The enforcement mechanism remains undecided for review with D-03, D-06, and D-10.
- **Narrative qualification — `opd_visits.appointment_id` (Table 34):** Record that NULL is permitted for walk-in visits. Keep overall nullability unresolved because the specification does not fully define the non-walk-in case; do not infer enforcement behavior.
- **Unmarked columns:** Keep all other columns without explicit nullability `UNRESOLVED`, unless an explicit source rule or separately approved decision resolves them. Use field-by-field review as the default. A shared policy may be used only when its scope, rationale, exceptions, and approval are recorded explicitly. Approved D-01 independently makes `id` primary keys NOT NULL; it does not create a `Required` marker in Document 02.
- **Review workflow proposal:** Group field-by-field reviews by domain: settings/holidays (Tables 19–21); patient demographics/identifiers (23–26); doctor/scheduling/OPD (27–35); numbering/clinical records (36–44); IPD (45–52); laboratory (53–60); radiology/DICOM (61–70); patient billing (71–82); SaaS billing (83–92); notifications/portal (93–98); documents/audit/service masters (99–103). Reviewer assignments are proposed pending confirmation: product/tenant security; clinical/privacy; scheduling; IPD; laboratory; imaging/PACS; patient finance; SaaS finance/platform; communications/security; and records/compliance owners, respectively, with database/application architecture review as appropriate.
- **Dependencies:** Keep D-03 FK target/optionality, D-06 checks and conditional-rule enforcement, D-08 non-ID defaults, D-09 timestamp ownership, and D-10 tenant/branch isolation separate and undecided; coordinate affected field reviews with those decisions.
- **Rationale:** Missing markers do not establish nullable or required semantics. Inferring a global default from PostgreSQL behavior or from column names/types could either permit incomplete records or reject valid workflows.
- **Approval status:** **D-02 Stage 1 and the Table 19 `hospital_settings` field-level record APPROVED — database design decisions only; implementation not authorized.** Approval is limited to the explicit marker mappings, the eleven approved Table 19 nullability decisions, and preservation of the stated narrative qualifications. Remaining unmarked columns stay unresolved. The review workflow and reviewer assignments remain proposals pending confirmation. Appendix A enumerates the source markers and unresolved fields.

### D-03 — Explicit foreign keys versus relationship-map candidates

- **Affected table/column:** Explicit references: `organizations.company_id`; `branches.organization_id`; `plans.company_id`; `plan_features.plan_id`, `feature_id`; `subscriptions.organization_id`, `branch_id`, `plan_id`; `user_credentials.user_id`; `patients.gender_id`, `blood_group_id`. Other UUID columns appear in Appendix A, but many have no explicit target.
- **Evidence:** The listed FK sections in Tables 02, 03, 04, 06, 07, 09, and 22; relationship maps §§108–115; tenant-integrity rule §118.
- **Explicit requirement:** The eleven named column-level FK relationships above (two in Table 06 and three in Table 07) are explicitly named across seven table sections.
- **Proposal:** Implement only these explicitly named references without adding unlisted targets. Maintain a separate approval list for relationships suggested by diagrams or column names.
- **Rationale:** Many UUIDs are actor fields (`created_by`, `assigned_by`, etc.) or polymorphic IDs; name similarity alone does not establish the referenced table or deletion behavior.
- **Approved Batch 1 subdecisions — Tables 01–03 only:** `B1-D03-01` approves the physical FK `organizations.company_id → companies.id`; `B1-D03-02` approves the physical FK `branches.organization_id → organizations.id`.
- **Approved Batch 2 subdecisions — Tables 04–06 only:** `B2-D03-01` approves `plans.company_id → companies.id`; `B2-D03-02` approves `plan_features.plan_id → plans.id`; `B2-D03-03` approves `plan_features.feature_id → features.id` as physical FKs.
- **Approval boundary:** The two approved targets above do not approve any other listed or candidate FK target, optionality rule, tenant-scope enforcement, index, or migration.
- **Approval:** **Approved** only for the Batch 1 and Batch 2 subdecisions above; **Yes** for every additional target and for completeness of the final FK inventory.

### D-04 — FK `ON DELETE` and `ON UPDATE` actions

- **Affected table/column:** Every FK in D-03 plus any subsequently approved FK.
- **Evidence:** §4 prefers lifecycle/status changes over physical deletion. Table 01 says a company cannot be deleted if organizations exist. No per-FK actions are listed.
- **Explicit requirement:** Avoid physical deletion generally for healthcare/financial records; do not delete a company while organizations exist.
- **Proposal:** Prefer `RESTRICT`/`NO ACTION` for deletes and updates; use soft deletion/status changes for retained business records. Consider `SET NULL` or `CASCADE` only when an approved relationship explicitly requires it.
- **Rationale:** Prevents cascaded loss of clinical, financial, credential, or audit history. Exact actions cannot be derived from the general delete policy.
- **Approved Batch 1 subdecision — Tables 01–03 only:** `B1-D04-01` sets `ON DELETE RESTRICT`, `ON UPDATE RESTRICT`, and `NOT DEFERRABLE` for both approved Batch 1 FKs.
- **Approved Batch 2 subdecision — Tables 04–06 only:** `B2-D04-01` sets `ON DELETE RESTRICT`, `ON UPDATE RESTRICT`, and `NOT DEFERRABLE` for all three approved Batch 2 FKs.
- **Approval boundary:** No action or deferrability policy is approved for another relationship.
- **Approval:** **Approved** only for the Batch 1 and Batch 2 subdecisions above; **Yes** for actions on every other FK, including the company/organization case’s precise enforcement.

### D-05 — Unique constraints and scopes

- **Affected table/column:** `companies.code`; `(organizations.company_id, code)`; `(branches.organization_id, code)`; `features.code`; `(plan_features.plan_id, feature_id)`; `user_credentials.user_id`; `permissions.code`; `(role_permissions.role_id, permission_id)`; `(user_branches.user_id, branch_id)`; `(user_departments.user_id, department_id)`; `(departments.branch_id, code)`; `hospital_settings.organization_id`; `branch_settings.branch_id`; `(patients.organization_id, uhid)`; `gender_masters.code`; `doctor_profiles.user_id`; bed-number columns in `beds`; `dicom_studies.study_instance_uid`; `(document_versions.document_id, version_number)`; plus policy-dependent `users.email`, subscription-per-branch, and portal-account uniqueness.
- **Evidence:** Table-specific `Unique` sections in Tables 01–03, 05–06, 09, 13–14, 16–20, 22, 27, 49, 68, and 101; additional wording in Tables 07, 08, 23, and 96; principles §117.
- **Explicit requirement:** Apply the unqualified/pair uniqueness declarations exactly where stated. Organization code, UHID, branch/department, user/branch, role/permission, plan/feature, and document/version scopes are supported by §117.
- **Proposal:** Use the exact composite scopes stated in the source. Do not turn “usually,” “should,” “appropriate scope,” “relevant context,” or “according to policy” into a hard constraint until resolved. Decide email normalization/case policy before unique indexing.
- **Rationale:** Prevents accidental global uniqueness or allowing duplicates that business users expect to be unique.
- **Approved Batch 1 subdecisions — Tables 01–03 only:** `B1-D05-01` approves `UNIQUE(companies.code)`; `B1-D05-02` approves `UNIQUE(organizations.company_id, code)`; `B1-D05-03` approves `UNIQUE(branches.organization_id, code)`; `B1-D05-04` approves stored-value uniqueness with no automatic trimming, case normalization, or Unicode normalization. PostgreSQL collation and actual comparison behavior must be verified before implementation.
- **Approved Batch 2 subdecisions — Tables 04–06 only:** `B2-D05-01` approves `UNIQUE(plans.company_id, plans.code)`; `B2-D05-02` approves `UNIQUE(features.code)`; `B2-D05-03` approves `UNIQUE(plan_features.plan_id, plan_features.feature_id)`. These approvals do not extend Batch 1's stored-value comparison policy or approve any normalization policy for Tables 04–06.
- **Approval boundary:** No conditional or vague uniqueness scope, additional index, or canonicalization rule beyond the stored-value policy is approved.
- **Approval:** **Approved** only for the Batch 1 and Batch 2 subdecisions above; **Yes** for the conditional/vague scopes and other case/whitespace/collation semantics; **No** for other explicit exact constraints, subject to PK/nullability choices.

### D-06 — Check constraints and domain values

- **Affected table/column:** Candidate status/state, amount/quantity/rate, interval, sequence, and date/time columns throughout the Appendix; exact columns require domain review.
- **Evidence:** §1 lists check constraints as part of the intended design, but no table section defines a `CHECK` expression or a complete allowed-value set.
- **Explicit requirement:** None of the 103 table entries specifies a concrete SQL check expression.
- **Proposal:** Add no checks until domain values and boundary rules are enumerated. In particular, do not derive check constraints solely from examples or status labels.
- **Rationale:** Example values are not necessarily exhaustive, and financial/clinical range rules need explicit treatment of nulls and corrections.
- **Approval:** **Yes** for any proposed check constraint.

### D-07 — Indexes

- **Affected table/column:** All approved FK columns; tenant columns (`organization_id`, `branch_id`); search fields identified in §116; concurrency/unique keys after their policy is approved.
- **Evidence:** §116 names FK, tenant, search, status, and date index categories and example fields, but no per-table index declarations or workload/query list.
- **Explicit requirement:** Indexes should support the listed access patterns and foreign-key/tenant queries.
- **Proposal:** Derive an index matrix from the approved FK/unique inventory and actual documented query patterns; avoid speculative indexes on every status/date field. PostgreSQL does not automatically index referencing FK columns, so check coverage explicitly.
- **Rationale:** Balances query support and write/storage cost, while ensuring referential actions do not require table scans.
- **Approval:** **Yes** for the concrete index set and any partial/expression indexes.

### D-08 — Defaults other than the approved ID-generation policy

- **Affected table/column:** Columns in Appendix A where defaults may be considered, especially status, timestamps, sequence values, booleans, and numeric values. ID default behavior is settled by D-01; UUIDv4 generation is approved under D-01A.
- **Evidence:** The table definitions show types and (for 19 tables) requiredness, but no `DEFAULT` clauses or database ID-generation strategy.
- **Explicit requirement:** None for SQL defaults.
- **Proposal:** Add no database defaults for other fields until each is approved; do not assume zero, false, current time, or status values. Do not treat this as reopening the approved no-database-default rule for IDs in D-01.
- **Rationale:** Defaults can create hidden lifecycle and financial behavior and can diverge from application workflows.
- **Approved Batch 1 subdecision — Tables 01–03 only:** `B1-D08-01` approves no non-ID database default for any Batch 1 column unless a field and exact default are separately approved.
- **Approved Batch 2 subdecision — Tables 04–06 only:** `B2-D08-01` approves no non-ID database default for any Batch 2 column.
- **Approval boundary:** This does not decide non-ID defaults outside Tables 01–03.
- **Approval:** **Approved** only for the Batch 1 and Batch 2 subdecisions above; **Yes** for defaults on other non-ID fields and their ownership. ID generation ownership/default is approved by D-01; UUIDv4 generation is approved by D-01A.

### D-09 — Timestamp, timezone, and audit-user behavior

- **Affected table/column:** Every `TIMESTAMPTZ`, `TIME`, `DATE`, timezone field, `created_at`, `updated_at`, and user/audit actor UUID listed in Appendix A.
- **Evidence:** §2.2 requires timezone-aware timestamps and recommends PostgreSQL `TIMESTAMPTZ`; §2.3 says applicable `created_by`/`updated_by` values reference users. Tables include branch/organization timezone fields and local schedule fields.
- **Explicit requirement:** Use timezone-aware timestamps for the defined timestamp fields; `TIMESTAMPTZ` is the recommended PostgreSQL type. Applicable audit-user IDs reference users.
- **Proposal:** Store instants consistently in UTC using `TIMESTAMPTZ`; treat schedule `DATE`/`TIME` values in the associated branch timezone. Define which `created_at`/`updated_at` fields are mandatory, who sets them, and whether updates are trigger- or application-managed.
- **Rationale:** Avoids time-zone shifts and keeps hospital wall-clock schedules distinct from event instants.
- **Approved Batch 1 subdecision — Tables 01–03 only:** `B1-D09-01` approves application-owned `created_at` and `updated_at` UTC instants stored as `TIMESTAMPTZ`; the application supplies `created_at` and updates `updated_at` on applicable updates.
- **Approved Batch 2 subdecision — Tables 04–06 only:** `B2-D09-01` approves application-owned `created_at` and `updated_at` UTC instants stored as `TIMESTAMPTZ`; the application supplies `created_at` and updates `updated_at` on applicable updates.
- **Approval boundary:** Display-timezone policy, timestamp behavior outside Tables 01–06, audit-user FKs, and database-owned timestamp automation remain unresolved.
- **Approval:** **Approved** only for the Batch 1 and Batch 2 subdecisions above; **Yes** for remaining write ownership, timestamp defaults/maintenance, UTC/session convention, and audit-user FKs where “applicable” is unspecified.

### D-10 — Tenant and branch integrity

- **Affected table/column:** Every pair of `organization_id` and `branch_id` in Appendix A; especially `subscriptions`, departments, operational records, billing, documents, notifications, and audit records; parent `branches.(organization_id,id)` candidate key.
- **Evidence:** §3 hierarchy; Table 07 says organization/branch must match; §118 requires FK relationships to preserve tenant consistency and gives a branch-in-billing example.
- **Explicit requirement:** A branch associated with a record must belong to the same organization as that record where both scopes apply.
- **Proposal:** For each approved child pair, enforce a composite FK `(organization_id, branch_id)` to a unique key on `branches(organization_id,id)`, in addition to any direct FKs needed. First approve the complete child-table list and any branch-optional rules.
- **Rationale:** Independent FKs to organization and branch do not prove that the selected branch belongs to the selected organization.
- **Approval:** **Yes** for exact affected tables, nullable/optional branch cases, and the candidate parent key.
- **Approved Batch 2 subdecision — Table 04 only:** `B2-D10-01` records that `plans` are company-owned through `plans.company_id`. Downstream organization/branch subscription eligibility and tenant-pair enforcement remain deferred and are not implemented by this decision.

### D-11 — Audit history and sensitive data

- **Affected table/column:** `audit_logs` snapshots and actor/tenant IDs; `user_credentials.password_hash`; `patient_portal_credentials.password_hash`; `refresh_tokens.token_hash`; `patient_portal_sessions.token_hash`; sensitive patient identifiers; clinical and financial records; DICOM UIDs and PACS references.
- **Evidence:** Tables 09–10 and 97–98 prohibit plaintext credentials/tokens and require hashes; Table 26 says sensitive identifiers require protection; Table 102 says audit records are append-only; §§120–121 allow JSONB metadata/snapshots and prohibit credentials in audit snapshots; Table 70 excludes image binaries.
- **Explicit requirement:** Store hashes rather than raw credentials/tokens; do not copy sensitive credentials into audit snapshots; audit records are append-only; do not store DICOM image binaries in the database.
- **Proposal:** Preserve append-only audit semantics with restricted update/delete permissions; define field redaction, retention, encryption/tokenization, and audit snapshot allowlists before production use. Keep DICOM identifiers/metadata separate from image storage.
- **Rationale:** Limits exposure of healthcare, authentication, and financial information while preserving evidence history.
- **Approval:** **Yes** for retention, access controls, encryption/tokenization, and the exact audit allowlist. **No** for the explicit prohibitions above.

### D-12 — Concurrency enforcement

- **Affected table/column:** `appointments` scheduling fields; `bed_assignments` admission/bed/status/assignment/release fields; `numbering_sequences` scope/current_value/reset fields; `saas_coupon_usages` usage limits; patient/SaaS payments, transactions, refunds, and subscription state fields.
- **Evidence:** Tables 33, 36, 50, and 87; §§122 and the financial/payment workflow notes in the relevant table sections.
- **Explicit requirement:** Appointment slots, active bed assignments (at most one active per admission and bed), numbering, coupon usage limits, payment/refund state, and subscription state must be concurrency-safe; application checks alone are insufficient where races can occur.
- **Proposal:** Select a database enforcement mechanism per invariant—e.g. unique/partial indexes, row locks, exclusion constraints, or transactional compare-and-set—only after active-state predicates, time overlap semantics, and sequence scopes are defined.
- **Rationale:** A generic “lock” or index cannot implement an undefined predicate correctly.
- **Approval:** **Yes** for the exact invariant, predicate, and mechanism for each listed workflow.

### D-13 — Polymorphic document and audit references

- **Affected table/column:** `documents.entity_type`, `documents.entity_id`; `audit_logs.entity_type`, `audit_logs.entity_id`; document links to reports, discharges, bills, receipts, prescriptions, and other entities.
- **Evidence:** Table 100 uses entity type/ID and says documents may be linked to several entity types; Table 102 also has entity type/ID; §115 lists document relationships.
- **Explicit requirement:** A document can reference multiple classes of business entity; audit rows retain generic entity identity.
- **Proposal:** Keep these polymorphic IDs without a conventional FK unless the design replaces them with explicit nullable FKs or a link table. Define allowed entity types and integrity checks separately.
- **Rationale:** A single `entity_id` cannot reference multiple tables with one ordinary FK.
- **Approval:** **Yes** for integrity enforcement, allowed entity-type registry, and deletion/retention behavior.

## Contradictions and terminology needing clarification

1. **Completeness claim vs. table detail:** §1 says every table will define PK/FK/unique/check/index and lifecycle rules, but the actual table entries do not consistently provide those details (see D-01–D-08).
2. **“Required” vs. missing marker:** 84 definitions omit the `Required` field entirely. Treating omission as nullable or required would be an inference.
3. **“FK” vs. relationship map:** The map is conceptual and does not enumerate all column-level references, optionality, or actions. Actor IDs and polymorphic IDs are particularly ambiguous.
4. **“Normally,” “usually,” “appropriate scope,” “relevant context,” and “according to policy”:** These terms do not uniquely define enforceable constraints (subscription, doctor profile, bed number, DICOM UID, user email, portal identity).
5. **“Status” and “active”:** Most status fields are free-form `VARCHAR`; the specification gives examples or workflows but no exhaustive per-column value sets or one canonical SQL predicate for “active.”
6. **Audit timestamps and audit actors:** `created_at`/`updated_at` appear inconsistently; the document does not specify defaulting, update automation, or whether every actor UUID has an FK.

## Approval summary

### Decisions suitable for one shared policy approval

- UUID PK pattern, application ID assignment, no database ID default, and UUID-compatible FK columns are approved under D-01; UUIDv4 generation through Java 21 `UUID.randomUUID()` is approved under D-01A.
- Timestamp storage/timezone convention and timestamp ownership (D-09).
- Safe default FK delete/update policy, with explicit exceptions reviewed table by table (D-04).
- Index-generation principles after FK and query scopes are approved (D-07).
- No implicit defaults and no unlisted checks until approved (D-06, D-08).
- Audit immutability and sensitive-data handling baseline (D-11).

### Decisions requiring table/column-specific answers

- Nullability for every `UNSPECIFIED` field (D-02; Appendix A).
- Additional FK targets and all cross-tenant composite-FK child tables (D-03, D-10).
- Conditional unique scopes and case/normalization policy for email, codes, UHID, beds, DICOM UIDs, subscriptions, and portal identities (D-05).
- Check constraints, defaults, partial indexes, and concurrency predicates/mechanisms (D-06, D-08, D-12).
- Polymorphic document/audit references and retention behavior (D-13).

## Appendix A — 103-table / every-column traceability checklist

The markers in this appendix preserve only what Document 02 says. A missing Required marker is shown as `UNSPECIFIED`; it is not a nullability decision. `P` = primary key/ID generation; `N` = nullability; `F` = FK target/actions; `U` = uniqueness; `C` = checks/defaults; `I` = indexes; `T` = timestamps/audit; `X` = tenant scope; `R` = concurrency or sensitive/polymorphic rules. Decision details are in the corresponding register entries above. The D-01 policy is approved for every table; D-01A is approved; approved Batch 1 decisions apply only to Tables 01–03; other listed decisions remain pending. No table is implemented.

### Table 01 — `companies` (spec line 72)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 80)
- `name` — `VARCHAR(200)`; Required: **YES** (spec line 81)
- `legal_name` — `VARCHAR(250)`; Required: **NO** (spec line 82)
- `code` — `VARCHAR(50)`; Required: **YES** (spec line 83)
- `email` — `VARCHAR(255)`; Required: **YES** (spec line 84)
- `phone` — `VARCHAR(30)`; Required: **NO** (spec line 85)
- `website` — `VARCHAR(255)`; Required: **NO** (spec line 86)
- `address_line1` — `VARCHAR(255)`; Required: **NO** (spec line 87)
- `address_line2` — `VARCHAR(255)`; Required: **NO** (spec line 88)
- `city` — `VARCHAR(100)`; Required: **NO** (spec line 89)
- `state` — `VARCHAR(100)`; Required: **NO** (spec line 90)
- `country` — `VARCHAR(100)`; Required: **NO** (spec line 91)
- `postal_code` — `VARCHAR(20)`; Required: **NO** (spec line 92)
- `timezone` — `VARCHAR(100)`; Required: **YES** (spec line 93)
- `currency_code` — `CHAR(3)`; Required: **YES** (spec line 94)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 95)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 96)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 97)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01, D-01A, D-02 Stage 1, and applicable approved Batch 1 design decisions are approved for this table only; remaining listed decisions and deferred Batch 1 items remain pending; no migration mapping exists.**

### Table 02 — `organizations` (spec line 114)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 122)
- `company_id` — `UUID`; Required: **YES** (spec line 123)
- `name` — `VARCHAR(250)`; Required: **YES** (spec line 124)
- `legal_name` — `VARCHAR(300)`; Required: **NO** (spec line 125)
- `code` — `VARCHAR(50)`; Required: **YES** (spec line 126)
- `registration_number` — `VARCHAR(100)`; Required: **NO** (spec line 127)
- `email` — `VARCHAR(255)`; Required: **YES** (spec line 128)
- `phone` — `VARCHAR(30)`; Required: **NO** (spec line 129)
- `address_line1` — `VARCHAR(255)`; Required: **NO** (spec line 130)
- `address_line2` — `VARCHAR(255)`; Required: **NO** (spec line 131)
- `city` — `VARCHAR(100)`; Required: **NO** (spec line 132)
- `state` — `VARCHAR(100)`; Required: **NO** (spec line 133)
- `country` — `VARCHAR(100)`; Required: **NO** (spec line 134)
- `postal_code` — `VARCHAR(20)`; Required: **NO** (spec line 135)
- `timezone` — `VARCHAR(100)`; Required: **YES** (spec line 136)
- `currency_code` — `CHAR(3)`; Required: **YES** (spec line 137)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 138)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 139)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 140)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01, D-01A, D-02 Stage 1, and applicable approved Batch 1 design decisions are approved for this table only; remaining listed decisions and deferred Batch 1 items remain pending; no migration mapping exists.**

### Table 03 — `branches` (spec line 160)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 165)
- `organization_id` — `UUID`; Required: **YES** (spec line 166)
- `name` — `VARCHAR(200)`; Required: **YES** (spec line 167)
- `code` — `VARCHAR(50)`; Required: **YES** (spec line 168)
- `registration_number` — `VARCHAR(100)`; Required: **NO** (spec line 169)
- `phone` — `VARCHAR(30)`; Required: **NO** (spec line 170)
- `email` — `VARCHAR(255)`; Required: **NO** (spec line 171)
- `address_line1` — `VARCHAR(255)`; Required: **NO** (spec line 172)
- `address_line2` — `VARCHAR(255)`; Required: **NO** (spec line 173)
- `city` — `VARCHAR(100)`; Required: **NO** (spec line 174)
- `state` — `VARCHAR(100)`; Required: **NO** (spec line 175)
- `country` — `VARCHAR(100)`; Required: **NO** (spec line 176)
- `postal_code` — `VARCHAR(20)`; Required: **NO** (spec line 177)
- `timezone` — `VARCHAR(100)`; Required: **YES** (spec line 178)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 179)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 180)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 181)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01, D-01A, D-02 Stage 1, and applicable approved Batch 1 design decisions are approved for this table only; remaining listed decisions and deferred Batch 1 items remain pending; no migration mapping exists.**

### Table 04 — `plans` (spec line 195)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 205)
- `company_id` — `UUID`; Required: **YES** (spec line 206)
- `name` — `VARCHAR(100)`; Required: **YES** (spec line 207)
- `code` — `VARCHAR(50)`; Required: **YES** (spec line 208)
- `description` — `TEXT`; Required: **NO** (spec line 209)
- `billing_cycle` — `VARCHAR(30)`; Required: **YES** (spec line 210)
- `price` — `NUMERIC(19,4)`; Required: **YES** (spec line 211)
- `currency_code` — `CHAR(3)`; Required: **YES** (spec line 212)
- `trial_days` — `INTEGER`; Required: **YES** (spec line 213)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 214)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 215)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 216)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01, D-01A, D-02 and applicable approved Batch 2 decisions are approved for this table only; deferred items remain pending.**

### Table 05 — `features` (spec line 224)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 237)
- `code` — `VARCHAR(100)`; Required: **YES** (spec line 238)
- `name` — `VARCHAR(150)`; Required: **YES** (spec line 239)
- `description` — `TEXT`; Required: **NO** (spec line 240)
- `category` — `VARCHAR(100)`; Required: **NO** (spec line 241)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 242)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 243)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 244)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01, D-01A, D-02 and applicable approved Batch 2 decisions are approved for this table only; deferred items remain pending.**

### Table 06 — `plan_features` (spec line 251)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 262)
- `plan_id` — `UUID`; Required: **YES** (spec line 263)
- `feature_id` — `UUID`; Required: **YES** (spec line 264)
- `enabled` — `BOOLEAN`; Required: **YES** (spec line 265)
- `limits_json` — `JSONB`; Required: **NO** (spec line 266)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 267)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 268)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01, D-01A, D-02 and applicable approved Batch 2 decisions are approved for this table only; deferred items remain pending.**

### Table 07 — `subscriptions` (spec line 278)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 283)
- `organization_id` — `UUID`; Required: **YES** (spec line 284)
- `branch_id` — `UUID`; Required: **YES** (spec line 285)
- `plan_id` — `UUID`; Required: **YES** (spec line 286)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 287)
- `start_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 288)
- `trial_end_at` — `TIMESTAMPTZ`; Required: **NO** (spec line 289)
- `current_period_start` — `TIMESTAMPTZ`; Required: **NO** (spec line 290)
- `current_period_end` — `TIMESTAMPTZ`; Required: **NO** (spec line 291)
- `cancelled_at` — `TIMESTAMPTZ`; Required: **NO** (spec line 292)
- `expired_at` — `TIMESTAMPTZ`; Required: **NO** (spec line 293)
- `price_snapshot` — `NUMERIC(19,4)`; Required: **YES** (spec line 294)
- `currency_code` — `CHAR(3)`; Required: **YES** (spec line 295)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 296)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 297)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 08 — `users` (spec line 311)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 324)
- `organization_id` — `UUID`; Required: **YES** (spec line 325)
- `first_name` — `VARCHAR(100)`; Required: **YES** (spec line 326)
- `middle_name` — `VARCHAR(100)`; Required: **NO** (spec line 327)
- `last_name` — `VARCHAR(100)`; Required: **YES** (spec line 328)
- `email` — `VARCHAR(255)`; Required: **YES** (spec line 329)
- `phone` — `VARCHAR(30)`; Required: **NO** (spec line 330)
- `employee_code` — `VARCHAR(100)`; Required: **NO** (spec line 331)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 332)
- `last_login_at` — `TIMESTAMPTZ`; Required: **NO** (spec line 333)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 334)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 335)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 09 — `user_credentials` (spec line 345)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 350)
- `user_id` — `UUID`; Required: **YES** (spec line 351)
- `password_hash` — `VARCHAR(500)`; Required: **YES** (spec line 352)
- `failed_attempts` — `INTEGER`; Required: **YES** (spec line 353)
- `locked_until` — `TIMESTAMPTZ`; Required: **NO** (spec line 354)
- `password_changed_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 355)
- `must_change_password` — `BOOLEAN`; Required: **YES** (spec line 356)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 357)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 358)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 10 — `refresh_tokens` (spec line 373)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 378)
- `user_id` — `UUID`; Required: **YES** (spec line 379)
- `token_hash` — `VARCHAR(500)`; Required: **YES** (spec line 380)
- `expires_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 381)
- `revoked_at` — `TIMESTAMPTZ`; Required: **NO** (spec line 382)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 383)
- `last_used_at` — `TIMESTAMPTZ`; Required: **NO** (spec line 384)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 11 — `login_audit_logs` (spec line 390)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 395)
- `user_id` — `UUID`; Required: **NO** (spec line 396)
- `organization_id` — `UUID`; Required: **NO** (spec line 397)
- `email_attempted` — `VARCHAR(255)`; Required: **NO** (spec line 398)
- `event_type` — `VARCHAR(50)`; Required: **YES** (spec line 399)
- `success` — `BOOLEAN`; Required: **YES** (spec line 400)
- `failure_reason` — `VARCHAR(255)`; Required: **NO** (spec line 401)
- `ip_address` — `VARCHAR(100)`; Required: **NO** (spec line 402)
- `user_agent` — `TEXT`; Required: **NO** (spec line 403)
- `request_id` — `VARCHAR(100)`; Required: **NO** (spec line 404)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 405)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 12 — `roles` (spec line 415)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 420)
- `company_id` — `UUID`; Required: **NO** (spec line 421)
- `organization_id` — `UUID`; Required: **NO** (spec line 422)
- `code` — `VARCHAR(100)`; Required: **YES** (spec line 423)
- `name` — `VARCHAR(150)`; Required: **YES** (spec line 424)
- `description` — `TEXT`; Required: **NO** (spec line 425)
- `scope_type` — `VARCHAR(30)`; Required: **YES** (spec line 426)
- `system_role` — `BOOLEAN`; Required: **YES** (spec line 427)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 428)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 429)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 430)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 13 — `permissions` (spec line 438)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 453)
- `code` — `VARCHAR(150)`; Required: **YES** (spec line 454)
- `name` — `VARCHAR(200)`; Required: **YES** (spec line 455)
- `module` — `VARCHAR(100)`; Required: **YES** (spec line 456)
- `action` — `VARCHAR(100)`; Required: **YES** (spec line 457)
- `description` — `TEXT`; Required: **NO** (spec line 458)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 459)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 460)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 14 — `role_permissions` (spec line 466)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 471)
- `role_id` — `UUID`; Required: **YES** (spec line 472)
- `permission_id` — `UUID`; Required: **YES** (spec line 473)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 474)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 15 — `user_roles` (spec line 480)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 485)
- `user_id` — `UUID`; Required: **YES** (spec line 486)
- `role_id` — `UUID`; Required: **YES** (spec line 487)
- `organization_id` — `UUID`; Required: **YES** (spec line 488)
- `branch_id` — `UUID`; Required: **NO** (spec line 489)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 490)
- `assigned_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 491)
- `assigned_by` — `UUID`; Required: **YES** (spec line 492)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 16 — `user_branches` (spec line 498)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 503)
- `user_id` — `UUID`; Required: **YES** (spec line 504)
- `organization_id` — `UUID`; Required: **YES** (spec line 505)
- `branch_id` — `UUID`; Required: **YES** (spec line 506)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 507)
- `assigned_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 508)
- `assigned_by` — `UUID`; Required: **YES** (spec line 509)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 17 — `user_departments` (spec line 516)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 521)
- `user_id` — `UUID`; Required: **YES** (spec line 522)
- `department_id` — `UUID`; Required: **YES** (spec line 523)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 524)
- `assigned_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 525)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 18 — `departments` (spec line 531)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 543)
- `organization_id` — `UUID`; Required: **YES** (spec line 544)
- `branch_id` — `UUID`; Required: **YES** (spec line 545)
- `name` — `VARCHAR(150)`; Required: **YES** (spec line 546)
- `code` — `VARCHAR(50)`; Required: **YES** (spec line 547)
- `description` — `TEXT`; Required: **NO** (spec line 548)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 549)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 550)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 551)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 19 — `hospital_settings` (spec line 557)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 562)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 563)
- `hospital_name` — `VARCHAR(250)`; Required: **UNSPECIFIED** (spec line 564)
- `legal_name` — `VARCHAR(300)`; Required: **UNSPECIFIED** (spec line 565)
- `logo_url` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 566)
- `default_language` — `VARCHAR(20)`; Required: **UNSPECIFIED** (spec line 567)
- `timezone` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 568)
- `currency_code` — `CHAR(3)`; Required: **UNSPECIFIED** (spec line 569)
- `date_format` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 570)
- `time_format` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 571)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 572)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 573)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 20 — `branch_settings` (spec line 580)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 585)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 586)
- `display_name` — `VARCHAR(250)`; Required: **UNSPECIFIED** (spec line 587)
- `logo_url` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 588)
- `timezone` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 589)
- `receipt_prefix` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 590)
- `invoice_prefix` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 591)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 592)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 593)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 21 — `holidays` (spec line 599)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 604)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 605)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 606)
- `holiday_date` — `DATE`; Required: **UNSPECIFIED** (spec line 607)
- `name` — `VARCHAR(150)`; Required: **UNSPECIFIED** (spec line 608)
- `description` — `TEXT`; Required: **UNSPECIFIED** (spec line 609)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 610)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 611)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 612)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 22 — `patients` (spec line 616)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **YES** (spec line 621)
- `organization_id` — `UUID`; Required: **YES** (spec line 622)
- `uhid` — `VARCHAR(100)`; Required: **YES** (spec line 623)
- `first_name` — `VARCHAR(100)`; Required: **YES** (spec line 624)
- `middle_name` — `VARCHAR(100)`; Required: **NO** (spec line 625)
- `last_name` — `VARCHAR(100)`; Required: **YES** (spec line 626)
- `date_of_birth` — `DATE`; Required: **NO** (spec line 627)
- `gender_id` — `UUID`; Required: **NO** (spec line 628)
- `blood_group_id` — `UUID`; Required: **NO** (spec line 629)
- `marital_status` — `VARCHAR(50)`; Required: **NO** (spec line 630)
- `occupation` — `VARCHAR(150)`; Required: **NO** (spec line 631)
- `status` — `VARCHAR(30)`; Required: **YES** (spec line 632)
- `deceased_at` — `TIMESTAMPTZ`; Required: **NO** (spec line 633)
- `created_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 634)
- `updated_at` — `TIMESTAMPTZ`; Required: **YES** (spec line 635)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 23 — `gender_masters` (spec line 647)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 652)
- `code` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 653)
- `name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 654)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 655)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 656)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 657)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 24 — `blood_group_masters` (spec line 661)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 676)
- `code` — `VARCHAR(20)`; Required: **UNSPECIFIED** (spec line 677)
- `name` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 678)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 679)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 680)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 681)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 25 — `patient_contacts` (spec line 684)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 689)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 690)
- `contact_type` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 691)
- `contact_value` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 692)
- `is_primary` — `BOOLEAN`; Required: **UNSPECIFIED** (spec line 693)
- `verified` — `BOOLEAN`; Required: **UNSPECIFIED** (spec line 694)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 695)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 696)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 26 — `patient_identifiers` (spec line 704)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 714)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 715)
- `identifier_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 716)
- `identifier_value` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 717)
- `issuing_authority` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 718)
- `is_primary` — `BOOLEAN`; Required: **UNSPECIFIED** (spec line 719)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 720)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 721)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 27 — `doctor_profiles` (spec line 725)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 730)
- `user_id` — `UUID`; Required: **UNSPECIFIED** (spec line 731)
- `medical_registration_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 732)
- `specialization` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 733)
- `qualification` — `VARCHAR(300)`; Required: **UNSPECIFIED** (spec line 734)
- `experience_years` — `NUMERIC(5,2)`; Required: **UNSPECIFIED** (spec line 735)
- `consultation_duration_minutes` — `INTEGER`; Required: **UNSPECIFIED** (spec line 736)
- `bio` — `TEXT`; Required: **UNSPECIFIED** (spec line 737)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 738)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 739)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 740)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 28 — `doctor_fees` (spec line 748)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 753)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 754)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 755)
- `appointment_type_id` — `UUID`; Required: **UNSPECIFIED** (spec line 756)
- `fee` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 757)
- `currency_code` — `CHAR(3)`; Required: **UNSPECIFIED** (spec line 758)
- `effective_from` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 759)
- `effective_to` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 760)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 761)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 762)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 763)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 29 — `doctor_schedules` (spec line 767)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 772)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 773)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 774)
- `department_id` — `UUID`; Required: **UNSPECIFIED** (spec line 775)
- `day_of_week` — `SMALLINT`; Required: **UNSPECIFIED** (spec line 776)
- `start_time` — `TIME`; Required: **UNSPECIFIED** (spec line 777)
- `end_time` — `TIME`; Required: **UNSPECIFIED** (spec line 778)
- `slot_duration_minutes` — `INTEGER`; Required: **UNSPECIFIED** (spec line 779)
- `effective_from` — `DATE`; Required: **UNSPECIFIED** (spec line 780)
- `effective_to` — `DATE`; Required: **UNSPECIFIED** (spec line 781)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 782)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 783)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 784)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 30 — `doctor_leaves` (spec line 787)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 792)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 793)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 794)
- `start_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 795)
- `end_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 796)
- `reason` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 797)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 798)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 799)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 800)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 31 — `doctor_blocked_slots` (spec line 804)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 809)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 810)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 811)
- `start_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 812)
- `end_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 813)
- `reason` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 814)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 815)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 816)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 817)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 32 — `appointment_types` (spec line 820)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 831)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 832)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 833)
- `name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 834)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 835)
- `duration_minutes` — `INTEGER`; Required: **UNSPECIFIED** (spec line 836)
- `default_fee` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 837)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 838)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 839)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 840)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 33 — `appointments` (spec line 843)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 848)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 849)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 850)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 851)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 852)
- `department_id` — `UUID`; Required: **UNSPECIFIED** (spec line 853)
- `appointment_type_id` — `UUID`; Required: **UNSPECIFIED** (spec line 854)
- `appointment_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 855)
- `scheduled_start_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 856)
- `scheduled_end_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 857)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 858)
- `reason` — `TEXT`; Required: **UNSPECIFIED** (spec line 859)
- `notes` — `TEXT`; Required: **UNSPECIFIED** (spec line 860)
- `booked_by` — `UUID`; Required: **UNSPECIFIED** (spec line 861)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 862)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 863)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 34 — `opd_visits` (spec line 868)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 873)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 874)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 875)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 876)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 877)
- `department_id` — `UUID`; Required: **UNSPECIFIED** (spec line 878)
- `appointment_id` — `UUID`; Required: **UNSPECIFIED** (spec line 879)
- `visit_type_id` — `UUID`; Required: **UNSPECIFIED** (spec line 880)
- `visit_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 881)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 882)
- `check_in_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 883)
- `consultation_started_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 884)
- `completed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 885)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 886)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 887)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 35 — `visit_types` (spec line 891)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 902)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 903)
- `name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 904)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 905)
- `description` — `TEXT`; Required: **UNSPECIFIED** (spec line 906)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 907)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 908)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 909)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 36 — `numbering_sequences` (spec line 912)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 917)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 918)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 919)
- `sequence_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 920)
- `prefix` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 921)
- `current_value` — `BIGINT`; Required: **UNSPECIFIED** (spec line 922)
- `reset_policy` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 923)
- `last_reset_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 924)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 925)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 926)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 37 — `consultations` (spec line 934)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 939)
- `opd_visit_id` — `UUID`; Required: **UNSPECIFIED** (spec line 940)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 941)
- `chief_complaint` — `TEXT`; Required: **UNSPECIFIED** (spec line 942)
- `history_of_present_illness` — `TEXT`; Required: **UNSPECIFIED** (spec line 943)
- `examination_notes` — `TEXT`; Required: **UNSPECIFIED** (spec line 944)
- `assessment` — `TEXT`; Required: **UNSPECIFIED** (spec line 945)
- `plan` — `TEXT`; Required: **UNSPECIFIED** (spec line 946)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 947)
- `completed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 948)
- `amended_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 949)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 950)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 951)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 38 — `clinical_notes` (spec line 955)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 960)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 961)
- `opd_visit_id` — `UUID`; Required: **UNSPECIFIED** (spec line 962)
- `author_user_id` — `UUID`; Required: **UNSPECIFIED** (spec line 963)
- `note_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 964)
- `content` — `TEXT`; Required: **UNSPECIFIED** (spec line 965)
- `version_number` — `INTEGER`; Required: **UNSPECIFIED** (spec line 966)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 967)
- `finalized_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 968)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 969)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 970)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 39 — `diagnosis_masters` (spec line 974)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 979)
- `code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 980)
- `name` — `VARCHAR(250)`; Required: **UNSPECIFIED** (spec line 981)
- `description` — `TEXT`; Required: **UNSPECIFIED** (spec line 982)
- `coding_system` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 983)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 984)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 985)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 986)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 40 — `diagnoses` (spec line 989)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 994)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 995)
- `opd_visit_id` — `UUID`; Required: **UNSPECIFIED** (spec line 996)
- `diagnosis_master_id` — `UUID`; Required: **UNSPECIFIED** (spec line 997)
- `code_snapshot` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 998)
- `name_snapshot` — `VARCHAR(250)`; Required: **UNSPECIFIED** (spec line 999)
- `diagnosis_type` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1000)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1001)
- `diagnosed_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1002)
- `diagnosed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1003)
- `resolved_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1004)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1005)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1006)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 41 — `prescriptions` (spec line 1011)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1016)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1017)
- `opd_visit_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1018)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1019)
- `prescription_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1020)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1021)
- `notes` — `TEXT`; Required: **UNSPECIFIED** (spec line 1022)
- `prescribed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1023)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1024)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1025)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 42 — `prescription_items` (spec line 1028)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1033)
- `prescription_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1034)
- `medicine_name` — `VARCHAR(250)`; Required: **UNSPECIFIED** (spec line 1035)
- `dosage` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1036)
- `frequency` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1037)
- `route` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1038)
- `duration_value` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1039)
- `duration_unit` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1040)
- `quantity` — `NUMERIC(12,3)`; Required: **UNSPECIFIED** (spec line 1041)
- `instructions` — `TEXT`; Required: **UNSPECIFIED** (spec line 1042)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1043)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1044)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 43 — `patient_vitals` (spec line 1047)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1052)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1053)
- `opd_visit_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1054)
- `admission_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1055)
- `recorded_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1056)
- `recorded_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1057)
- `temperature` — `NUMERIC(6,2)`; Required: **UNSPECIFIED** (spec line 1058)
- `pulse_rate` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1059)
- `respiratory_rate` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1060)
- `systolic_bp` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1061)
- `diastolic_bp` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1062)
- `spo2` — `NUMERIC(5,2)`; Required: **UNSPECIFIED** (spec line 1063)
- `weight` — `NUMERIC(8,3)`; Required: **UNSPECIFIED** (spec line 1064)
- `height` — `NUMERIC(8,3)`; Required: **UNSPECIFIED** (spec line 1065)
- `notes` — `TEXT`; Required: **UNSPECIFIED** (spec line 1066)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1067)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 44 — `patient_consents` (spec line 1070)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1075)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1076)
- `consent_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1077)
- `consent_version` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1078)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1079)
- `consented_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1080)
- `revoked_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1081)
- `captured_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1082)
- `evidence_document_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1083)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1084)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1085)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 45 — `admission_types` (spec line 1089)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1099)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1100)
- `name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1101)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1102)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1103)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1104)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1105)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 46 — `admissions` (spec line 1108)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1113)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1114)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1115)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1116)
- `admission_type_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1117)
- `admission_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1118)
- `admitting_doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1119)
- `admitted_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1120)
- `discharge_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1121)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1122)
- `reason` — `TEXT`; Required: **UNSPECIFIED** (spec line 1123)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1124)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1125)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 47 — `wards` (spec line 1128)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1133)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1134)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1135)
- `name` — `VARCHAR(150)`; Required: **UNSPECIFIED** (spec line 1136)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1137)
- `ward_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1138)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1139)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1140)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1141)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 48 — `rooms` (spec line 1144)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1149)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1150)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1151)
- `ward_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1152)
- `room_number` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1153)
- `room_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1154)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1155)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1156)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1157)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 49 — `beds` (spec line 1160)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1165)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1166)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1167)
- `ward_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1168)
- `room_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1169)
- `bed_number` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1170)
- `bed_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1171)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1172)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1173)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1174)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 50 — `bed_assignments` (spec line 1179)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1184)
- `admission_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1185)
- `bed_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1186)
- `assigned_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1187)
- `released_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1188)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1189)
- `assigned_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1190)
- `release_reason` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1191)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1192)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1193)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 51 — `admission_doctors` (spec line 1200)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1205)
- `admission_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1206)
- `doctor_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1207)
- `role_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1208)
- `is_primary` — `BOOLEAN`; Required: **UNSPECIFIED** (spec line 1209)
- `assigned_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1210)
- `removed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1211)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1212)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1213)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1214)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 52 — `discharges` (spec line 1217)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1222)
- `admission_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1223)
- `discharge_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1224)
- `discharge_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1225)
- `diagnosis_summary` — `TEXT`; Required: **UNSPECIFIED** (spec line 1226)
- `treatment_summary` — `TEXT`; Required: **UNSPECIFIED** (spec line 1227)
- `discharge_condition` — `TEXT`; Required: **UNSPECIFIED** (spec line 1228)
- `instructions` — `TEXT`; Required: **UNSPECIFIED** (spec line 1229)
- `follow_up_instructions` — `TEXT`; Required: **UNSPECIFIED** (spec line 1230)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1231)
- `finalized_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1232)
- `finalized_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1233)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1234)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1235)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 53 — `sample_types` (spec line 1239)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1250)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1251)
- `name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1252)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1253)
- `container_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1254)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1255)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1256)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1257)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 54 — `lab_test_masters` (spec line 1260)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1265)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1266)
- `name` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 1267)
- `code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1268)
- `description` — `TEXT`; Required: **UNSPECIFIED** (spec line 1269)
- `sample_type_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1270)
- `price` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1271)
- `turnaround_minutes` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1272)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1273)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1274)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1275)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 55 — `lab_orders` (spec line 1279)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1284)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1285)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1286)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1287)
- `opd_visit_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1288)
- `admission_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1289)
- `ordered_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1290)
- `order_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1291)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1292)
- `ordered_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1293)
- `priority` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1294)
- `clinical_notes` — `TEXT`; Required: **UNSPECIFIED** (spec line 1295)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1296)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1297)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 56 — `lab_order_items` (spec line 1300)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1305)
- `lab_order_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1306)
- `lab_test_master_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1307)
- `test_code_snapshot` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1308)
- `test_name_snapshot` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 1309)
- `price_snapshot` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1310)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1311)
- `priority` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1312)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1313)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1314)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 57 — `lab_samples` (spec line 1317)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1322)
- `lab_order_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1323)
- `sample_type_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1324)
- `barcode` — `VARCHAR(150)`; Required: **UNSPECIFIED** (spec line 1325)
- `collected_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1326)
- `collected_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1327)
- `received_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1328)
- `rejected_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1329)
- `rejection_reason` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1330)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1331)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1332)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1333)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 58 — `lab_results` (spec line 1339)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1344)
- `lab_order_item_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1345)
- `entered_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1346)
- `verified_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1347)
- `finalized_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1348)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1349)
- `result_summary` — `TEXT`; Required: **UNSPECIFIED** (spec line 1350)
- `entered_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1351)
- `verified_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1352)
- `finalized_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1353)
- `amended_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1354)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1355)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1356)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 59 — `lab_result_values` (spec line 1359)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1367)
- `lab_result_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1368)
- `parameter_name` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 1369)
- `value_text` — `TEXT`; Required: **UNSPECIFIED** (spec line 1370)
- `numeric_value` — `NUMERIC(19,6)`; Required: **UNSPECIFIED** (spec line 1371)
- `unit` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1372)
- `reference_range` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 1373)
- `abnormal_flag` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1374)
- `sequence_number` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1375)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1376)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1377)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 60 — `lab_reports` (spec line 1380)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1385)
- `lab_order_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1386)
- `report_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1387)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1388)
- `generated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1389)
- `finalized_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1390)
- `amended_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1391)
- `document_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1392)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1393)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1394)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 61 — `modality_types` (spec line 1397)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1409)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1410)
- `name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1411)
- `description` — `TEXT`; Required: **UNSPECIFIED** (spec line 1412)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1413)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1414)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1415)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 62 — `radiology_modalities` (spec line 1418)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1423)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1424)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1425)
- `modality_type_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1426)
- `name` — `VARCHAR(150)`; Required: **UNSPECIFIED** (spec line 1427)
- `code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1428)
- `ae_title` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1429)
- `location` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1430)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1431)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1432)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1433)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 63 — `radiology_procedure_categories` (spec line 1436)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1447)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1448)
- `name` — `VARCHAR(150)`; Required: **UNSPECIFIED** (spec line 1449)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1450)
- `description` — `TEXT`; Required: **UNSPECIFIED** (spec line 1451)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1452)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1453)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1454)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 64 — `radiology_procedures` (spec line 1457)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1462)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1463)
- `category_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1464)
- `name` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 1465)
- `code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1466)
- `price` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1467)
- `duration_minutes` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1468)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1469)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1470)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1471)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 65 — `radiology_orders` (spec line 1474)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1479)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1480)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1481)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1482)
- `opd_visit_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1483)
- `admission_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1484)
- `procedure_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1485)
- `ordered_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1486)
- `accession_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1487)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1488)
- `priority` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1489)
- `clinical_indication` — `TEXT`; Required: **UNSPECIFIED** (spec line 1490)
- `ordered_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1491)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1492)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1493)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 66 — `radiology_studies` (spec line 1498)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1503)
- `radiology_order_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1504)
- `modality_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1505)
- `performed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1506)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1507)
- `technician_user_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1508)
- `completed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1509)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1510)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1511)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 67 — `radiology_reports` (spec line 1514)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1519)
- `radiology_study_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1520)
- `radiologist_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1521)
- `report_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1522)
- `findings` — `TEXT`; Required: **UNSPECIFIED** (spec line 1523)
- `impression` — `TEXT`; Required: **UNSPECIFIED** (spec line 1524)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1525)
- `preliminary_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1526)
- `finalized_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1527)
- `amended_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1528)
- `document_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1529)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1530)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1531)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 68 — `dicom_studies` (spec line 1534)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1539)
- `radiology_study_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1540)
- `study_instance_uid` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 1541)
- `accession_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1542)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1543)
- `pacs_system` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1544)
- `pacs_study_id` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1545)
- `study_date` — `DATE`; Required: **UNSPECIFIED** (spec line 1546)
- `study_description` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1547)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1548)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1549)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1550)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 69 — `dicom_series` (spec line 1555)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1560)
- `dicom_study_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1561)
- `series_instance_uid` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 1562)
- `series_number` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1563)
- `modality` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1564)
- `series_description` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1565)
- `pacs_series_id` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1566)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1567)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1568)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1569)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 70 — `dicom_instances` (spec line 1572)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1577)
- `dicom_series_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1578)
- `sop_instance_uid` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 1579)
- `instance_number` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1580)
- `pacs_instance_id` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1581)
- `storage_reference` — `VARCHAR(1000)`; Required: **UNSPECIFIED** (spec line 1582)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1583)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1584)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1585)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 71 — `patient_charges` (spec line 1590)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1595)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1596)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1597)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1598)
- `service_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1599)
- `opd_visit_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1600)
- `admission_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1601)
- `quantity` — `NUMERIC(12,3)`; Required: **UNSPECIFIED** (spec line 1602)
- `unit_price` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1603)
- `gross_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1604)
- `charge_date` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1605)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1606)
- `created_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1607)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1608)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1609)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 72 — `patient_bills` (spec line 1612)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1617)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1618)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1619)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1620)
- `bill_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1621)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1622)
- `gross_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1623)
- `discount_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1624)
- `taxable_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1625)
- `tax_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1626)
- `round_off` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1627)
- `grand_total` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1628)
- `paid_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1629)
- `outstanding_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1630)
- `issued_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1631)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1632)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1633)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 73 — `patient_bill_items` (spec line 1636)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1641)
- `patient_bill_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1642)
- `patient_charge_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1643)
- `service_name_snapshot` — `VARCHAR(250)`; Required: **UNSPECIFIED** (spec line 1644)
- `quantity` — `NUMERIC(12,3)`; Required: **UNSPECIFIED** (spec line 1645)
- `unit_price` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1646)
- `gross_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1647)
- `discount_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1648)
- `taxable_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1649)
- `tax_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1650)
- `total_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1651)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1652)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1653)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 74 — `patient_discounts` (spec line 1656)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1661)
- `patient_bill_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1662)
- `discount_type` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1663)
- `description` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1664)
- `percentage` — `NUMERIC(8,4)`; Required: **UNSPECIFIED** (spec line 1665)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1666)
- `approved_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1667)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1668)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1669)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 75 — `patient_tax_records` (spec line 1673)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1678)
- `patient_bill_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1679)
- `patient_bill_item_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1680)
- `tax_name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1681)
- `tax_code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1682)
- `rate` — `NUMERIC(8,4)`; Required: **UNSPECIFIED** (spec line 1683)
- `taxable_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1684)
- `tax_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1685)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1686)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 76 — `patient_adjustments` (spec line 1690)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1701)
- `patient_bill_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1702)
- `adjustment_type` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1703)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1704)
- `reason` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1705)
- `approved_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1706)
- `created_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1707)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1708)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1709)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 77 — `payment_methods` (spec line 1712)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1724)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1725)
- `name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1726)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1727)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1728)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1729)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1730)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 78 — `patient_payments` (spec line 1733)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1738)
- `patient_bill_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1739)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1740)
- `payment_method_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1741)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1742)
- `currency_code` — `CHAR(3)`; Required: **UNSPECIFIED** (spec line 1743)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1744)
- `paid_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1745)
- `reference_number` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1746)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1747)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1748)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 79 — `patient_payment_transactions` (spec line 1751)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1756)
- `patient_payment_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1757)
- `gateway_name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1758)
- `transaction_reference` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1759)
- `gateway_request_id` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1760)
- `gateway_response_code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1761)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1762)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1763)
- `initiated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1764)
- `completed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1765)
- `failure_reason` — `TEXT`; Required: **UNSPECIFIED** (spec line 1766)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1767)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1768)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 80 — `refund_methods` (spec line 1772)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1782)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1783)
- `name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1784)
- `code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1785)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1786)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1787)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1788)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 81 — `patient_refunds` (spec line 1791)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1796)
- `patient_payment_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1797)
- `refund_method_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1798)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1799)
- `reason` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1800)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1801)
- `requested_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1802)
- `approved_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1803)
- `processed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1804)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1805)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1806)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 82 — `patient_receipts` (spec line 1810)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1815)
- `patient_payment_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1816)
- `receipt_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1817)
- `document_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1818)
- `issued_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1819)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1820)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 83 — `saas_invoices` (spec line 1823)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1828)
- `company_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1829)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1830)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1831)
- `subscription_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1832)
- `invoice_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1833)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1834)
- `subtotal` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1835)
- `discount_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1836)
- `taxable_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1837)
- `tax_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1838)
- `round_off` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1839)
- `grand_total` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1840)
- `paid_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1841)
- `outstanding_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1842)
- `issued_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1843)
- `due_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1844)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1845)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1846)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 84 — `saas_invoice_items` (spec line 1849)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1854)
- `saas_invoice_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1855)
- `plan_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1856)
- `description` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1857)
- `quantity` — `NUMERIC(12,3)`; Required: **UNSPECIFIED** (spec line 1858)
- `unit_price` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1859)
- `price_snapshot` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1860)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1861)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1862)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1863)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 85 — `saas_discounts` (spec line 1866)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1871)
- `saas_invoice_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1872)
- `discount_type` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1873)
- `description` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1874)
- `percentage` — `NUMERIC(8,4)`; Required: **UNSPECIFIED** (spec line 1875)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1876)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1877)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1878)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 86 — `saas_coupons` (spec line 1881)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1886)
- `company_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1887)
- `code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1888)
- `name` — `VARCHAR(150)`; Required: **UNSPECIFIED** (spec line 1889)
- `discount_type` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1890)
- `discount_value` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1891)
- `max_discount_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1892)
- `max_total_usages` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1893)
- `max_usages_per_organization` — `INTEGER`; Required: **UNSPECIFIED** (spec line 1894)
- `valid_from` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1895)
- `valid_to` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1896)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 1897)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1898)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1899)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 87 — `saas_coupon_usages` (spec line 1902)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1907)
- `coupon_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1908)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1909)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1910)
- `saas_invoice_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1911)
- `discount_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1912)
- `used_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1913)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1914)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 88 — `saas_tax_records` (spec line 1918)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1923)
- `saas_invoice_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1924)
- `saas_invoice_item_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1925)
- `tax_name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1926)
- `tax_code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 1927)
- `rate` — `NUMERIC(8,4)`; Required: **UNSPECIFIED** (spec line 1928)
- `taxable_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1929)
- `tax_amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1930)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1931)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 89 — `saas_payments` (spec line 1935)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1940)
- `saas_invoice_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1941)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1942)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1943)
- `currency_code` — `CHAR(3)`; Required: **UNSPECIFIED** (spec line 1944)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1945)
- `paid_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1946)
- `reference_number` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1947)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1948)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1949)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 90 — `saas_payment_transactions` (spec line 1952)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1957)
- `saas_payment_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1958)
- `gateway_name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1959)
- `transaction_reference` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1960)
- `gateway_request_id` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 1961)
- `gateway_response_code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1962)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1963)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1964)
- `initiated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1965)
- `completed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1966)
- `failure_reason` — `TEXT`; Required: **UNSPECIFIED** (spec line 1967)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1968)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1969)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 91 — `saas_refunds` (spec line 1972)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1977)
- `saas_payment_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1978)
- `amount` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 1979)
- `reason` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 1980)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 1981)
- `requested_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1982)
- `approved_by` — `UUID`; Required: **UNSPECIFIED** (spec line 1983)
- `processed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1984)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1985)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1986)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11, D-12. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 92 — `saas_receipts` (spec line 1989)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 1994)
- `saas_payment_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1995)
- `receipt_number` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 1996)
- `document_id` — `UUID`; Required: **UNSPECIFIED** (spec line 1997)
- `issued_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1998)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 1999)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 93 — `notification_templates` (spec line 2002)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2007)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2008)
- `code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2009)
- `channel` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 2010)
- `subject_template` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 2011)
- `body_template` — `TEXT`; Required: **UNSPECIFIED** (spec line 2012)
- `language_code` — `VARCHAR(20)`; Required: **UNSPECIFIED** (spec line 2013)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 2014)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2015)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2016)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 94 — `notifications` (spec line 2024)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2029)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2030)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2031)
- `user_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2032)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2033)
- `template_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2034)
- `event_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2035)
- `channel` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 2036)
- `title` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 2037)
- `body` — `TEXT`; Required: **UNSPECIFIED** (spec line 2038)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 2039)
- `scheduled_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2040)
- `sent_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2041)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2042)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2043)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 95 — `notification_logs` (spec line 2046)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2051)
- `notification_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2052)
- `provider_name` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2053)
- `provider_message_id` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 2054)
- `attempt_number` — `INTEGER`; Required: **UNSPECIFIED** (spec line 2055)
- `status` — `VARCHAR(40)`; Required: **UNSPECIFIED** (spec line 2056)
- `response_code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2057)
- `response_message` — `TEXT`; Required: **UNSPECIFIED** (spec line 2058)
- `attempted_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2059)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2060)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 96 — `patient_portal_accounts` (spec line 2063)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2068)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2069)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2070)
- `email` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 2071)
- `phone` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 2072)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 2073)
- `verified_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2074)
- `last_login_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2075)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2076)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2077)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 97 — `patient_portal_credentials` (spec line 2081)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2086)
- `portal_account_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2087)
- `password_hash` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 2088)
- `failed_attempts` — `INTEGER`; Required: **UNSPECIFIED** (spec line 2089)
- `locked_until` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2090)
- `password_changed_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2091)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2092)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2093)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 98 — `patient_portal_sessions` (spec line 2098)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2103)
- `portal_account_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2104)
- `token_hash` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 2105)
- `expires_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2106)
- `revoked_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2107)
- `ip_address` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2108)
- `user_agent` — `TEXT`; Required: **UNSPECIFIED** (spec line 2109)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2110)
- `last_used_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2111)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 99 — `document_types` (spec line 2114)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2127)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2128)
- `code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2129)
- `name` — `VARCHAR(200)`; Required: **UNSPECIFIED** (spec line 2130)
- `description` — `TEXT`; Required: **UNSPECIFIED** (spec line 2131)
- `allowed_extensions` — `JSONB`; Required: **UNSPECIFIED** (spec line 2132)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 2133)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2134)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2135)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 100 — `documents` (spec line 2138)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2143)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2144)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2145)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2146)
- `document_type_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2147)
- `entity_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2148)
- `entity_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2149)
- `title` — `VARCHAR(300)`; Required: **UNSPECIFIED** (spec line 2150)
- `file_name` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 2151)
- `mime_type` — `VARCHAR(150)`; Required: **UNSPECIFIED** (spec line 2152)
- `file_size` — `BIGINT`; Required: **UNSPECIFIED** (spec line 2153)
- `storage_provider` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2154)
- `storage_key` — `VARCHAR(1000)`; Required: **UNSPECIFIED** (spec line 2155)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 2156)
- `visibility` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 2157)
- `created_by` — `UUID`; Required: **UNSPECIFIED** (spec line 2158)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2159)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2160)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11, D-13. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 101 — `document_versions` (spec line 2165)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2170)
- `document_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2171)
- `version_number` — `INTEGER`; Required: **UNSPECIFIED** (spec line 2172)
- `file_name` — `VARCHAR(500)`; Required: **UNSPECIFIED** (spec line 2173)
- `mime_type` — `VARCHAR(150)`; Required: **UNSPECIFIED** (spec line 2174)
- `file_size` — `BIGINT`; Required: **UNSPECIFIED** (spec line 2175)
- `storage_key` — `VARCHAR(1000)`; Required: **UNSPECIFIED** (spec line 2176)
- `checksum` — `VARCHAR(255)`; Required: **UNSPECIFIED** (spec line 2177)
- `created_by` — `UUID`; Required: **UNSPECIFIED** (spec line 2178)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2179)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-11. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 102 — `audit_logs` (spec line 2185)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2190)
- `company_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2191)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2192)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2193)
- `user_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2194)
- `patient_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2195)
- `action` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2196)
- `module` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2197)
- `entity_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2198)
- `entity_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2199)
- `old_values` — `JSONB`; Required: **UNSPECIFIED** (spec line 2200)
- `new_values` — `JSONB`; Required: **UNSPECIFIED** (spec line 2201)
- `ip_address` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2202)
- `user_agent` — `TEXT`; Required: **UNSPECIFIED** (spec line 2203)
- `request_id` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2204)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2205)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10, D-11, D-13. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**

### Table 103 — `service_masters` (spec line 2210)

Columns exactly listed in Document 02:
- `id` — `UUID`; Required: **UNSPECIFIED** (spec line 2224)
- `organization_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2225)
- `branch_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2226)
- `department_id` — `UUID`; Required: **UNSPECIFIED** (spec line 2227)
- `code` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2228)
- `name` — `VARCHAR(250)`; Required: **UNSPECIFIED** (spec line 2229)
- `description` — `TEXT`; Required: **UNSPECIFIED** (spec line 2230)
- `service_type` — `VARCHAR(100)`; Required: **UNSPECIFIED** (spec line 2231)
- `default_price` — `NUMERIC(19,4)`; Required: **UNSPECIFIED** (spec line 2232)
- `tax_applicable` — `BOOLEAN`; Required: **UNSPECIFIED** (spec line 2233)
- `tax_code` — `VARCHAR(50)`; Required: **UNSPECIFIED** (spec line 2234)
- `status` — `VARCHAR(30)`; Required: **UNSPECIFIED** (spec line 2235)
- `created_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2236)
- `updated_at` — `TIMESTAMPTZ`; Required: **UNSPECIFIED** (spec line 2237)

Decision coverage: D-01A, D-02, D-03, D-04, D-05, D-06, D-07, D-08, D-09, D-10. **Status: D-01 and D-01A approved; remaining listed decisions pending; no migration mapping exists.**


