# Decision Closure, Deployment Preflight and Backend Worklog

Updated: 2026-10-10

## Scope and source review

Reviewed the current database implementation status, correction/test-hardening worklog, database decision register, Backend Specification, Security/RBAC material, V1–V8 migration sources, Flyway configuration, and existing backend packages/tests. The authoritative database specification and existing approval records were not edited.

## Track A — V8 deployment preflight

- V1 is the foundation migration. V2–V7 create the 103 canonical application tables (3 + 3 + 14 + 24 + 26 + 33 table definitions). V8 is a forward-fix migration and creates no tables.
- V8 sets `hospital_settings.legal_name` to `NOT NULL` and drops `uq_doctor_profiles_user_id`. It preserves V4/V5 migration checksums. If any `hospital_settings.legal_name` value is NULL, PostgreSQL will reject the constraint change; operators must resolve the affected data under the data owner's direction. This work did not invent or apply legal names.
- `application.yml` enables Flyway globally, and the default profile is `dev`. Starting the application with persistent environment credentials can apply migrations. No persistent application instance was started as part of this work.
- No deployment Flyway history or environment ledger was found in the repository. The V1–V8 record below is from disposable Testcontainers only; V4–V7 deployment state remains unknown for every actual environment until independently inspected there.
- `docs/Database-V8-Deployment-Preflight.md` contains target-by-target readiness checks and read-only SQL, including a NULL count for `hospital_settings.legal_name`, Flyway history review, and post-migration checks. Each dev/shared, staging, and production target remains **Unknown / not ready to migrate** until its owner completes that checklist.

Latest full test report confirms Testcontainers used `jdbc:postgresql://localhost:53547/hms_test` (PostgreSQL 14.24) and Flyway validated and applied all 8 migrations through V8. This disposable result does not establish deployment readiness.

## Track B — Consolidated decisions

Created `docs/Database-and-Backend-Decision-Package.md` as one consolidated owner-review package. It records source evidence, impact/dependencies, recommended options, alternatives, and the required owner for each issue. Recommendations remain pending and are not approvals. It covers unmarked-field nullability, D-05 uniqueness scopes, FK actions, tenant/branch consistency, defaults/timestamp ownership, checks/indexes, lifecycle/retention/concurrency, polymorphic document/audit ownership, authentication/RBAC contracts, and organization/branch APIs. It explicitly keeps patient/hospital billing separate from company-to-hospital SaaS billing, including tax/workflow ownership.

## Track C — Backend work completed

- Added a shared API error response writer and connected request-ID validation and security failures to the common envelope.
- Added consistent 400 validation and malformed-body responses, 401 authentication and 403 authorization responses, with request IDs. Validation response tests confirm rejected input is not echoed.
- Enabled method security and provided a BCrypt password encoder at strength 12. Added tests for salted adaptive hashing and match/reject behavior.
- Added application regression coverage for validation, request-ID propagation, 401/403 envelopes, plus the encoder test.
- Updated the backend README with the V1–V8 migration state and preflight link.
- Authentication/login and refresh-token endpoints, full RBAC authority mapping, and organization/branch APIs remain unimplemented. The missing contracts include unresolved email uniqueness/normalization, token lifetime/rotation/reuse policy, account lockout/status semantics, permission freshness/scope claims, and tenant/branch enforcement. The decision package records these blockers; no new business rules were invented.

## Verification executed

Commands run from `backend`:

| Command | Result |
| --- | --- |
| `mvn -o "-Dtest=HmsSaasApplicationTests,PasswordEncoderConfigurationTest" test` | 18 tests passed; 0 failures/errors/skips. |
| `mvn -o test` | Final Surefire reports: 30 tests passed; 0 failures/errors/skips (17 application, 4 JWT access-token, 4 JWT key configuration, 2 database foundation, 2 doctor schedule mapping, 1 password encoder). |

The complete suite includes Java compilation and database-independent security/JWT tests.

Database integration tests ran on the disposable Testcontainers endpoint above, asserted the complete canonical table set and schema catalog, and recorded successful V1–V8 execution. No test used `localhost:5432/hms_saas`.

## Files changed in this phase

- Added `docs/Database-V8-Deployment-Preflight.md`.
- Added `docs/Database-and-Backend-Decision-Package.md`.
- Added this worklog.
- Updated `backend/README.md`.
- Updated `backend/src/main/java/com/hms/common/response/ApiErrorResponse.java`.
- Added `backend/src/main/java/com/hms/common/response/ApiErrorResponseWriter.java`.
- Updated `backend/src/main/java/com/hms/common/web/RequestIdFilter.java`.
- Updated `backend/src/main/java/com/hms/common/config/SecurityFoundationConfig.java`.
- Updated `backend/src/main/java/com/hms/common/exception/GlobalExceptionHandler.java`.
- Updated `backend/src/test/java/com/hms/HmsSaasApplicationTests.java`.
- Added `backend/src/test/java/com/hms/common/config/PasswordEncoderConfigurationTest.java`.

No migration, authoritative specification, decision record, Docker configuration, or Maven lock file was changed. No persistent database was accessed, migrated, reset, truncated, dropped, or modified.

## Remaining work and next milestone

1. Environment owners run the preflight independently for each target and document V4–V7 history plus `legal_name` NULL count; schedule V8 only through the approved deployment procedure.
2. Owners close the consolidated decision package, beginning with requiredness/uniqueness/FK and tenant-scope decisions that constrain API contracts.
3. Define and approve authentication, refresh-token, and RBAC contracts, then implement and test login/refresh/revocation flows.
4. Define explicit organization/branch API and authorization requirements, then implement service/controller tests.
5. Continue mapping and catalog regression coverage against approved source rules; do not label the backend complete based on table counts.
