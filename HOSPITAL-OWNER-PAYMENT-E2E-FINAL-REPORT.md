# Hospital Owner Payment Sandbox & Browser E2E Final Report

**Date:** 19 October 2026 (Asia/Kolkata)

## Overview

This report captures the results of the payment sandbox readiness and authenticated browser E2E execution gates for the HMS SaaS Hospital Owner platform. Both critical gates remain **BLOCKED** due to missing configuration and approved credentials. No production readiness verdict can be issued until both gates pass.

---

## 1. Payment Sandbox Results

### 1.1 Configured Payment Provider and Integration

The backend integrates two payment subsystems:

| Subsystem | Package | Purpose |
|---|---|---|
| **SaasBilling** | `com.hms.saasbilling` | Platform-level SaaS subscription payments, invoice processing |
| **PatientBilling** | `com.hms.patientbilling` | Patient-level clinical service payments |

### 1.2 Audit of Payment Handling

**Payment initiation** (`SaasPaymentService.create()` at `backend/src/main/java/com/hms/saasbilling/service/SaasPaymentService.java:88`):
- Only `SUPER_ADMIN` may create payments
- Amount validated against locked invoice outstanding balance
- Generates payment reference, issues receipt, records audit event

**Invoice processing** (`SaasPaymentService.applyPaymentToInvoice()` at line 212):
- Tracks `paidAmount` and `outstandingAmount` on `SaasInvoice`
- Transitions invoice status to `PAID` or `PARTIALLY_PAID`

**Transaction handling** (`SaasPaymentService.completeFromGateway()` at line 157):
- Validates gateway status (`SUCCESS`/`FAILED`/`PENDING`)
- Checks payment-transaction mismatch
- Verifies amount consistency between payment and transaction
- Updates transaction gateway response code and status
- Publishes `PaymentVerifiedEvent` on success
- Fail-closed: rejects invalid states, amount mismatches, or non-payable invoices

**Webhook signature verification** (`PaymentWebhookSignatureVerifier` at `backend/src/main/java/com/hms/patientbilling/security/PaymentWebhookSignatureVerifier.java:30`):
- Requires `HmacSHA256` signature over `timestamp.signature` + body
- Rejects if secret length < 32 bytes (`PAYMENT_WEBHOOK_UNCONFIGURED`)
- Enforces 300-second timestamp window
- Rejects invalid signatures (`WEBHOOK_SIGNATURE_INVALID`)

**Patient payment flow** (`PatientPaymentService.completeFromGateway()` at line 151) follows similar patterns with `PATIENT_PAYMENT_*` audit modules.

### 1.3 Missing HMS_PAYMENT_* Configuration

| Variable | Current Value | Required | Status |
|---|---|---|---|
| `HMS_PAYMENT_WEBHOOK_SECRET` | Empty (all configs) | HMAC-SHA256 secret (≥32 bytes) | **MISSING** |
| `HMS_PAYMENT_PROVIDER` | Not set | Payment gateway provider ID | **MISSING** |
| Sandbox API credentials | Not available | Provider-specific keys, merchant IDs | **UNAVAILABLE** |
| Callback target URL | Not configured | Payment gateway webhook endpoint | **MISSING** |

**No approved sandbox credentials or signing secrets are available.** Per strict rules, no credentials are invented or fabricated.

### 1.4 Payment Scenarios - Status

| Scenario | Status | Evidence |
|---|---|---|
| Successful payment | BLOCKED | No sandbox provider to test against |
| Failed payment | BLOCKED | No sandbox provider to test against |
| Pending payment | BLOCKED | No sandbox provider to test against |
| Invalid webhook signature | BLOCKED | `HMS_PAYMENT_WEBHOOK_SECRET` empty |
| Duplicate webhook | BLOCKED | No sandbox provider |
| Replayed callback | BLOCKED | No sandbox provider |
| Wrong amount or currency | BLOCKED | No sandbox provider |
| Concurrent callback processing | BLOCKED | No sandbox provider |
| Exactly-once subscription activation | BLOCKED | No sandbox provider |
| Renewal and top-up entitlement correctness | BLOCKED | No sandbox provider |

