# OpenAPI Full Regression Verified Report

**Date:** 19 October 2026 (Asia/Kolkata)  
**Verdict:** **CONDITIONAL** — all executable backend and frontend gates passed; database-backed, browser E2E, and payment-sandbox gates remain explicitly blocked by missing non-production infrastructure/credentials.

## OpenAPI verification

| Check | Result |
|---|---|
| Focused command | `mvn --batch-mode clean test -Dtest=OpenApiDocumentationTest` |
| Surefire result | 1 test; 0 failures; 0 errors; 0 skipped; 36.43 seconds |
| Generator run 1 | `Documented 622 operations in 31 modules.` |
| Generator run 2 | `Documented 622 operations in 31 modules.` |
| Idempotency | PASS — inventory and documentation SHA-256 hashes were identical across consecutive runs |
| Runtime/OpenAPI/inventory parity | PASS — `OpenApiDocumentationTest` verifies registered Spring MVC handlers, `/v3/api-docs`, inventory, metadata, schemas, and security requirements |

### Root cause and fix

`backend/tools/document-api.cjs` used line-only removal for existing OpenAPI annotations. Existing multi-line annotations could survive regeneration and create duplicate non-repeatable `@Operation` annotations, producing `AnnotationFormatError`; stale generated inventory also failed parity. The generator now removes imported and fully-qualified multi-line `@Operation`, `@ApiResponse`, and `@Tag` annotations before generating current controller-derived metadata. No generic fallback metadata or test weakening remains.

## Backend full regression

Command run: `mvn --batch-mode clean verify`.

Surefire XML aggregate after clean compilation:

| Classes | Tests | Failures | Errors | Skipped |
|---:|---:|---:|---:|---:|
| 148 | 818 | 0 | 0 | 89 |

The 89 skips all have the single explicit condition:

`@EnabledIf("databaseAvailable") evaluated to false`

They are not counted as passes. They cover PostgreSQL-backed integration scenarios, including tenant, branch, audit, onboarding, concurrency, and workflow verification. The test process used the disposable-test configuration; no production `hms_saas` database reset or modification was performed.

## PostgreSQL / Flyway

**BLOCKED.** The disposable PostgreSQL/Testcontainers availability predicate was false, so the 89 integration tests did not execute. Consequently Flyway migrations and database-enforced tenant/branch isolation are not claimed verified in this run. A Docker/Testcontainers-capable runner or an explicitly configured disposable `hms_test` PostgreSQL instance is required.

## Frontend regression

An actual syntax defect was found in `frontend/src/hospital/roles/hospital-owner/pages/OwnerStaff.jsx`: the conditional table wrapper lacked its closing `)}`. It was repaired without changing behaviour.

| Command | Result |
|---|---|
| `npm run lint` | Exit 0; 4 warnings, 0 errors |
| `npm run test` | Exit 0; 3 files, 30 tests passed |
| `npm run build` | Exit 0; production bundle built |

The existing Hospital Admin utility import path remains `../../../../lib/utils`.

## E2E and payment gates

| Gate | Result | Exact prerequisite missing |
|---|---|---|
| Browser FLOW-01 to FLOW-08 | BLOCKED | No approved isolated `HMS_E2E_*` account configuration was present |
| Playwright authenticated workflows | BLOCKED | No authenticated non-production backend/test-account configuration was supplied |
| Payment sandbox callbacks | BLOCKED | No provider sandbox credentials or configured `HMS_PAYMENT_*` sandbox variables were present |
| Signed webhook unit protection | Not rerun in this suite report; previously focused test evidence exists but is not sandbox evidence | Provider sandbox callback required |

No payment success, credential, callback, or browser result was fabricated.

## Modified files in this verification work

- `backend/tools/document-api.cjs` — idempotent multi-line annotation regeneration fix
- Generated from real controllers: `backend/docs/api-inventory.json`, `backend/API_DOCUMENTATION.md`, `backend/docs/openapi.json`, `backend/docs/openapi.yaml`, controller OpenAPI annotations
- `frontend/src/hospital/roles/hospital-owner/pages/OwnerStaff.jsx` — JSX wrapper syntax fix
- This report

## Production readiness

**CONDITIONAL, not PASS.** OpenAPI, executable unit/web regression, and production frontend build are verified. Production readiness still requires successful disposable PostgreSQL/Flyway integration execution plus isolated-account browser E2E and approved payment sandbox verification.
