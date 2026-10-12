# HMS SaaS — Document 02 Database Verification & Implementation Work Sheet

**Project:** HMS SaaS
**Specification:** DOCUMENT 02 — HMS SaaS COMPLETE DATABASE SPECIFICATION v1.0
**Canonical Table Count:** 103
**Date:** 2026-10-11
**Phase:** READ-ONLY AUDIT + PROPOSED WORK PLAN (no implementation performed)
**Status:** `BLOCKED_BY_OWNER_DECISIONS` (see Section G)

---

## 0. Scope, method and verification limitations

This audit is read-only. No source code, SQL, migration, entity, repository, schema, data, Git history, or configuration was modified. Only non-destructive inspection commands were executed.

**Verification evidence used**
1. Document 02 (§125 canonical list, §108–115 relationship maps, §1–124 rules).
2. Flyway migrations `V1`–`V8` (read: 103 `CREATE TABLE`, 0 `CREATE INDEX`, 0 `CHECK`, 11 `FOREIGN KEY`, 3 `ALTER TABLE`).
3. Java sources: 103 `@Entity` classes and 103 Spring Data repository interfaces; 4 `@ManyToOne` associations; 2 master CRUD controllers/services; 1 common `SecurityFoundationConfig`.
4. Existing decision records: `Database-Design-Decision-Register.md` (D-01…D-13; approved = D-01, D-01A, D-02 Stage 1, Table 19 field-level, Batch 1 Tables 01–03, Batch 2 Tables 04–06), `Database-and-Backend-Decision-Package.md`, `P0-Owner-Approval-Packet.md`, `Database-Implementation-Status.md`, `Project-Remaining-Work-Audit.md`, `Next-Phase-Worklog.md`, `Database-V8-Deployment-Preflight.md`.
5. Tests: suite re-executed in this session from `backend`: **53 tests run, 0 failures, 0 errors, 3 skipped — `BUILD SUCCESS`**. The 3 skipped tests are `DatabaseFoundationIntegrationTests` (catalog/FK/unique checks on disposable PostgreSQL 14.24 Testcontainers), skipped because the Docker daemon is not running in this environment (`@Testcontainers(disabledWithoutDocker = true)`). Prior recorded runs (see `Database-Implementation-Status.md`, `Project-Remaining-Work-Audit.md`) executed those 3 tests against disposable PostgreSQL 14.24 and reported V1–V8 applied successfully with the 103-table/1,104-column catalog asserted. **Those DB-integration results were not re-executed in this session.**

**Clarification on "database status"**
- *Disposable PostgreSQL catalog verification* (table/column/type/PK/FK/unique inventory) was previously executed and passed, and is recorded as such below.
- *Live persistent database verification* (`localhost:5432/hms_saas`, docker-compose Postgres 14) is **BLOCKED** for all 103 tables: no persistent instance was started or accessed, and no deployment history ledger exists in the repository. `Database-V8-Deployment-Preflight.md` lists the environment-owner checks that remain open.
- Therefore, table-level "Database status" below distinguishes *catalog verified (disposable PG)* from *persistent target unverified*.

---

## A. Executive Summary

| Metric | Count | Notes |
|---|---|---|
| Canonical tables (Section 125) | **103** | Names match one-to-one with `CREATE TABLE` in V2–V7 |
| Tables VERIFIED_COMPLETE (full 15-point scope) | **0** | See definition below |
| Tables PARTIALLY_COMPLETE | **103** | DDL layer complete; constraint/tenant/lifecycle/test layers open |
| Tables MISSING | **0** | |
| Tables BLOCKED (overall status) | **0** | Persistent-DB *evidence* blocked separately for all 103 |
| Tables NOT_APPLICABLE | **0** | |
| DDL-layer coverage | **103/103 (100 %)** | Migration + columns + types + PK + entity mapping verified |
| Full-requirement coverage | **0/103 (0 %)** | No table meets all 15 verification items |
| Live database verification coverage | **0/103 (0 %)** | No persistent target inspected |

**Is the database implementation-ready? — NO.**

Reason: the migration/entity *skeleton* is present, but the schema is not yet the approved production contract. Pending owner decisions materially change the DDL (field-level nullability D-02, FK inventory/actions D-03/D-04, tenant-pair composite FKs D-10, checks/lifecycle D-06, indexes D-07, defaults D-08, timestamp ownership D-09, concurrency D-12, audit/document policy D-11/D-13). Deploying or "completing" the current schema now would entrench conservative defaults as de-facto policy. See Section G.

### Status definitions used in this sheet
- **VERIFIED_COMPLETE** — all applicable items of the 15-point checklist implemented and backed by executed passing evidence.
- **PARTIALLY_COMPLETE** — some items implemented/verified; others missing or pending an approved decision.
- **MISSING** — required implementation absent.
- **BLOCKED** — verification impossible due to access/dependency/owner-decision.
- **NOT_APPLICABLE** — requirement does not apply (with reason).

No table is marked complete merely because it exists.

---

## B. Table-by-Table Verification Matrix

**Column legend**
- **Mig** (Migration): `P` = present (V2–V7 + V8 corrections).
- **DB** (database catalog, disposable PG, previously executed): `✓` = verified. Persistent targets: BLOCKED everywhere (not repeated).
- **Ent** (entity/repository): `✓` = present, mapped, previously Hibernate-validated.
- **C/I** (constraints/indexes): FK count + unique constraints; `Ø` = none beyond PK; note dropped/omitted uniques.
- **Test**: `CAT` = catalog/DDL covered by `DatabaseFoundationIntegrationTests`; `U` = unit test coverage for that entity's layer; `–` = no behavior test.
- **Status**: all rows `P/C` (PARTIAL) — see Section A. No row is VERIFIED_COMPLETE.

