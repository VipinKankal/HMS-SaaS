# HMS PostgreSQL Integration Final Report

**Date:** 19 October 2026 (Asia/Kolkata)  
**Verdict:** **FAIL** — isolated PostgreSQL execution is working and all executable checks pass, but one required database-specification artifact is missing. Payment sandbox and browser E2E remain independently blocked.

## Isolation and connection evidence

The Windows `postgresql-x64-18` service was detected, but the installed PostgreSQL instance was not used. The supported test harness created a fresh temporary cluster under `backend/target/pg-test-<GUID>`, listening only at `127.0.0.1:55439`; it created only `hms_test` and supplied only:

```text
-Dhms.test.jdbc-url=jdbc:postgresql://127.0.0.1:55439/hms_test
```

The harness initializes the temporary cluster with the test-only `hms_test` role and deletes/stops it after Maven exits. No connection string, credential, migration, reset, or write was directed to `hms_saas`.

`databaseAvailable` evaluated true from this allowed localhost `/hms_test` URL. This changed the prior database-dependent skips into executed integration tests.

## Commands and results

| Command | Exit | Tests | Failures | Errors | Skipped | Evidence |
|---|---:|---:|---:|---:|---:|---|
| `./scripts/Test-Postgres.ps1 -LogName codex-final-postgres-full.log` | non-zero | 818 | 22 | 1 | 0 | `backend/target/codex-final-postgres-full.log` |
| `./scripts/Test-Postgres.ps1 -Tests 'HospitalAdminAuditScopeIntegrationTests,DatabaseFoundationIntegrationTests,Flow01Flow02EndToEndIntegrationTests,Flow03HospitalOwnerBackendIntegrationTests,HospitalAdminStaffManagementIntegrationTests' -LogName codex-postgres-fixed-focused.log` | non-zero | 30 | 0 | 1 | 0 | `backend/target/codex-postgres-fixed-focused.log` |
| `./scripts/Test-Postgres.ps1 -LogName codex-final-postgres-regression.log` | non-zero | **818** | **0** | **1** | **0** | `backend/target/codex-final-postgres-regression.log`; 148 Surefire XML reports |
| `./scripts/Test-Postgres.ps1 -Tests 'HospitalAdminAuditScopeIntegrationTests,DatabaseFoundationIntegrationTests,Flow01Flow02EndToEndIntegrationTests' -LogName codex-postgres-final-focused.log` | non-zero | **14** | **0** | **1** | **0** | `backend/target/codex-postgres-final-focused.log` |

The final full-suite totals were independently aggregated from all `backend/target/surefire-reports/TEST-*.xml`: **148 classes, 818 tests, 0 failures, 1 error, 0 skipped**.

## Focused verification

| Area | Result | PostgreSQL evidence |
|---|---|---|
| Audit search and branch isolation | PASS | `HospitalAdminAuditScopeIntegrationTests`: 4/4. |
| FLOW-01 / FLOW-02 integration | PASS | `Flow01Flow02EndToEndIntegrationTests`: 6/6. |
| Migration validation and health | BLOCKED/ERROR | `DatabaseFoundationIntegrationTests`: 3/4 pass; one error caused by absent schema-specification document. |
| FLOW-03 owner workflow | PASS | 6/6 in the 30-test focused run. |
| Hospital Admin staff lifecycle | PASS | 10/10 in the 30-test focused run. |

## Fixes verified

1. **`AuditLogRepository.searchScoped` PostgreSQL null types**: nullable UUID, timestamp, and action parameters are explicitly typed in JPQL. The real PostgreSQL test no longer raises `could not determine data type of parameter`.
2. **Flyway count drift**: migration expectation now counts the actual `V*__*.sql` files rather than asserting an obsolete fixed number; all applied migrations are still required to have `SUCCESS` state.
3. **FLOW-01/FLOW-02 unique slug fixtures**: each generated hospital name includes the generated company UUID prefix, preventing global organization-slug collisions across test methods.
4. **Related fixture recovery**: FLOW-03 and Hospital Admin staff tests use the same safe unique-hospital fixture strategy and pass on real PostgreSQL.

## Remaining failure

`DatabaseFoundationIntegrationTests.connectsRunsAllFlywayMigrationsAndReportsDatabaseHealth` errors only because the canonical 103-table database specification is absent. It searches for these repository artifacts:

```text
../docs/HMS_SaaS_backend_5_Documents/02-Database-Specification-103-Tables/Database-Specification-103-Tables.md
docs/HMS_SaaS_backend_5_Documents/02-Database-Specification-103-Tables/Database-Specification-103-Tables.md
../docs/02-Database-Specification-103-Tables/Database-Specification-103-Tables.md
docs/02-Database-Specification-103-Tables/Database-Specification-103-Tables.md
```

The error occurs after successful database connection and Flyway checks, before catalog comparison. The missing document was not fabricated; no assertion was weakened or skipped. Restoring the authoritative version-controlled document is the required corrective action, then the full disposable-PostgreSQL run must be repeated.

## Security and isolation

- Real PostgreSQL Audit branch-scoping: PASS.
- FLOW-01/FLOW-02 tenant and branch workflow checks: PASS.
- FLOW-03 owner isolation and Hospital Admin staff lifecycle checks: PASS.
- All 89 tests that were previously database-gated executed in the final 818-test run; none were counted as passed by virtue of skipping.
- Redis test profile remains explicitly disabled for Spring integration tests; Redis protocol/rate-limit behavior is covered by the repository's loopback RESP server, including fail-closed cases.

## Explicitly blocked gates

- **Payment sandbox:** BLOCKED — no approved `HMS_PAYMENT_*` sandbox configuration/provider credentials. The direct renewal endpoint remains fail-closed with `PAYMENT_CONFIRMATION_REQUIRED`; no payment success was fabricated.
- **Browser E2E:** BLOCKED — no approved `HMS_E2E_*` isolated account credentials or non-production target configuration. FLOW-01 through FLOW-08 browser evidence was not fabricated.

## Required next action

Restore the authoritative canonical database-specification Markdown file, rerun the full disposable `hms_test` suite to zero errors, then separately provide approved payment sandbox and E2E prerequisites. Until then, production readiness must not be claimed.