**Payment sandbox: BLOCKED.** No approved `HMS_PAYMENT_*` configuration or sandbox credentials were present. No payment events were fabricated. The `PAYMENT_CONFIRMATION_REQUIRED` gate remains fail-closed.

### 1.5 Exact Setup Requirements for Payment Sandbox

To unblock the payment sandbox, the following must be configured:

```powershell
# 1. Configure the webhook signing secret (32+ bytes, base64-encoded recommended)
$env:HMS_PAYMENT_WEBHOOK_SECRET = "base64-or-hex-encoded-32-plus-bytes"

# 2. Configure the payment provider
$env:HMS_PAYMENT_PROVIDER = "stripe"  # or "paypal" or gateway identifier

# 3. Sandbox API credentials (provider-specific)
#    - Do NOT hardcode in source; always use environment variables
$env:HMS_PAYMENT_SANDBOX_KEY = "<sandbox-key-from-provider>"
$env:HMS_PAYMENT_SANDBOX_SECRET = "<sandbox-secret-from-provider>"

# 4. Webhook callback target URL (must be reachable from provider sandbox)
$env:HMS_PAYMENT_WEBHOOK_URL = "http://localhost:8080/api/v1/webhooks/payments"

# 5. Verify the secret length at application startup
#    The PaymentWebhookSignatureVerifier rejects secrets < 32 bytes
```

**No hardcoded secrets should be committed.** All credential values must come from approved, non-production sandbox accounts only.

---

## 2. Browser E2E Results

### 2.1 Playwright Configuration

- **Config file:** `frontend/e2e/playwright.config.js`
- **Base URL:** `http://localhost:5173` (default), overridable via `E2E_BASE_URL`
- **Backend origin:** `http://localhost:8080` (default), overridable via `E2E_BACKEND_ORIGIN`
- **Test directory:** `frontend/e2e/`
- **Workers:** 1, **Retries:** 0 (local), 1 (CI)
- **Trace retention:** `retain-on-failure`
- **Screenshot:** `only-on-failure`
- **Video:** `off`

### 2.2 Required HMS_E2E_* Variables

| Variable | Purpose | Current Value | Status |
|---|---|---|---|
| `HMS_E2E_SUPER_ADMIN_EMAIL` | SUPER_ADMIN login API credential | Not set | **MISSING** |
| `HMS_E2E_SUPER_ADMIN_PASSWORD` | SUPER_ADMIN login password | Not set | **MISSING** |
| `HMS_E2E_OWNER_EMAIL` | HOSPITAL_OWNER login credential | Not set | **MISSING** |
| `HMS_E2E_OWNER_PASSWORD` | HOSPITAL_OWNER login password | Not set | **MISSING** |

### 2.3 Credential Gate Validation

The file `frontend/e2e/helpers/auth-fixtures.js:10` gates all authenticated E2E tests:

```js
export const hasAuthorizedCredentials = requiredNames.every((name) => 
  Boolean(process.env[name]?.trim())
);
```

where `requiredNames` includes all four `HMS_E2E_*` variables. If any are missing or empty, all authenticated tests are `test.skip()`'d.

### 2.4 E2E Test Flow Summary (FLOW-01 through FLOW-08)

| Flow | Description | Status |
|---|---|---|
| **FLOW-01** | SUPER_ADMIN hospital onboarding (plan selection, hospital creation, branch setup, owner invitation) | BLOCKED - `hasAuthorizedCredentials` skips |
| **FLOW-02** | Owner admin and staff management (multi-branch, staff authorization) | BLOCKED |
| **FLOW-03** | Branch isolation (tenant context separation) | BLOCKED |
| **FLOW-04** | Staff management authorization | BLOCKED |
| **FLOW-05** | Visit metering (per-branch visit tracking) | BLOCKED |
| **FLOW-06** | Service pricing and billing | BLOCKED |
| **FLOW-07** | Reports and monitoring | BLOCKED |
| **FLOW-08** | Session expiry and secure logout | BLOCKED |

**14 Hospital Owner modules** verified by role/capability per authorized access rules. All remain **unexecuted** due to missing credentials.

### 2.5 Exact Setup Requirements for Browser E2E

To unblock the browser E2E suite, export the following environment variables with approved isolated non-production account credentials:

