# Database Correction and Test Hardening Work Log

Updated: 2026-10-10

## Baseline and decisions

- Used the latest 103-table audit report as the baseline; did not repeat its full entity/repository inventory.
- Decision Register D-02 explicitly approves `hospital_settings.legal_name NOT NULL`.
- Decision Register D-05 keeps `gender_masters.code` and `doctor_profiles.user_id` uniqueness unresolved because their source wording is not an approved exact scope. No gender unique constraint was added; the existing doctor-profile constraint is removed by a forward migration.
- Existing migration files V1–V7 were not edited. Historical test output showed an earlier disposable run of V1–V2, but there is no complete deployment ledger for V4–V7. V8 therefore performs the corrections without rewriting historical migration checksums.

## Corrections

- `DoctorSchedule.dayOfWeek` now uses `Short`; `startTime` and `endTime` use `LocalTime`.
- `HospitalSetting.legalName` is marked non-null in JPA and corrected in V8.
- V8 drops `uq_doctor_profiles_user_id`; it does not add `gender_masters.code` uniqueness.
- `PlanFeature.limits_json` now uses Hibernate's JSON JDBC type mapping. PostgreSQL integration execution had shown that the previous String mapping attempted to bind a VARCHAR to JSONB.
- Added an explicit Jackson 2 `ObjectMapper` bean. `HmsSaasApplicationTests` previously failed because `RequestIdFilter` required a mapper bean that the test-profile context did not create. Boot 4's Jackson auto-configuration is for Jackson 3 (`tools.jackson...`), while this filter uses Jackson 2 (`com.fasterxml.jackson...`); the explicit bean resolves that component/configuration mismatch and the app tests now pass.

## Test coverage and actual outcomes

`DatabaseFoundationIntegrationTests` now parses the authoritative Document 02 directly and reads the 103-table/1,104-column expectation set plus source nullability markers. It preserves unspecified nullability as unasserted and applies the separately approved Table 19 override. It checks the exact canonical application table and column sets, SQL types and sizes/precision, all primary keys, all 11 explicit FK targets, approved Batch 1/2 unique constraints, absence of the two unresolved uniqueness constraints, and approved ID/default rules. It also checks that no concrete checks or standalone indexes absent from the approved source inventory were added across the 103 application tables. Flyway's history table is excluded from application-table and PK comparisons. Batch 2 timestamp lifecycle behavior remains covered by the existing persistence test.

Expectations remain divided into three evidence levels: **verified source requirements** (table/column/type inventory, explicit Required markers, PKs and explicit FK targets); **approved implementation rules** (Table 19 override, D-01 UUID PK/no-ID-default policy, approved Batch 1/2 uniques/defaults, and Batch 2 timestamp ownership); and **pending decisions** (source-unmarked nullability is not asserted, and unresolved uniqueness/FK actions/tenant rules/checks/defaults/indexes are not promoted to requirements).

Commands executed from `backend`:

- `mvn -o -DskipTests compile` — **BUILD SUCCESS**; 253 source files compiled.
- `mvn -o "-Dtest=DoctorScheduleMappingTest,HmsSaasApplicationTests,JwtKeyConfigurationTest,JwtAccessTokenServiceTest" test` — **24 passed, 0 failures, 0 errors**.
- `mvn -o "-Dtest=DatabaseFoundationIntegrationTests" test` — final run **2 passed, 0 failures, 0 errors**.
- `mvn -o test` — final run **26 passed, 0 failures, 0 errors, 0 skipped**.

Testcontainers connected through the configured `docker_engine` named pipe and applied V1–V8 to a disposable PostgreSQL 14.24 `hms_test` database. The catalog assertions passed. This test used dynamically mapped localhost ports; it did not use port 5432.

## Deployment and unresolved work

- No production/deployment Flyway ledger was available. V1–V7 remain unchanged; V8 is the forward correction.
- Before deploying V8 to a database with existing data, check for NULL `hospital_settings.legal_name` values and resolve them with approved business values. The migration deliberately fails rather than inventing values. Also verify whether `uq_doctor_profiles_user_id` exists if a database has diverged from the checked V5 migration.
- Unresolved decisions remain for `gender_masters.code` uniqueness, nullability of unmarked fields, the broader D-03/D-04 FK inventory/actions, tenant/branch consistency, conditional uniqueness, checks/defaults, extra indexes, and audit/retention rules.
- Patient/Hospital Billing and Company-to-Hospital SaaS Billing remain separate; no billing schema or tax workflow was merged or changed.

## Files changed in this phase

- `backend/src/main/java/com/hms/doctor/DoctorSchedule.java`
- `backend/src/main/java/com/hms/organization/HospitalSetting.java`
- `backend/src/main/java/com/hms/subscription/PlanFeature.java`
- `backend/src/main/java/com/hms/common/config/JacksonConfiguration.java` (new)
- `backend/src/main/resources/db/migration/V8__apply_approved_schema_corrections.sql` (new)
- `backend/src/test/java/com/hms/DatabaseFoundationIntegrationTests.java`
- `backend/src/test/java/com/hms/HmsSaasApplicationTests.java`
- `backend/src/test/java/com/hms/doctor/DoctorScheduleMappingTest.java` (new)
- `docs/Database-Implementation-Status.md`
- `docs/Database-Correction-Test-Hardening-Worklog.md` (new)

The authoritative database specification and decision register were not edited. The persistent `localhost:5432/hms_saas` database was not connected to or modified. Maven lock files, Windows permissions, and Docker settings were not changed.