**Global pending-work codes used below** (name of the pending item, not an approval):
- `N2` field-level nullability (D-02) for unmarked columns · `D05` uniqueness scope (D-05) · `FK` extra/optional FKs (D-03) + actions (D-04) · `D10` tenant-pair consistency (D-10) · `CHK` checks/state/lifecycle (D-06) · `IDX` indexes (D-07) · `DEF` defaults (D-08) · `TS` timestamp/actor ownership (D-09) · `CONC` concurrency (D-12) · `WF` workflow service/API + tests.
**Every table** already carries `N2 IDX TS WF` implicitly; the matrix lists only the *extra* codes per table.

### Tenant groups (for D-10)
- **Tenant-pair (org + branch) — 25 tables:** subscriptions, user_roles, user_branches, departments, holidays, appointment_types, appointments, opd_visits, numbering_sequences, admissions, wards, rooms, beds, lab_orders, radiology_modalities, radiology_orders, patient_charges, patient_bills, saas_invoices, saas_coupon_usages, notifications, documents, audit_logs, service_masters, branches(1 org FK only; no pair). All 25 need `D10` broadly; listed per row below where both columns exist.
- **Org-only tables:** users, login_audit_logs, roles, patients, visit_types, admission_types, sample_types, lab_test_masters, radiology_procedure_categories, radiology_procedures, payment_methods, refund_methods, hospital_settings, saas_payments, notification_templates, patient_portal_accounts, document_types.

### Rows 01–20 (tenancy, subscription, users, RBAC, settings)

| # | Table | Mig | DB | Ent | C/I (current) | Test | Status | Pending (beyond global) |
|---|---|---|---|---|---|---|---|---|
| 01 | companies | P | ✓ | ✓ | 0 FK; `uq_companies_code` | CAT | P/C | D05 (case/normalization), CHK |
| 02 | organizations | P | ✓ | ✓ | 1 FK (company) RESTRICT; `uq(company_id,code)` | CAT+U | P/C | FK action approval, D10 |
| 03 | branches | P | ✓ | ✓ | 1 FK (organization) RESTRICT; `uq(organization_id,code)`; @ManyToOne | CAT+U | P/C | FK action approval, D10, D05 |
| 04 | plans | P | ✓ | ✓ | 1 FK (company) RESTRICT; `uq(company_id,code)`; @ManyToOne | CAT+U | P/C | D05, price-change history |
| 05 | features | P | ✓ | ✓ | 0 FK; `uq_features_code`; @ManyToOne n/a | CAT | P/C | D05 |
| 06 | plan_features | P | ✓ | ✓ | 2 FK; `uq(plan_id,feature_id)`; @ManyToOne x2 | CAT | P/C | definitions |
| 07 | subscriptions | P | ✓ | ✓ | 3 FK (org/branch/plan) RESTRICT; no "one ACTIVE/TRIAL per branch" | CAT | P/C | **D10** (org/branch match), **CONC**, D05, D12 subscription state |
| 08 | users | P | ✓ | ✓ | 0 FK; email unique-within-org NOT enforced (policy) | CAT | P/C | **D05** email, D10 |
| 09 | user_credentials | P | ✓ | ✓ | 1 FK (user); `uq_user_id`; hash-only storage | CAT | P/C | lockout/credential workflow, D11 |
| 10 | refresh_tokens | P | ✓ | ✓ | 0 FK; hash-only | CAT | P/C | token lifecycle/rotation, D11 |
| 11 | login_audit_logs | P | ✓ | ✓ | 0 FK; append-only intent | CAT | P/C | D11 retention, D05 |
| 12 | roles | P | ✓ | ✓ | 0 FK; scope_type present | CAT | P/C | D10, RBAC scope |
| 13 | permissions | P | ✓ | ✓ | `uq_permissions_code` | CAT | P/C | seed catalogue |
| 14 | role_permissions | P | ✓ | ✓ | `uq(role_id,permission_id)`; 0 FK | CAT | P/C | FK targets, seeds |
| 15 | user_roles | P | ✓ | ✓ | 0 FK; `branch_id` nullable (spec YES/NO + D-02 qualification) | CAT | P/C | **branch-rule enforcement is conditional, NOT invented**; D10, FK (assigned_by) |
| 16 | user_branches | P | ✓ | ✓ | `uq(user_id,branch_id)`; 0 FK | CAT | P/C | **D10**, FK targets |
| 17 | user_departments | P | ✓ | ✓ | `uq(user_id,department_id)`; 0 FK | CAT | P/C | FK targets |
| 18 | departments | P | ✓ | ✓ | `uq(branch_id,code)`; 0 FK | CAT | P/C | **D10**, FK to branch/org |
| 19 | hospital_settings | P | ✓ | ✓ | `uq(organization_id)`; V8 `legal_name NOT NULL`; logo_url nullable | CAT | P/C | D10, FK org, one-to-one lifecycle |
| 20 | branch_settings | P | ✓ | ✓ | `uq(branch_id)`; all columns nullable (source unmarked) | CAT | P/C | N2 (whole table), D10 |

### Rows 21–44 (holidays, patients, doctors, OPD, numbering, clinical)