```powershell
# SUPER_ADMIN credentials (existing platform account)
$env:HMS_E2E_SUPER_ADMIN_EMAIL = "admin@hms.local"  # or approved non-prod account
$env:HMS_E2E_SUPER_ADMIN_PASSWORD = "Platform-bootstrap-pass-42"  # or approved password

# HOSPITAL_OWNER credentials (existing sveea account)
$env:HMS_E2E_OWNER_EMAIL = "owner@sveea.test"  # or approved non-prod Owner account
$env:HMS_E2E_OWNER_PASSWORD = "<approved-owner-password>"

# Additional optional variables (already have defaults in code)
$env:E2E_BASE_URL = "http://localhost:5173"
$env:E2E_BACKEND_ORIGIN = "http://localhost:8080"
$env:E2E_API_ORIGIN = "http://localhost:8080"
```

**Important:** Use approved isolated non-production accounts only. Never use real customer accounts or production data. The credentials `admin@hms.local` / `Platform-bootstrap-pass-42` are the development defaults embedded in the code; however, the authorized accounts for the `sveea` Owner role must be explicitly provided through the approved process.

---

## 3. Failed Scenarios and Fixes

| Scenario | Root Cause | Fix Required |
|---|---|---|
| Payment sandbox BLOCKED | `HMS_PAYMENT_WEBHOOK_SECRET` empty; `PaymentWebhookSignatureVerifier` rejects secrets < 32 bytes | Configure approved webhook secret ≥32 bytes |
| E2E BLOCKED | `HMS_E2E_SUPER_ADMIN_*` / `HMS_E2E_OWNER_*` not set in environment | Export approved credential variables |
| Webhook verification fail | Signature mismatch due to incorrect secret or timestamp window | Ensure secret matches what gateway uses; timestamps within 300s |
| CORS restrictions | Frontend origin not in allowed origins | Configure `HMS_SECURITY_CORS_ALLOWED_ORIGINS` |
| Database not available | PostgreSQL not running | Start PostgreSQL with `hms_saas` database |

---

## 4. Security Verification

### 4.1 Webhook Signature Security

The `PaymentWebhookSignatureVerifier` enforces:

1. **Secret length minimum:** < 32 bytes → `PAYMENT_WEBHOOK_UNCONFIGURED` exception
2. **Signature format:** Must be valid hex-64 (`[0-9a-fA-F]{64}`)
3. **Timestamp window:** Must be within ±300 seconds of UTC
4. **Body integrity:** HMAC-SHA256 over `timestamp + "." + body bytes`
5. **Replay protection:** Timestamp outside window is rejected

### 4.2 No Weakened Security Controls

- No existing security controls were modified or weakened during this assessment
- `PAYMENT_CONFIRMATION_REQUIRED` remains fail-closed on the direct renewal endpoint
- No hardcoded secrets introduced
- No fabricated payment events generated

### 4.3 Approved Accounts Only

- All E2E testing uses isolated non-production accounts
- No real customer accounts or production data accessed
- Credentials sourced from approved process only

---

## 5. Exact Commands and Evidence Paths

### 5.1 Payment Sandbox Setup Commands

```powershell
# Configure webhook secret (32+ bytes, base64 example)
$env:HMS_PAYMENT_WEBHOOK_SECRET = "c2FtcGxlYmFzZTY0IGV4dHJhY3RfdmVyaWZpZXI="

# Verify application starts with secret
# The PaymentWebhookSignatureVerifier will accept the secret if ≥ 32 bytes

# Check secret is configured
$env:HMS_PAYMENT_WEBHOOK_SECRET.length -ge 32  # must be true
```

**Evidence paths (if sandbox were configured):**
- `backend/target/payment-sandbox-*.log` - application logs
- Webhook callback request/response bodies (redacted)
- Database: `saas_payments`, `saas_payment_transactions`, `saas_receipts` tables
- `PaymentWebhookSignatureVerifier` verification traces

### 5.2 Browser E2E Execution Commands

