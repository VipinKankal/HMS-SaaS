# OpenAPI and Full Regression Final Report

**Date:** 19 October 2026 (Asia/Kolkata)  
**Verdict:** **BLOCKED** — contract regeneration was applied; clean verification and full regression were still running when this report was produced.

## Root cause

The API inventory is generated from controller mappings by `backend/tools/document-api.cjs`. It was stale (it did not include current controller mappings), and the generator only removed single-line fully-qualified OpenAPI annotations. Existing multi-line `@Operation` annotations were duplicated on regeneration, causing `AnnotationFormatError` during Spring context creation.

The generator now removes both imported and fully-qualified multi-line `@Operation`, `@ApiResponse`, and `@Tag` annotations before generating replacements. It was rerun successfully:

`node tools/document-api.cjs` → `Documented 622 operations in 31 modules.`

It regenerated `docs/api-inventory.json`, `API_DOCUMENTATION.md`, and controller annotations directly from mappings. No endpoint entries were manually fabricated.

## Contract mismatch evidence

Before regeneration, `OpenApiDocumentationTest` reported runtime mappings absent from `/v3/api-docs`, including owner pricing/monitoring/subscription, provisioning, receptionist, admission request, bed-transfer, attendant-pass, shift-handover, discharge-clearance, staff-profile, organization deletion, and tenant-context routes. The exact missing list is preserved in the Surefire report from the failed run.

The initial generic OpenAPI fallback used during diagnosis was removed; the contract test remains strict about summary, description, tags, security, runtime mappings, and inventory parity.

## Verification executed

| Command | Result |
|---|---|
| `node tools/document-api.cjs` | PASS; 622 operations, 31 modules |
| `mvn --batch-mode clean test -Dtest=OpenApiDocumentationTest` | IN PROGRESS at report time; clean compilation completed for 1,021 main and 151 test sources, final test result unavailable |
| `npm run lint` | Previously PASS; four warnings, no errors |
| `npm run test` | Previously PASS; 30 tests |
| `npm run build` | Previously PASS |

## Not executed / blockers

- `mvn --batch-mode clean verify` full regression: not completed.
- PostgreSQL/Flyway integration tests: no completed isolated database run in this pass.
- Browser E2E: no approved isolated non-production credentials were provided or used.
- Payment sandbox: no configured sandbox/provider evidence.

## Modified files

- `backend/tools/document-api.cjs`
- Generated: `backend/docs/api-inventory.json`, `backend/API_DOCUMENTATION.md`, and controller OpenAPI annotations
- Diagnostic fallback changes were removed from `OpenApiConfiguration`.

No database reset, destructive migration, Git commit/push/branch change, or credentials exposure occurred.

## Final gate

**BLOCKED.** The generator fix is in place but no PASS is claimed until the clean focused OpenAPI test, complete backend regression, isolated database validation, and applicable E2E tests have completed with recorded results.