| # | Table | Mig | DB | Ent | C/I (current) | Test | Status | Pending (beyond global) |
|---|---|---|---|---|---|---|---|---|
| 21 | holidays | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, D10, D05 |
| 22 | patients | P | ✓ | ✓ | 2 FK (gender, blood group) via V7 ALTER; `uq(org,uhid)` | CAT | P/C | D05, extra FKs, D10 (org scope) |
| 23 | gender_masters | P | ✓ | ✓ | `code` unique NOT enforced (D-05 approved "should" → stay unenforced) | CAT+U | P/C | D05 (only if re-opened), seeds |
| 24 | blood_group_masters | P | ✓ | ✓ | 0 FK; no unique | CAT+U | P/C | N2, seeds |
| 25 | patient_contacts | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, FK patient, primary-contact rule |
| 26 | patient_identifiers | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, FK patient, D11 sensitive-data |
| 27 | doctor_profiles | P | ✓ | ✓ | `uq_user_id` REMOVED by V8 (D-05 "usually" → unenforced) | CAT | P/C | D05 (only if re-opened) |
| 28 | doctor_fees | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, FK, fee version rules |
| 29 | doctor_schedules | P | ✓ | ✓ | 0 FK; day_of_week SMALLINT, TIME mapped (tested) | CAT+U | P/C | slot/timezone, **CONC** overlaps |
| 30 | doctor_leaves | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, availability integration |
| 31 | doctor_blocked_slots | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, **CONC** |
| 32 | appointment_types | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, D10 |
| 33 | appointments | P | ✓ | ✓ | 0 FK | CAT | P/C | **D10**, **CONC** booking, D05 number, slot overlap |
| 34 | opd_visits | P | ✓ | ✓ | 0 FK; `appointment_id` nullable (walk-in, D-02 qualification) | CAT | P/C | D10, D05 visit_number |
| 35 | visit_types | P | ✓ | ✓ | 0 FK | CAT | P/C | N2 |
| 36 | numbering_sequences | P | ✓ | ✓ | 0 FK | CAT | P/C | **CONC** (atomic alloc; MAX+1 FORBIDDEN), D05 |
| 37 | consultations | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, one-per-visit |
| 38 | clinical_notes | P | ✓ | ✓ | 0 FK; version_number present | CAT | P/C | **CHK** finalized-history (no silent overwrite), **CONC** |
| 39 | diagnosis_masters | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, catalogue |
| 40 | diagnoses | P | ✓ | ✓ | 0 FK; snapshot columns present | CAT | P/C | N2, snapshot rule (clinical) |
| 41 | prescriptions | P | ✓ | ✓ | 0 FK | CAT | P/C | D05 prescription_number |
| 42 | prescription_items | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, FK prescription |
| 43 | patient_vitals | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, FK |
| 44 | patient_consents | P | ✓ | ✓ | 0 FK; evidence_document_id | CAT | P/C | N2, D13 polymorphic ref, retention |

### Rows 45–70 (IPD, laboratory, radiology, DICOM)

| # | Table | Mig | DB | Ent | C/I (current) | Test | Status | Pending (beyond global) |
|---|---|---|---|---|---|---|---|---|
| 45 | admission_types | P | ✓ | ✓ | 0 FK | CAT | P/C | N2 |
| 46 | admissions | P | ✓ | ✓ | 0 FK | CAT | P/C | D10, D05 admission_number, **CONC** |
| 47 | wards | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, D10, D05 |
| 48 | rooms | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, D10, D05, FK ward |
| 49 | beds | P | ✓ | ✓ | 0 FK; bed_number uniqueness (scope ambiguous, unenforced) | CAT | P/C | **D05** scope, D10 |
| 50 | bed_assignments | P | ✓ | ✓ | 0 FK | CAT | P/C | **CONC** at-most-one-active per bed/admission; **CHK** |
| 51 | admission_doctors | P | ✓ | ✓ | 0 FK; is_primary | CAT | P/C | N2, primary-rule |
| 52 | discharges | P | ✓ | ✓ | 0 FK; "finalization releases bed" not enforced | CAT | P/C | **CHK**, FK admission, workflow |
| 53 | sample_types | P | ✓ | ✓ | 0 FK | CAT | P/C | N2 |
| 54 | lab_test_masters | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, price snapshot rules |
| 55 | lab_orders | P | ✓ | ✓ | 0 FK | CAT | P/C | D10, D05 order_number |
| 56 | lab_order_items | P | ✓ | ✓ | 0 FK; snapshot columns present | CAT | P/C | N2, FK |
| 57 | lab_samples | P | ✓ | ✓ | 0 FK; rejected_at kept (history) | CAT | P/C | **CHK** rejection/recollection workflow |
| 58 | lab_results | P | ✓ | ✓ | 0 FK; status/amended_at | CAT | P/C | **CHK** verify/finalize/amend |
| 59 | lab_result_values | P | ✓ | ✓ | 0 FK; reference range | CAT | P/C | N2 |
| 60 | lab_reports | P | ✓ | ✓ | 0 FK; document_id | CAT | P/C | D13, FK doc, finalization |
| 61 | modality_types | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, seeds |
| 62 | radiology_modalities | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, D10 |
| 63 | radiology_procedure_categories | P | ✓ | ✓ | 0 FK | CAT | P/C | N2 |
| 64 | radiology_procedures | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, price snapshot |
| 65 | radiology_orders | P | ✓ | ✓ | 0 FK; accession_number ≠ DICOM UID | CAT | P/C | D10, D05 accession_number |
| 66 | radiology_studies | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, FK |
| 67 | radiology_reports | P | ✓ | ✓ | 0 FK; status/amended_at; document_id | CAT | P/C | **CHK** finalization/amendment, D13 |
| 68 | dicom_studies | P | ✓ | ✓ | 0 FK; study_instance_uid uniqueness (scope ambiguous, unenforced) | CAT | P/C | **D05**, FK study |
| 69 | dicom_series | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, FK |
| 70 | dicom_instances | P | ✓ | ✓ | 0 FK; **no binary stored** (storage_reference only) ✅ | CAT | P/C | N2, FK, PACS config |

