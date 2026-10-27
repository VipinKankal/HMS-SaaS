# HMS Notification Full Backend Stabilization Report

Date: 2026-10-26

## Result

The previously reported two `NotificationIntegrationTests` failures are not reproducible in controlled runs. The class passed alone (14/14) and passed combined with `NotificationServiceTest`, `LaboratoryPricingIntegrationTest`, and `RadiologyPricingPostgresTest` (50/50). No notification production logic or assertions were changed.

## Investigation

The historical full-suite failures were:

- `clearAllPersistsPerUserAndBranchAndKeepsNotificationsCreatedLater`
- `unreadCountTracksReadAndClearStateForAuthenticatedInbox`

Their failure reports showed assertion failures, not Spring context errors. The current test uses random organization, user, branch, and notification IDs, a loopback PostgreSQL URL, Flyway validation, and no static fixture data. The isolated run and controlled combined run both used a fresh temporary PostgreSQL cluster and passed. The prior failure therefore has the characteristics of test-process/database interference (the workspace had overlapping Maven verification activity and shared Surefire output), but no source-level reproducer was found.

## Verification

| Run | Result |
|---|---|
| `NotificationIntegrationTests` isolated | 14 passed, 0 failures, 0 errors, 0 skipped |
| Notification + related PostgreSQL classes | 50 passed, 0 failures, 0 errors, 0 skipped |
| Focused Laboratory/Radiology catalog and pricing suite | 62 passed, 0 failures, 0 errors, 0 skipped |
| Java 21 backend compile | Passed |
| Frontend Vitest/build/lint | 101 tests passed; build passed; 0 lint errors, 8 existing warnings |

The temporary PostgreSQL clusters were loopback-only and stopped after each run. No application database was reset, truncated, or modified.

## Docker/Testcontainers

Docker was unavailable to Testcontainers in the restricted environment. Docker-dependent tests remain environment-blocked and were not represented as passing.

## Fix decision

No production or test-code change was justified: adding `@DirtiesContext`, disabling parallelism, adding sleeps, or weakening assertions would mask an unproven condition. The safe correction is operational: do not run overlapping Maven verification jobs against the same `target` directory or external test database; use the provided fresh-cluster script and separate log/output paths.

## Classification

**PARTIALLY VERIFIED**. Notification behavior is verified in isolated and controlled combined PostgreSQL runs. A clean, single-process repository-wide run with Docker-capable Testcontainers and authenticated browser E2E remains outstanding, so production readiness is not claimed.
