# Hospital Owner Production Gate Report

**Date:** 19 October 2026 (Asia/Kolkata)  
**Verdict:** **FAIL** — critical payment and end-to-end gates are not fully verified.

## Current gate status — supersedes stale OpenAPI entries

The earlier OpenAPI `FAIL` statements in this report are superseded. The clean focused verification has passed:

`mvn --batch-mode clean test -Dtest=OpenApiDocumentationTest` — **1 test, 0 failures, 0 errors, 0 skipped**.

The documentation generator was run twice and was byte-for-byte idempotent for both inventory and documentation output: **622 operations in 31 modules**. Runtime mapping, `/v3/api-docs`, metadata/security requirements, and `docs/api-inventory.json` parity are verified by the strict test.

The full executable backend regression has also completed: `mvn --batch-mode clean verify` generated **148 Surefire classes, 818 tests, 0 failures, 0 errors, and 89 skipped**. Every skip is explicitly `@EnabledIf("databaseAvailable") evaluated to false`; none are represented as passing integration tests.

Frontend regression after correcting the malformed `OwnerStaff.jsx` conditional table wrapper:

- `npm run lint`: exit 0, four warnings and zero errors.
- `npm run test`: exit 0, 30 tests passed.
- `npm run build`: exit 0.

### Current infrastructure evidence

- Docker CLI is installed, but `docker info` cannot connect to `dockerDesktopLinuxEngine`; Testcontainers cannot start isolated PostgreSQL.
- No `HMS_E2E_*` isolated-account variables were present.
- No `HMS_PAYMENT_*` sandbox-provider variables or approved sandbox credentials were present.
- No test-safe Redis configuration was present.

Accordingly, database-backed integration tests, payment sandbox callbacks, and browser FLOW-01 through FLOW-08 are **BLOCKED**, not PASS.

### Renewal/top-up implementation decision

The direct renewal bypass remains fail-closed with `PAYMENT_CONFIRMATION_REQUIRED`. The existing branch-onboarding flow proves the required model—pending invoice/payment/transaction followed by signed webhook verification—but there is no configured or approved payment-provider sandbox to safely verify a new owner renewal/top-up replacement. Per the requirement to preserve fail-closed protection until its replacement is fully verified, no partially verified entitlement-activation path was enabled.

## Update — OpenAPI contract recovery

The supported generator, `backend/tools/document-api.cjs`, was corrected to replace both single-line and multi-line imported or fully-qualified `@Operation`, `@ApiResponse`, and `@Tag` annotations. Its former line-only replacement created duplicate non-repeatable `@Operation` annotations and could leave runtime/OpenAPI/inventory drift after controller additions.

It was regenerated from real controller mappings:

`node tools/document-api.cjs` — exit 0; **622 operations in 31 modules**.

Then a clean focused test compiled 1,021 main sources and 151 test sources and passed:

`mvn --batch-mode clean test -Dtest=OpenApiDocumentationTest` — **1 test, 0 failures, 0 errors, 0 skipped**.

The test verifies Spring MVC runtime mappings against `/v3/api-docs` and `docs/api-inventory.json`, plus operation metadata and security requirements. Generic fallback metadata was removed; the contract remains strict.

## Evidence-based result

The previous owner report's production-ready claim is not supported by the evidence available in this workspace. No production database was reset, no credentials were printed, and no Git history was changed.

## Critical fix applied

### Direct owner renewal payment bypass

`OwnerSubscriptionService.renew()` extended the subscription period and set its status to `ACTIVE` directly from an authenticated owner HTTP request. It did not create a provider-backed pending transaction or receive a signed, authoritative confirmation. This allowed paid entitlement extension without payment.

The endpoint now fails closed with `PAYMENT_CONFIRMATION_REQUIRED`; it makes no subscription update and emits no renewal audit record. `OwnerSubscriptionServiceTest` now asserts this security invariant for live and lapsed subscriptions. A complete owner renewal workflow still needs a pending renewal invoice/payment transaction linked to the existing signed SaaS payment webhook before it can be enabled.

Changed files:

- `backend/src/main/java/com/hms/owner/service/OwnerSubscriptionService.java`
- `backend/src/main/java/com/hms/owner/controller/OwnerSubscriptionController.java`
- `backend/src/test/java/com/hms/owner/OwnerSubscriptionServiceTest.java`
- `backend/src/main/java/com/hms/provisioning/controller/HospitalProvisioningController.java`
- `backend/src/main/java/com/hms/common/config/OpenApiConfiguration.java`
- `backend/src/test/java/com/hms/OpenApiDocumentationTest.java` (diagnostic assertion context)

## Commands and results

| Time | Command | Result |
|---|---|---|
| 19:58 | `npm run lint` | Exit 0; four warnings, no errors |
| 19:58 | `npm run test` | Exit 0; 3 files, 30 tests passed |
| 19:58 | `npm run build` | Exit 0; production bundle built |
| 19:59 | `mvn --batch-mode -DskipTests compile` | Exit 0; BUILD SUCCESS |
| 20:00 | `mvn --batch-mode test -Dtest=OpenApiDocumentationTest,BedAssignmentServiceTest` | BedAssignment 7/7 pass; OpenAPI failed |
| 20:08 | `mvn --batch-mode test -Dtest=OwnerSubscriptionServiceTest,PaymentWebhookSignatureVerifierTest` | Exit 0; 7/7 passed |

## Existing test-failure investigation

The claimed “88 environment-blocked errors” cannot be substantiated from the current generated Surefire reports because a clean/rebuild was in progress and reports were replaced. The inspected current failures establish these distinct findings:

| Area | Evidence | Status |
|---|---|---|
| Bed assignment null/missing branches | `BedAssignmentServiceTest` | PASS, 7/7 |
| Owner renewal fail-closed rule | focused service test | PASS, 4/4 |
| Webhook signature verifier | focused verifier test | PASS, 3/3 |
| OpenAPI | `OpenApiDocumentationTest` initially failed blank operation metadata; after fallback metadata it failed API inventory/runtime mapping parity | FAIL |
| PostgreSQL integration suites | DB-gated tests show skipped when disposable PostgreSQL is unavailable | BLOCKED |
| Redis/provider live integration | no test-safe external service or sandbox credential evidence found | BLOCKED |

The OpenAPI failure is substantive: the generated specification does not contain all runtime mappings, including newly added owner/receptionist/provisioning routes. It must be corrected together with `backend/docs/api-inventory.json`; it is not a passing documentation gate.

## Payment controls audit

The SaaS webhook controller verifies HMAC signatures through `PaymentWebhookSignatureVerifier`, rejects unconfigured/invalid/replayed-window signatures, and `SaasPaymentService.completeFromGateway` uses locked payment/transaction records, validates amount and state, and returns idempotently for a completed payment. Branch onboarding creates pending invoice/payment/transaction records and activates after the verified payment event.

However, no configured payment-provider sandbox credentials or evidence of live sandbox callbacks was present. Therefore successful/failed/pending/replayed provider callbacks were not browser or provider-sandbox verified. **Payment sandbox gate: BLOCKED.**

## Owner module and flow gates

No browser session with isolated owner/super-admin test accounts was available or executed in this run. The frontend unit suite does not prove network contracts for the 14 owner modules. Accordingly every module and FLOW-01 through FLOW-08 E2E gate is **BLOCKED**, not PASS.

| Gate | Status |
|---|---|
| Dashboard, organization, branches, subscriptions, admins | BLOCKED (no live API/browser evidence) |
| Reports, alerts, monitoring, staff view-only, profile, logout, pricing | BLOCKED (no live API/browser evidence) |
| FLOW-01 through FLOW-08 | BLOCKED |
| Cross-organization / branch / escalation / invitation security E2E | BLOCKED |
| Payment bypass direct renewal | PASS — now rejected fail-closed |
| Webhook signature unit security | PASS |

## Production gate requirements remaining

1. Implement owner renewal/top-up initiation as a pending invoice + provider transaction, and activate entitlement only from a signed, idempotent callback.
2. Bring up isolated PostgreSQL and test-safe Redis, then run the complete backend suite and record its actual totals.
3. Correct OpenAPI runtime mapping/inventory parity and pass `OpenApiDocumentationTest`.
4. Configure approved non-production payment sandbox credentials and execute success, failure, pending, duplicate, and replay scenarios.
5. Configure isolated `HMS_E2E_*` accounts and run Playwright FLOW-01–08 with saved screenshots/network logs.

Until these complete, the Hospital Owner workspace must not be represented as production-ready.
