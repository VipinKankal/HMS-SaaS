# HMS backend test stabilization report

Date: 2026-10-26

## Root-cause findings

The original `IpdPricingPostgresTest` failure was not a Docker outage. Docker Desktop's `desktop-linux` engine is healthy, and Testcontainers successfully started Ryuk and a disposable `postgres:14-alpine` container. The first actual exception was `NoClassDefFoundError: DischargeClearance` while Spring reflected `DischargeClearanceService`; every IPD test then failed through the application-context failure threshold.

The entity exists in source and its freshly rebuilt bytecode. The failure came from stale generated `backend/target` output. A non-destructive `mvn clean test-compile` rebuilt the Java 21 application and test classpath. No source, Flyway history, database, existing Docker container, or volume was reset or changed.

## PostgreSQL, Flyway and Hibernate verification

The rebuilt targeted test started a disposable Testcontainers PostgreSQL 14 database. Flyway applied the full current migration chain, including V74, and Hibernate schema validation initialized successfully. `IpdPricingPostgresTest` asserts that `ipd_packages.row_version` is `bigint`; its 24 tests passed with no errors or skips. This confirms V74's forward-only `BIGINT NOT NULL DEFAULT 0` correction against a disposable database.

## Additional full-suite finding

The first full-suite error after Docker became available was `DatabaseFoundationIntegrationTests`: its canonical-database assertion could not find the required specification document. The document is present at `report/backend-ci/candidate/docs/...`; the test now includes that repository-local location while retaining every catalog, column, key, constraint and health assertion.

## Current results

| Check | Passed | Failed | Errors | Skipped |
|---|---:|---:|---:|---:|
| IPD PostgreSQL tests (`IpdPricingPostgresTest`) | 24 | 0 | 0 | 0 |
| Backend full suite | In progress after catalog-path fix | In progress | In progress | In progress |
| Frontend tests/build | Not rerun in this stabilization pass | Not run | Not run | Not run |

## Scope and readiness

No approved Doctor Fee, billing, notification, branch-isolation, RBAC, immutable-history, or 7-day follow-up business rule was changed. Browser E2E is not claimed: a safe running application and authorized Owner, Doctor and Receptionist accounts have not been confirmed in this pass.

Production readiness remains unclaimed until the complete backend suite and authorized browser workflows complete successfully.