### Rows 71–82 (patient billing)

| # | Table | Mig | DB | Ent | C/I (current) | Test | Status | Pending (beyond global) |
|---|---|---|---|---|---|---|---|---|
| 71 | patient_charges | P | ✓ | ✓ | 0 FK | CAT | P/C | D10, FK service/patient, monetary validation |
| 72 | patient_bills | P | ✓ | ✓ | 0 FK | CAT | P/C | D10, D05 bill_number, totals integrity, **CHK** |
| 73 | patient_bill_items | P | ✓ | ✓ | 0 FK; snapshots present | CAT | P/C | FK bill/charge, totals |
| 74 | patient_discounts | P | ✓ | ✓ | 0 FK; approved_by | CAT | P/C | approval workflow (high-risk) |
| 75 | patient_tax_records | P | ✓ | ✓ | 0 FK; **separate from SaaS tax** ✅ | CAT | P/C | tax calc, snapshot |
| 76 | patient_adjustments | P | ✓ | ✓ | 0 FK; approved_by/created_by | CAT | P/C | approval workflow |
| 77 | payment_methods | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, seeds |
| 78 | patient_payments | P | ✓ | ✓ | 0 FK | CAT | P/C | **CONC** payment state, D05 reference |
| 79 | patient_payment_transactions | P | ✓ | ✓ | 0 FK; retry = new row (documented) | CAT | P/C | **CONC**/idempotency, FK |
| 80 | refund_methods | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, seeds |
| 81 | patient_refunds | P | ✓ | ✓ | 0 FK | CAT | P/C | **CHK** refund ≤ refundable, **CONC** |
| 82 | patient_receipts | P | ✓ | ✓ | 0 FK; document_id | CAT | P/C | D13, D05 receipt_number |

### Rows 83–92 (SaaS billing — separated from patient billing)

| # | Table | Mig | DB | Ent | C/I (current) | Test | Status | Pending (beyond global) |
|---|---|---|---|---|---|---|---|---|
| 83 | saas_invoices | P | ✓ | ✓ | 0 FK | CAT | P/C | D10, D05 invoice_number, totals, **CHK** |
| 84 | saas_invoice_items | P | ✓ | ✓ | 0 FK; price_snapshot | CAT | P/C | FK invoice/plan |
| 85 | saas_discounts | P | ✓ | ✓ | 0 FK | CAT | P/C | N2 |
| 86 | saas_coupons | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, coupon rules |
| 87 | saas_coupon_usages | P | ✓ | ✓ | 0 FK | CAT | P/C | **CONC** limits, D10 |
| 88 | saas_tax_records | P | ✓ | ✓ | 0 FK; **separate from patient tax** ✅ | CAT | P/C | tax calc, snapshot |
| 89 | saas_payments | P | ✓ | ✓ | 0 FK | CAT | P/C | **CONC** payment state |
| 90 | saas_payment_transactions | P | ✓ | ✓ | 0 FK; retry = new row | CAT | P/C | **CONC**/idempotency |
| 91 | saas_refunds | P | ✓ | ✓ | 0 FK | CAT | P/C | **CHK** refund ≤ refundable |
| 92 | saas_receipts | P | ✓ | ✓ | 0 FK; document_id | CAT | P/C | D13, D05 receipt_number |

### Rows 93–103 (notifications, patient portal, documents, audit, service masters)

| # | Table | Mig | DB | Ent | C/I (current) | Test | Status | Pending (beyond global) |
|---|---|---|---|---|---|---|---|---|
| 93 | notification_templates | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, dedup code+channel+lang |
| 94 | notifications | P | ✓ | ✓ | 0 FK | CAT | P/C | D10, FK user/patient/template |
| 95 | notification_logs | P | ✓ | ✓ | 0 FK | CAT | P/C | N2, provider config |
| 96 | patient_portal_accounts | P | ✓ | ✓ | 0 FK; one-active-portal-identity policy unenforced | CAT | P/C | **D05** policy, D10 |
| 97 | patient_portal_credentials | P | ✓ | ✓ | 0 FK; hash-only ✅ | CAT | P/C | portal auth workflow |
| 98 | patient_portal_sessions | P | ✓ | ✓ | 0 FK; token_hash ✅ | CAT | P/C | session lifecycle, D11 |
| 99 | document_types | P | ✓ | ✓ | 0 FK; allowed_extensions JSONB | CAT | P/C | N2, config |
| 100 | documents | P | ✓ | ✓ | 0 FK; **binaries outside PG** (storage_provider/key) ✅; entity_type/entity_id polymorphic | CAT | P/C | **D10**, **D13**, D11 retention |
| 101 | document_versions | P | ✓ | ✓ | `uq(document_id,version_number)`; 0 FK | CAT | P/C | **CHK** history/immutability, D13 |
| 102 | audit_logs | P | ✓ | ✓ | 0 FK; append-only **NOT enforced** (no restricted role/trigger) | CAT | P/C | **D11** append-only + redaction + retention, **D13**, D10 |
| 103 | service_masters | P | ✓ | ✓ | 0 FK | CAT | P/C | D10, D05, tax_applicable rules |

