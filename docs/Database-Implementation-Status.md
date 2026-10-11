# Database Implementation Status

Updated: 2026-10-10

## Implemented

- Flyway V2–V7 create the **103 canonical business tables** from Document 02; forward migration V8 applies the approved `hospital_settings.legal_name NOT NULL` rule and removes the unsupported `doctor_profiles.user_id` unique constraint. V1 remains the infrastructure baseline.
- The DDL includes all listed columns and SQL types, primary keys, source-marked `Required: YES/NO` nullability, and explicitly listed foreign keys. Uniqueness implemented from table text remains subject to D-05 approval boundaries; only the Batch 1/2 uniqueness decisions are explicitly approved, and unresolved scopes are not test expectations.
- UUIDs remain application-assigned with no database ID defaults. The new JPA entities assign UUIDv4 IDs before insert.
- Java entity and Spring Data repository mappings now exist for all 103 tables.
- `DatabaseFoundationIntegrationTests` verifies all eight migrations against disposable PostgreSQL, the exact 103-table and 1,104-column catalog, explicit nullability markers and approved overrides, all primary keys and 11 explicit FK targets, approved uniqueness, and relevant defaults/checks/indexes.
- `DoctorSchedule` maps `day_of_week` to `Short`/SQL `SMALLINT` and `start_time`/`end_time` to `LocalTime`/SQL `TIME`. `PlanFeature.limits_json` uses the JSONB JDBC mapping.
- The `ObjectMapper` required by `RequestIdFilter` is explicitly configured; application-context and request-filter tests pass.
- `backend/README.md` describes the current migration set and the remaining schema decision boundaries.

## Conservative mappings for unspecified details

- Document 02 does not mark nullability for Tables 19–21 and 23–103. Columns without a source `Required` marker are nullable in the initial DDL; the approved field-level `hospital_settings` nullability is applied separately. These defaults preserve the distinction between source requirements and implementation assumptions.
- Physical foreign keys are limited to column-level references explicitly listed in table definitions. Conceptual relationships in the relationship maps are not guessed as additional database constraints.
- No `CHECK` constraints, business indexes, database-generated timestamps, or extra defaults were inferred where the specification or approved decisions do not define them.

## Remaining design decisions

The table structure is present, but schema semantics still need review before treating it as a final production contract:

- Resolve field-level nullability for every source-unspecified column.
- Review and approve additional foreign-key targets, delete/update behavior, and tenant-consistency enforcement from the relationship maps.
- Decide domain check constraints, conditional rules, operational indexes, and defaults where needed.
- PostgreSQL 14.24 migration execution and complete catalog checks were verified on an isolated disposable Testcontainers database. The persistent `localhost:5432/hms_saas` database was not accessed.
- Before deploying V8 to a database with existing records, identify and resolve any NULL `hospital_settings.legal_name` values using approved values; V8 fails rather than inventing data.
- Continue reviewing the unresolved D-02–D-13 decisions listed above. The test suite intentionally does not assert nullability for unmarked columns or treat unresolved relationship/uniqueness policies as approved.

This status records implementation coverage. It does not amend Document 02 or convert unresolved design proposals into approved policy.

## Next-phase references

- `docs/Database-V8-Deployment-Preflight.md` records environment-specific preflight steps. Deployment history for persistent targets remains unverified; disposable Testcontainers success is not deployment approval.
- `docs/Database-and-Backend-Decision-Package.md` consolidates unresolved database and backend decisions for owner review.
- `docs/Next-Phase-Worklog.md` records the backend error/security foundation changes and the exact latest test results. Login/refresh workflows, complete RBAC mapping, and organization/branch APIs remain pending their contract decisions.