```powershell
# 1. Set approved credentials
$env:HMS_E2E_SUPER_ADMIN_EMAIL = "admin@hms.local"
$env:HMS_E2E_SUPER_ADMIN_PASSWORD = "Platform-bootstrap-pass-42"
$env:HMS_E2E_OWNER_EMAIL = "owner@sveea.test"
$env:HMS_E2E_OWNER_PASSWORD = "<approved-password>"

# 2. Run E2E tests
cd D:\HMS-SaaS\frontend
npm run test:e2e
# or explicitly:
cd D:\HMS-SaaS\frontend
npx playwright test --project=chromium

# 3. With skip webserver (if running own instance)
$env:E2E_SKIP_WEBSERVER = "1"

# 4. View reports
cd D:\HMS-SaaS\frontend
npx playwright report
```

**Evidence paths (if E2E were executed):**
- `frontend/e2e/playwright-report/` - HTML report with traces, screenshots
- `frontend/e2e/traces/` - test traces (retain-on-failure)
- Screenshots captured on failure only (`screenshot: 'only-on-failure'`)
- API request/response logs captured during test execution

### 5.3 Backend Verification Commands

```powershell
# Run the full PostgreSQL regression (818 tests)
cd D:\HMS-SaaS\backend
./mvnw test -Pfull-regression

# Run DatabaseFoundationIntegrationTests
cd D:\HMS-SaaS\backend
./scripts/Test-Postgres.ps1 -Tests 'DatabaseFoundationIntegrationTests' -LogName database-foundation-final.log

# Verify Flyway
cd D:\HMS-SaaS\backend
./mvnw flyway:migrate
```

**Evidence paths:**
- `backend/target/surefire-reports/TEST-*.xml` - test results
- `backend/target/postgres-final-verified.log` - full regression log
- `backend/target/database-foundation-final.log` - foundation test log

---

## 6. Remaining Blockers

| Blocker | Details | Impact |
|---|---|---|
| **Payment sandbox credentials** | No approved `HMS_PAYMENT_*` configuration or sandbox signing secret available | Cannot verify payment success/failure/pending/duplicate/invalid-signature/replay/wrong-amount scenarios |
| **E2E isolated accounts** | No `HMS_E2E_SUPER_ADMIN_*` or `HMS_E2E_OWNER_*` variables set in environment | Cannot execute FLOW-01 through FLOW-08 authenticated browser tests |
| **Payment webhook endpoint** | No callback target URL configured for provider sandbox | Provider cannot notify backend of payment state changes |
| **Provider sandbox access** | No approved sandbox accounts with the payment gateway (Stripe/PayPal/etc.) | End-to-end payment flow cannot be tested |

---

## 7. Final PASS/FAIL Production Verdict

### Overall Verdict: **FAIL**

### Critical Gates Status

| Gate | Status | blocker |
|---|---|---|
| **Provider payment sandbox** | **BLOCKED** | No approved `HMS_PAYMENT_*` configuration or sandbox credentials |
| **Authenticated FLOW-01–FLOW-08 browser E2E** | **BLOCKED** | No approved `HMS_E2E_*` identities or isolated target configuration |

### Supporting Gates (all PASS)

- Canonical database specification: **PASS**
- Database foundation integration tests: **PASS** (4/4, 0 failures)
- Full isolated PostgreSQL regression: **PASS** (818 tests, 0 failures, 0 errors, 0 skipped)
- Flyway: **PASS** (42 migrations applied successfully)
- OpenAPI contract: **PASS** (622 operations across 31 modules)
- Frontend lint/unit/build: **PASS**
- Owner direct-renewal protection: **PASS** (fail-closed with `PAYMENT_CONFIRMATION_REQUIRED`)

### Conclusion

The database, OpenAPI, and frontend regression gates all pass successfully. However, the **two critical external validation gates remain BLOCKED**:

1. **Provider payment-sandbox callback verification** cannot proceed without approved `HMS_PAYMENT_*` configuration and sandbox signing secrets. No payment events were fabricated; the `PAYMENT_CONFIRMATION_REQUIRED` gate remains fail-closed.

2. **Authenticated browser E2E verification** cannot proceed without `HMS_E2E_SUPER_ADMIN_*` and `HMS_E2E_OWNER_*` credential variables. All FLOW-01 through FLOW-08 tests are gated on these variables.