**Matrix note:** every row is PARTIALLY_COMPLETE because items 15-point checklist items 9–12 (checks, indexes, tenant/branch isolation, relationships/lifecycle/audit/deletion) and item 15 (behavior tests) are open for all tables. The `CAT` test is genuine executed-passing evidence (prior runs) that the DDL catalog matches the specification; it is not workflow evidence.

### Summary of outstanding DDL-level gaps by count
- FKs implemented: **11** of the explicitly-named set; of those, Batch 1/2 (5) are approved, the other 6 (subscriptions 3, user_credentials 1, patients 2) are implemented-but-not-yet-approved under D-03.
- FKs in the relationship maps but NOT implemented (candidates pending D-03): all remaining relational columns (e.g., appointments → patient/doctor/department, patient_bill_items → patient_bills, lab_order_items → lab_orders, document_versions → documents, role_permissions → roles/permissions, user_roles → users/roles, refresh_tokens → users, etc.).
- CHECK constraints: **0** (spec defines none; D-06 pending).
- Business indexes: **0** (D-07 pending). Note PostgreSQL does not auto-index FK columns.
- Composite tenant-pair FKs `(organization_id, branch_id) → branches(organization_id, id)`: **0** of the 25 tenant-pair tables (D-10 pending).
- Unique constraints implemented: 18; deliberately unenforced per approved decisions: `gender_masters.code`, `doctor_profiles.user_id`; pending-policy: `users.email`, `beds.bed_number` scope, `dicom_studies.study_instance_uid` scope, subscription-per-branch, one-active-portal-identity.

### Critical rules verification (Section 3 of the brief)

| Rule | Evidence | Verdict |
|---|---|---|
| Tenant hierarchy companies→organizations→branches | FKs present for org→company, branch→org; no composite pair enforcement anywhere | **PARTIAL** — hierarchy sound; pair consistency open (D-10) |
| Cross-tenant data access prevented | No tenant-aware repository/query/context layer (`common/tenant` = empty), no composite FKs, no `@Where`/filters | **MISSING** |
| Subscription branch-level, org/branch match, concurrent-safe | Table + 3 FKs exist; no org/branch match constraint, no unique active-per-branch, no locking | **PARTIAL** |
| Passwords hashes only | `user_credentials.password_hash`, portal `password_hash`, `refresh_tokens.token_hash`, portal `token_hash` columns; only hash fields exist | **DONE (schema)** — workflows absent |
| `user_roles.branch_id` nullable + conditional branch-role rule NOT invented | Column nullable (spec YES/NO honored); enforcement mechanism explicitly left undecided (D-02 qualification) | **CORRECT — no invented enforcement** ✅ |
| RBAC / user_roles / user_branches / user_departments separate | Four distinct tables; role vs branch vs department access documented as separate concepts | **DONE (schema)** — no RBAC runtime mapping to JWT |
| Appointment booking concurrency-safe | No lock/version/exclusion constraint; no booking service | **MISSING** |
| Number allocation ≠ MAX(number)+1 | `numbering_sequences` table exists; no allocation service/code exists at all | **MISSING (no code); design rule recorded** |
| Bed assignment no conflicting active assignments | No partial-unique/exclusion constraint; no service | **MISSING** |
| Finalized clinical notes/reports retain history | `clinical_notes.version_number`, report `amended_at` fields exist; no enforcement/history tables | **PARTIAL** |
| Rejected lab samples remain in history | `lab_samples.rejected_at/rejection_reason`; recollection-not-invented (new-row workflow pending) | **PARTIAL** |
| DICOM binaries not in PostgreSQL | `dicom_instances.storage_reference` only; no bytea column anywhere | **DONE** ✅ |
| Patient billing family | 12 tables present (charges, bills, items, discounts, tax, adjustments, methods, payments, txns, refund methods, refunds, receipts) | **SCHEMA DONE** — no workflow/tests |
| SaaS billing family | 10 tables present (invoices, items, discounts, coupons, usages, tax, payments, txns, refunds, receipts) | **SCHEMA DONE** — no workflow/tests |
| MANDATORY billing/tax separation | Separate `patient_tax_records`/`saas_tax_records`, separate packages, separate workflows not merged | **DONE (schema)** — keep separation in all future work; no shared tax code |
| Document binaries external; versions keep history | `documents` metadata + `document_versions` with `uq(document_id,version_number)`; no blob | **DONE (schema)** |
| Audit append-only; no credentials in snapshots | No append-only enforcement; no audit writer exists yet (so nothing can leak credentials today) | **PARTIAL** |

---

## C. Missing Work Register

Unique ID, affected table/module, requirement, evidence, gap, corrective action, dependencies, owner-decision required, priority.

