# V8 Deployment Preflight

Updated: 2026-10-10

## Status and scope

V1–V8 were previously verified against a disposable PostgreSQL 14.24 Testcontainers database. That confirms the migration sequence works on an empty database. It does **not** establish whether V4–V7 have been applied in any shared, staging, production, or developer database, nor does it establish production readiness.

No target-environment Flyway history or deployment ledger is available in this repository. The only history evidence is local disposable-test output. Treat dev, staging, production, and any shared environment as unknown until its owner runs the checks below against the intended target. Do not point checks at `localhost:5432/hms_saas` from this audit.

Current application config enables Flyway in `application.yml` for all profiles. Starting the application with `dev`, `staging`, or `prod` can therefore apply pending migrations automatically. Do not start an app instance against a persistent target as a preflight step. A release must gate application startup behind an operator-reviewed migration preflight and a controlled migration window.

## Migration inventory

| Version | Script | Purpose |
| --- | --- | --- |
| V1 | `V1__database_foundation.sql` | Infrastructure baseline (`SELECT 1`) |
| V2 | `V2__batch_1_company_organization_branch.sql` | Companies, organizations, branches; approved Batch 1 PK/FK/unique rules |
| V3 | `V3__batch_2_plan_feature_catalog.sql` | Plans, features, plan features; approved Batch 2 rules |
| V4 | `V4__batch_3_tables_7_20.sql` | Canonical tables 7–20 |
| V5 | `V5__batch_4_tables_21_44.sql` | Canonical tables 21–44; includes the prior `doctor_profiles.user_id` unique constraint |
| V6 | `V6__batch_5_tables_45_70.sql` | Canonical tables 45–70 |
| V7 | `V7__batch_6_tables_71_103.sql` | Canonical tables 71–103 and explicit patient master FKs |
| V8 | `V8__apply_approved_schema_corrections.sql` | Sets `hospital_settings.legal_name` NOT NULL and drops `uq_doctor_profiles_user_id` |

V1–V7 were not rewritten. V8 assumes V4 and V5 created `hospital_settings` and the named doctor-profile constraint. It will fail if required tables/constraint are absent or if `legal_name` contains NULL. It does not invent or backfill legal names.

## Checklist — complete separately for each target

Run this checklist separately for the named dev, staging, production, and any other shared target. Record the environment label, endpoint identity (host/database/schema only; never record credentials), operator, timestamp, and evidence location.

1. **Confirm target identity.** Resolve the deployment secret/URL in the target environment and verify host, database, and schema with the database owner. Stop if it resolves to an unintended host, local port 5432, or `hms_saas` database. Do not print credentials or full secret-bearing URLs into logs.
2. **Freeze deployment actions.** Do not start the application as a migration probe. Identify the release mechanism that would execute Flyway; ensure only the explicitly scheduled migration step can reach the target during the window.
3. **Check Flyway history read-only.** Confirm V1–V7 status and success from the target's own `flyway_schema_history`, including checksum validation. Do not infer history from another environment, the source files, or the disposable-test report. Stop on missing/failed/out-of-order history or checksum mismatch; do not run Flyway `repair`, baseline, clean, or application startup to “fix” it.
4. **Check V8 preconditions read-only.** Confirm `public.hospital_settings` and `public.doctor_profiles` exist, `hospital_settings.legal_name` is currently nullable or determine V8 has already completed, and the exact `uq_doctor_profiles_user_id` constraint exists if V8 is pending.
5. **Count incompatible data.** Run the NULL-count query below. If the count is nonzero, stop. The data owner must determine the correct legal names through an approved process before a separately planned data correction. Never use an invented placeholder or copy another field automatically.
6. **Assess the unique-constraint removal.** Review any application behavior that assumes one doctor profile per user. D-05 leaves that scope unresolved; dropping the database constraint does not approve duplicates or settle domain behavior.
7. **Verify recovery.** Confirm a recent target-appropriate backup and a tested restore/recovery procedure with the database owner. Record the rollback/recovery plan and expected downtime.
8. **Review and approve release.** A deployment owner and database owner review the environment-specific history, counts, checksum validation, backup, and release plan before applying V8. This document authorizes no migration execution.
9. **After the separately authorized release.** Have the operator verify V8 is recorded successful, `legal_name` is NOT NULL, the old doctor-profile unique constraint is absent, Flyway validation succeeds, and application health checks pass. Record the evidence per environment.

## Read-only SQL for the target operator

Use the target's approved secure SQL client and a read-only account. First verify schema/history existence; do not issue the later queries if their relations are absent.

```sql
SELECT current_database() AS database_name,
       current_schema() AS current_schema,
       inet_server_addr() AS server_address,
       inet_server_port() AS server_port;

SELECT to_regclass('public.flyway_schema_history') AS flyway_history_table,
       to_regclass('public.hospital_settings') AS hospital_settings_table,
       to_regclass('public.doctor_profiles') AS doctor_profiles_table;
```

If the history table exists, inspect its migration records without changing them:

```sql
SELECT installed_rank, version, description, type, script, checksum,
       installed_on, success
FROM public.flyway_schema_history
WHERE version IN ('1', '2', '3', '4', '5', '6', '7', '8')
ORDER BY installed_rank;
```

If the application tables exist and V8 is pending, count rows and NULL names without selecting personal/business values:

```sql
SELECT count(*) AS row_count,
       count(*) FILTER (WHERE legal_name IS NULL) AS null_legal_name_count
FROM public.hospital_settings;

SELECT table_name, column_name, is_nullable, data_type
FROM information_schema.columns
WHERE table_schema = 'public'
  AND (table_name, column_name) IN
      (('hospital_settings', 'legal_name'), ('doctor_profiles', 'user_id'))
ORDER BY table_name, column_name;

SELECT constraint_name, constraint_type
FROM information_schema.table_constraints
WHERE table_schema = 'public'
  AND table_name = 'doctor_profiles'
  AND constraint_name = 'uq_doctor_profiles_user_id';
```

For databases using a non-`public` schema, substitute the owner-confirmed schema consistently. If V8 is already recorded successful, do not treat “constraint absent” as a failed precondition; verify the resulting catalog instead.

## Environment record

| Target | Database owner | Flyway V1–V7 verified | V8 status | NULL legal-name count | Backup/recovery verified | Decision |
| --- | --- | --- | --- | ---: | --- | --- |
| Dev | Pending | Pending | Unknown | Pending | Pending | Not ready |
| Staging | Pending | Pending | Unknown | Pending | Pending | Not ready |
| Production | Pending | Pending | Unknown | Pending | Pending | Not ready |

Do not fill this table from disposable-test results. Update it only from evidence collected against the named target by its authorized operator.