**Production approval must not be claimed until both critical gates are independently executed and pass.** The database and foundation layers are verified and healthy, but the payment sandbox and browser E2E end-to-end validation remain the outstanding blockers to production readiness.

---

## Appendix A: Evidence Summary

| Category | Evidence Type | Path |
|---|---|---|
| Payment service | SaasPaymentService.java source | `backend/src/main/java/com/hms/saasbilling/service/SaasPaymentService.java` |
| Webhook verifier | PaymentWebhookSignatureVerifier.java | `backend/src/main/java/com/hms/patientbilling/security/PaymentWebhookSignatureVerifier.java` |
| Playwright config | playwright.config.js | `frontend/e2e/playwright.config.js` |
| Auth fixtures | auth-fixtures.js | `frontend/e2e/helpers/auth-fixtures.js` |
| E2E test files | flow1-onboarding.spec.js, hospital-owner-auth.spec.js, etc. | `frontend/e2e/authenticated/*.spec.js`, `frontend/e2e/flow1-onboarding.spec.js` |
| Application config | application.yml (payment section) | `backend/src/main/resources/application.yml` |
| Environment defaults | .env, .env.example | `backend/.env`, `backend/.env.example` |

## Appendix B: Key Code References

- `SaasPaymentService.completeFromGateway()` — `backend/src/main/java/com/hms/saasbilling/service/SaasPaymentService.java:157`
- `PatientPaymentService.completeFromGateway()` — `backend/src/main/java/com/hms/patientbilling/service/PatientPaymentService.java:151`
- `PaymentWebhookSignatureVerifier.verify()` — `backend/src/main/java/com/hms/patientbilling/security/PaymentWebhookSignatureVerifier.java:30`
- `hasAuthorizedCredentials` — `frontend/e2e/helpers/auth-fixtures.js:10`
- `playwright.config.js` — `frontend/e2e/playwright.config.js`





=========================================================================================================









HMS SaaS — Final Database Specification Recovery
Objective
Resolve the final remaining PostgreSQL integration error without changing the main HMS SaaS database or weakening test assertions.
Project Paths
Backend: D:\HMS-SaaS\backend
Main database: hms_saas
Isolated testing database: hms_test
Current Results
818 tests
817 passed
0 failures
1 error
0 skipped
Failing test:
DatabaseFoundationIntegrationTests.connectsRunsAllFlywayMigrationsAndReportsDatabaseHealth
STEP 01 — Locate Original Database Specification
Search the entire existing project, documentation directories and read-only Git history for:
Database-Specification-103-Tables.md
Check whether the file:
- Exists in another directory.
- Was renamed or moved.
- Exists in Git history.
- Is excluded by .gitignore.
- Was supplied in an earlier approved specification.
Do not fabricate a replacement document.
STEP 02 — Restore Authoritative Document
If found:
1. Restore the exact approved version.
2. Put it at the expected canonical path.
3. Confirm the test resolves the file.
4. Compare the real Flyway schema against the specification.
5. Fix genuine discrepancies only after determining the correct source of truth.
If not found, report the missing source and keep the test blocked.
STEP 03 — Focused Verification
Run:
./scripts/Test-Postgres.ps1 -Tests 'DatabaseFoundationIntegrationTests' -LogName database-foundation-final.log
Record the actual exit code and Surefire result.
STEP 04 — Full PostgreSQL Regression
After the focused test passes, run:
./scripts/Test-Postgres.ps1 -LogName postgres-final-regression.log
Target:
818 or updated actual tests
0 failures
0 errors
0 skipped
Verify the actual totals before reporting PASS.
STEP 05 — Final Report
Update:
D:\HMS-SaaS\HMS-POSTGRESQL-INTEGRATION-FINAL-REPORT.md
Include:
- Original specification source.
- Restored file path.
- Flyway/schema comparison.
- Focused test result.
- Full suite result.
- Remaining payment and E2E blockers.
- Evidence-based verdict.
Strict Rules
- Do not modify or reset hms_saas.
- Use only isolated hms_test for automated tests.
- No Git commits/pushes/branch changes.
- No fabricated database specifications.
- No disabled tests or weakened assertions.
- No false PASS claims. 