| ID | Table / module | Requirement (source) | Existing evidence | Missing / incorrect | Corrective action | Dependencies | Owner decision? | Priority |
|---|---|---|---|---|---|---|---|---|
| MW-01 | All 103 (all unmarked cols) | Field-level nullability | D-02 Stage 1 only maps YES/NO tables (01–18, 22) + Table 19 | 1,104-col catalog: remaining columns nullable by conservative default, UNRESOLVED | Approve per-domain; add V9 `ALTER ... SET/DROP NOT NULL` after backfill analysis | D-03, D-06, D-10 | Yes | P0 |
| MW-02 | 25 tenant-pair tables | §118 + Table 07 org/branch match | Independent FKs only | Cross-org branch pairing possible (e.g., subscriptions, departments, bills, documents, audit) | Approve affected list + composite `(org,branch)→branches(org,id)` FKs + indexes | D-03, D-05, D-07 | Yes | P0 |
| MW-03 | _auth layer_ (users, user_credentials, refresh_tokens, roles, permissions, role_permissions, user_roles, user_branches, user_departments) | Identity/RBAC contract (Backend/Security specs) | Entities/tables only | No login/refresh/logout, no RBAC→JWT authorities, no lockout, email uniqueness policy open | Approve contract; build auth services; map roles/permissions to authorities; tenant-limit lookups | D-05, D-09, D-10, D-11 | Yes | P0 |
| MW-04 | subscriptions (07) | One ACTIVE/TRIAL per branch; concurrent-safe | 3 FKs only | No unique partial constraint; no service | Approve predicate (status set, overlap/null dates); enforce via partial unique/exclusion + service | D-05, D-06, D-12 | Yes | P1 |
| MW-05 | appointments (33) | Concurrency-safe booking (Table 33) | No constraint/service | Double-booking risk | Approve overlap predicate; DB exclusion/unique + transactional allocation; integration test | D-06, D-07, D-12 | Yes | P0 |
| MW-06 | numbering_sequences (36) | No MAX+1; atomic allocation | Table exists; zero allocation code | No implementation | Approve sequence predicates/reset policy; implement atomic `UPDATE ... RETURNING`/`SELECT FOR UPDATE` path | D-08, D-12 | Yes | P1 |
| MW-07 | bed_assignments (50) | At most one active per admission & per bed | Table only | No constraint | Approve active-state predicate; partial unique index/exclusion; discharge releases bed | D-04, D-06, D-12 | Yes | P1 |
| MW-08 | clinical_notes (38), lab/radiology reports (58/60/67) | Finalized records retain history | version/amended fields | No history enforcement | Approve amendment model; versioned history + audit entries | D-06, D-11 | Yes | P1 |
| MW-09 | saas_coupon_usages (87) | Coupon limits concurrency-safe (Table 87) | Table only | Over-redemption risk | Approve usage-count predicate; locking/unique + service; test | D-05, D-12 | Yes | P1 |
| MW-10 | patient_payments/refunds/transactions (78/79/81), saas_* (89/90/91) | Payment/refund state concurrency; refund ≤ refundable | Tables only | No workflow/constraints | Approve state graph + refundable calc; DB checks + idempotency keys; tests | D-06, D-12 | Yes | P1 |
| MW-11 | Billing workflows (patient 71–82, SaaS 83–92) | Full billing/tax/payment/refund workflows **separate** | Schema only | No services/APIs/tests | Implement separate modules; separation tests proving no cross-domain sharing | D-02, D-06, D-12 | Yes | P1 |
| MW-12 | Existing 11 FKs | Delete/update actions (D-04) | RESTRICT/RESTRICT/NOT DEFERRABLE | Only Batch 1/2 approved | Approve actions for the other 6 FKs (subscriptions, user_credentials, patients) | D-03 | Yes | P1 |
| MW-13 | role_permissions, user_roles, user_branches, user_departments, refresh_tokens, lab/radiology docs, etc. | Explicit FK completeness (D-03) | Only 11 FKs | Relationship-map candidates unimplemented | Approve FK inventory; add approved FKs + covering indexes | D-04, D-07 | Yes | P1 |
| MW-14 | audit_logs (102) | Append-only (§102/§121); no credential snapshots | Plain table+repo | No enforcement | Approve append-only mechanism + redaction allowlist; restricted role/trigger or separate store; test | D-11, D-13 | Yes | P0 |
| MW-15 | All tables | Index matrix (§116) | 0 business indexes | FK/tenant/date/search queries unscoped | Approve index matrix from real queries + FK coverage; add V10 indexes | D-03, D-05, D-10, workload | Yes | P2 |
| MW-16 | All status columns | Check constraints/status values (D-06) | 0 CHECK | Status strings unvalidated | Approve allowed values/state graphs; add CHECKs for stable enums | D-12 | Yes | P2 |
| MW-17 | Persistent DB deployment (all) | Migration history + V8 readiness | Disposable PG only | No target inspection | Run `Database-V8-Deployment-Preflight.md` per target; resolve NULL `legal_name`; owner signs off | env owners | No (operational) | P1 |
| MW-18 | All timestamps/defaults | Ownership (D-08/D-09) | Tables 01–06 approved app-owned | Outside 01–06 unresolved | Approve per-domain timestamp/default ownership | domain owners | Yes | P2 |
| MW-19 | documents/audit polymorphic refs (100/102, 44/60/67/82/92) | D-13 polymorphic ownership | entity_type/entity_id pairs | No registry/validation | Approve entity-type registry + resolved-owner authorization; orphan checks | D-11 | Yes | P2 |
| MW-20 | DICOM/PACS (68–70) | PACS integration, metadata only | Metadata tables | No PACS config/integration/testing | Approve PACS integration contract; external test service | env | Yes | P2 |

**P0 rationale:** MW-01/02/03/05/14 are P0 because they are correctness, security, or data-integrity gaps: unapproved nullability and missing tenant-pair enforcement permit invalid/cross-tenant records; missing identity/RBAC/method-security mapping and append-only audit allow unauthorized or unaudited access; race-unsafe appointment booking permits double-booking. Everything downstream (APIs, billing, clinical flows, tests) depends on these.

---

## D. Flyway Migration Plan (proposals only — NOT created, NOT executed)

The following are proposed migration sequences for the missing/incorrect objects once the owning decisions (Sections C/F) are approved. Numbers are placeholders; the project must keep the `V{n}__name.sql` convention and never edit an applied migration.

| Proposed migration | Objects affected | Dependencies | Conflicts / risks | Rollback / forward recovery |
|---|---|---|---|---|
| `V9__approved_nullability.sql` | Unmarked columns across 103 tables; `ALTER COLUMN SET/DROP NOT NULL` after backfill | MW-01 approvals; existing rows must satisfy new NOT NULL | Fails if historical rows violate; requires backfill values approved by owners (do NOT invent like `legal_name`) | Forward-fix only. Preflight NULL counts first; document per-column datasets |
| `V10__tenant_pair_fks.sql` | ~25 org+branch tables: `(organization_id,branch_id) → branches(organization_id,id)` composite FKs + covering indexes | MW-02, D-03/D-05; must drop/rework any conflicting submitted data first | Requires `UNIQUE(organization_id, id)` on branches (already PK id; add `UNIQUE(organization_id,id)`); rejects historical mispaired rows | Pre-flight integrity query `WHERE branch.org_id <> record.org_id`; fix data with owner approval before V10 |
| `V11__additional_approved_fks.sql` | D-03-approved FK targets (roles, user_roles, refresh_tokens, bill items, lab/radiology, documents/versions, etc.) | MW-13; optionality per column | Existing orphaned rows block FK; action policy (RESTRICT default) approved first | Data-cleanup scripts per orphan case before applying |
| `V12__concurrency_and_checks.sql` | Partial unique/exclusion constraints: appointments overlap, one-active bed, one-active subscription, coupon usage; payment/refund check constraints | MW-05/06/07/09/10, D-06/D-12 | Exclusion/partial-unique need approved predicates; CHECKs need stable enum lists | Constraint-addition is forward; test against disposable PG first. Non-trivial partial unique drop/re-add documented |
| `V13__indexes.sql` | D-07-approved index matrix (FK coverage + tenant + search/status/date) | MW-15; real query inventory | Write-amplification; no query base today | `CREATE INDEX CONCURRENTLY` where feasible; README notes |
| `V14__audit_append_only.sql` | `audit_logs` permissions/role/trigger (or separate append-only store) | MW-14, D-11 | DB-role design affects app connection user | Toggle-tested; revocation of `UPDATE/DELETE` on role |

**Existing migration conflicts:** none found — V1–V8 form a clean applied sequence on disposable PG. V8 modifies V4/V5 objects (accepts `hospital_settings`, drops `doctor_profiles` unique) using forward fixes to preserve earlier checksums; this pattern is fine going forward. **Data migration risks:** any later NOT NULL/FK/unique admission can fail on existing data; every proposed migration must be preceded by read-only preflight queries and owner-signed data remediation. **Backup/restore:** no persistent backup/restore drill exists in the repo; treat as release gating, not a migration step.

---

## E. Entity and Backend Plan (distinguishing database work from backend work)

**Database work (migrations, constraints, indexes):** Sections C–D items (nullability, FK inventory/actions, tenant-pair FKs, checks, concurrency constraints, indexes, defaults/timestamp ownership, audit append-only).

**Backend work (entities/repositories/services/controllers):**
1. **Entities/repositories:** all 103 mapped; no missing entity or mapping drift found (Hibernate `validate` previously passed all). No database work needed for name coverage. Optional: convert scalar UUID columns to typed associations only where a workflow requires graph navigation — currently `@ManyToOne` exists on just 4 entities and the rest use scalar UUID fields; this design is acceptable and must not silently change.
2. **Missing backend layers:** login/refresh/revocation + password change; RBAC authority mapping from `user_roles`/`roles`/`permissions`/`role_permissions`/`user_branches`/`user_departments` to tokens and `@PreAuthorize`; a trusted tenant/branch context (never from client input); tenant-scoped repository queries; numbering-allocation service (atomic); appointment/OPD booking; schedule/leave availability; bed assignment/discharge; lab/radiology report lifecycle; patient billing and SaaS billing services (separate); notification delivery; document store integration; audit writer with redaction; patient portal identity.
3. **Transaction boundaries:** define per workflow; do not assume default isolation for race-sensitive invariants (use locks/compare-and-set/unique/exclusion per D-12 after predicate approval).
4. **Validation:** DTO bean-validation present (`GenderMaster`/`BloodGroupMaster`); extend per approved D-02 nullability and status values.
5. **Tenant isolation:** implement service-level checks now; DB composite FKs (Section D) are the compensating control — both required per D-10.
6. **Concurrency:** no `@Version`/locking exists anywhere; add after predicates approved (see MW-05…MW-10).
7. **Audit:** audit accumulation is currently absent; implement append-only audit service writing only allowlisted, redacted snapshots (D-11).
8. **Integration/regression tests:** `DatabaseFoundationIntegrationTests` (catalog) + master unit tests exist (53 pass, 3 Docker-skips). Required but missing: per-module repository behavior tests, workout/stage-machine tests, negative security tests (cross-tenant access must fail), concurrency tests, and billing-separation tests. Database work and backend work are distinct: DB topology changes flow through Flyway; backend behavior changes flow through services/tests.

---

## F. Prioritized Implementation Queue

Acceptance criterion for every task is: approved decision recorded → migration applied on disposable PG with catalog preflight → code + tests passing → (for prod) target owner preflight.

### P0 — Blocking correctness, security, data-integrity
1. **P0-1 — Owner decisions D-02/D-10/D-03/D-04/D-05/D-06/D-08/D-09/D-11/D-12/D-13 + identity/RBAC contract (MW-01/02/03/14).** Deps: none. AC: decision register updated with approved scopes.
2. **P0-2 — Tenant-pair enforcement (MW-02) → V10 + service-level tenant checks + cross-tenant negative tests.** Deps: P0-1. AC: mispaired org/branch insert rejected; cross-tenant read returns 403/empty.
3. **P0-3 — Identity/RBAC/auth (MW-03): login, refresh rotation, RBAC→JWT authorities, lockout, tenant-limited lookup; tests.** Deps: P0-1. AC: auth flow tests incl. lockout, revocation, cross-tenant prevention.
4. **P0-4 — Appointment booking concurrency (MW-05 → V12 predicate + service + concurrent test).** Deps: P0-1. AC: parallel duplicate booking yields exactly one success.
5. **P0-5 — Audit append-only + redaction (MW-14 → V14 + audit service + tests).** Deps: P0-1. AC: no UPDATE/DELETE path; no raw credentials in snapshots.

### P1 — Core database and business workflow
6. **P1-1 — P1 decisions (subscription unique, bed active, numbering, coupon, payment/refund, FK actions, checks) + field-level nullability → V9/V11/V12.** Deps: P0-1.
7. **P1-2 — Subscription service (provision/renew/entitle, one-active-per-branch, org/branch match, push state policy) + tests.** Deps: P0-1, P1-1.
8. **P1-3 — Numbering service (atomic allocation via sequences table) + tests (no MAX+1).** Deps: P1-1.
9. **P1-4 — Bed/discharge workflow + tests.** Deps: P1-1.
10. **P1-5 — Patient billing module (charges→bill→items, discounts approval, tax, payment, refund ≤ refundable, receipts) — separate.** Deps: P0-1, P1-1.
11. **P1-6 — SaaS billing module (invoices, coupons concurrency, payments, refunds, receipts) — separate; separation regression tests.** Deps: P0-1, P1-1, subscription.
12. **P1-7 — Persistent DB V8 deployment per target (preflight, NULL `legal_name` resolution) + backup/restore drill.** Deps: environment owners.

### P2 — Supporting features, indexes, operational
13. **P2-1 — Index matrix (D-07) → V13** (deps: real query inventory; P0-1).
14. **P2-2 — Status/CHECK constraints V12 batch 2** (deps: D-06 approvals).
15. **P2-3 — DICOM/PACS integration + metadata service** (deps: env config).
16. **P2-4 — Narrow remaining maintenance APIs (roles/permissions seeds, departments, settings) with tenant scoping.** 

### P3 — Non-blocking enhancements
17. **P3-1 — Document object-storage integration + versioning service.**
18. **P3-2 — Notification delivery engine with retries.**
19. **P3-3 — Performance, load, and backup/restore-recovery test suites (Document 08).**
20. **P3-4 — Operational observability for numbering sequence, coupon usage, payment idempotency.**

---

## G. Final Readiness Decision

**`BLOCKED_BY_OWNER_DECISIONS`**

Evidence:
- The migration/entity skeleton is verified: 103/103 tables, 1,104 columns, PKs, Hibernate mapping validated previously on disposable PG14.24; the 53-test suite passes (3 DB-catalog tests skipped this session only because Docker is down; they pass in prior recorded runs).
- However, full 15-point coverage is 0/103. The schema is not the approved production contract: field-level nullability, FK inventory/actions, tenant-pair enforcement, checks, indexes, defaults, timestamp ownership, concurrency invariants, audit append-only, and identity/RBAC contracts all await owner decisions (D-02…D-13 + P0 packet). Implementing further without those approvals would silently convert conservative defaults into de-facto policy — explicitly forbidden.
- Persistent DB deployment is additionally unverified for every target.

Stop state reached: report delivered; no implementation authorized. Await owner approval before any migration, schema, source, or test change.

---

## H. Acceptance-criteria check

1. All 103 canonical tables accounted for — **yes** (Section B).
2. Every status has supporting evidence or a stated limitation — **yes** (evidence table + limitations in Section 0).
3. Missing/blocked work explicitly listed — **yes** (Section C).
4. Billing/tax separation preserved — **yes** (`patient_tax_records` ≠ `saas_tax_records`, separate packages; no shared workflow recommended).
5. Approved decisions not silently overridden — **yes** (D-01/D-01A/D-02 Stage 1 + Table 19 + Batch 1/2 respected; `gender_masters.code` and `doctor_profiles.user_id` uniqueness left unenforced as approved; `user_roles.branch_id` stays nullable with no invented enforcement).
6. Migration/backend queues identify dependencies — **yes** (Sections D–F).
7. No unauthorized file/Git/DB changes — **yes** (read-only; only this work sheet added as the deliverable).
8. Report states exactly what is verified vs pending vs owner-required — **yes**.