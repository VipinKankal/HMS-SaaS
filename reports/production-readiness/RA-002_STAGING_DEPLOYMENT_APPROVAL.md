# RA-002 — Staging Deployment Approval Request

**Approval ID:** RA-002  
**Approval Type:** Staging deployment  
**Status:** READY_FOR_REVIEW — Documentation and plan complete; infrastructure prerequisites unmet  
**Requested By:** Backend Team  
**Date:** 2026-10-14  
**Priority:** HIGH — Required before any staging deployment can occur; documentation ready for review once infrastructure available  

---

## 1. APPROVAL DESCRIPTION

Request approval to provision staging PostgreSQL infrastructure, deploy the HMS SaaS backend (v0.1.0-SNAPSHOT), and execute the full validation checklist (21_STAGING_EXECUTION_PLAN.md) to verify all 8 release gates pass in staging environment.

**Current Status**: Documentation and plan complete (per 21_STAGING_EXECUTION_PLAN.md and RA-002_STAGING_DEPLOYMENT_APPROVAL.md). Infrastructure prerequisites unmet — Google Cloud account not yet created, no PostgreSQL instance available, no HMS_* environment variables set.

---

## 2. INFRASTRUCTURE PREREQUISITES — EXACT UNMET REQUIREMENTS

| Category | Requirement | Status | Notes |
|----------|-------------|--------|-------|
| **Cloud Provider** | Google Cloud account created | NOT_STARTED | Required as intended hosting provider per execution state; account must be provisioned before deployment |
| **GCP Project** | Billing-enabled project identified | NOT_STARTED | Project ID and billing account must be configured |
| **PostgreSQL Database** | Staging PostgreSQL v14+ instance provisioned | NOT_STARTED | Clean database or V25 baseline required; no instance available in current environment |
| **Application Profile** | `spring.profiles.active=staging` configured | NOT_STARTED | Must set in application.yml or application-staging.yml |
| **Mandatory HMS_* Env Vars** | All 40+ variables set per STAGING_ENV_VARS_CHECKLIST.md | NOT_STARTED | Critical: `HMS_SECURITY_MFA_ENCRYPTION_KEY`, `HMS_PACS_BASE_URL`, `HMS_PACS_USERNAME`, `HMS_PACS_PASSWORD`, `HMS_PACS_AUTH_TOKEN`, `HMS_PAYMENT_WEBHOOK_SECRET`, `HMS_DOCUMENT_ACCESS_SECRET`, `HMS_REPORT_ACCESS_SECRET` have no defaults |
| **Database URL** | `spring.datasource.url` pointing to staging PostgreSQL | NOT_STARTED | JDBC connection string must reference provisioned database |
| **Redis Config** | Redis host/port configured if enabled | NOT_STARTED | Only if `HMS_REDIS_ENABLED=true` |
| **MFA Encryption Key** | `HMS_SECURITY_MFA_ENCRYPTION_KEY` set | NOT_STARTED | Mandatory — no default; symmetric key for MFA token encryption |
| **PACS Credentials** | `HMS_PACS_USERNAME`, `HMS_PACS_PASSWORD`, `HMS_PACS_AUTH_TOKEN` set | NOT_STARTED | Mandatory — no default; PACS authentication |
| **Payment Webhook Secret** | `HMS_PAYMENT_WEBHOOK_SECRET` set | NOT_STARTED | Mandatory — no default; payment webhook signature verification |
| **Document/Report Secrets** | `HMS_DOCUMENT_ACCESS_SECRET`, `HMS_REPORT_ACCESS_SECRET` set | NOT_STARTED | Mandatory; secrets for document and report access signing |
| **Rate Limiting** | `HMS_RATE_LIMIT_DEFAULT_LIMIT`, `HMS_RATE_LIMIT_DEFAULT_WINDOW_SECONDS` set | NOT_STARTED | Default rate limit count and window duration |
| **Break-glass TTL** | `HMS_BREAK_GLASS_DEFAULT_TTL_MINUTES` set | NOT_STARTED | Default break-glass session TTL |
| **Notification Gateway** | `HMS_NOTIFICATION_GATEWAY_ENABLED`, `HMS_NOTIFICATION_GATEWAY_URL`, `HMS_NOTIFICATION_GATEWAY_TOKEN` configured if enabled | NOT_STARTED | Mandatory if gateway enabled; no defaults |
| **Redis** | `HMS_REDIS_ENABLED`, `HMS_REDIS_HOST`, `HMS_REDIS_PORT`, `HMS_REDIS_PASSWORD` if enabled | NOT_STARTED | Mandatory if Redis enabled; no defaults |
| **MFA Roles** | `HMS_SECURITY_MFA_REQUIRED_ROLES` set | NOT_STARTED | Comma-separated roles requiring MFA |
| **MFA Issuer** | `HMS_SECURITY_MFA_ISSUER` set | NOT_STARTED | MFA issuer identifier (e.g., "HMS SaaS") |
| **Break-glass TTL Bounds** | `HMS_BREAK_GLASS_MIN_TTL_MINUTES`, `HMS_BREAK_GLASS_MAX_TTL_MINUTES` set | NOT_STARTED | Minimum and maximum break-glass session TTL in minutes |

**Summary**: 35+ infrastructure prerequisites unmet. Staging deployment BLOCKED until Google Cloud account is created, PostgreSQL instance is provisioned, and all mandatory HMS_* environment variables are configured. Documentation and deployment plan are complete and ready for execution once infrastructure exists.

---

## 3. DEPLOYMENT STEPS (After Approval)

### Step 1: Provision Staging Infrastructure
1. Provision PostgreSQL database (version 14+), create empty database or use V25 baseline
2. Provision Redis instance if `HMS_REDIS_ENABLED=true`
3. Set all `HMS_*` environment variables (see Section 2.2)
4. Configure `spring.datasource.url` to staging database URL
5. Set Redis configuration if enabled

### Step 2: Deploy Application
1. `mvn package` → produces `hms-saas-0.1.0-SNAPSHOT.jar`
2. `java -jar hms-saas-0.1.0-SNAPSHOT.jar` (or Docker container)
3. Verify application startup logs
4. Check `/actuator/health` returns healthy status

### Step 3: Post-Deployment Validation
1. Login test — JWT authentication works
2. MFA test — If `HMS_SECURITY_MFA_ENABLED=true`, verify MFA flow
3. Tenant isolation test — Organization/branch scoping works
4. API smoke test — Key endpoints (admission, lab, billing, etc.)
5. Permission test — V26 permission codes seeded and effective
6. Flyway check — No pending migrations

### Step 4: Smoke Test Suites
- Security integration tests (`com.hms.auth.AuthenticationIntegrationTests`)
- RBAC security tests (`com.hms.rbac.RbacSecurityTest`)
- Tenant context tests (`com.hms.common.tenant.TenantContextFilterTest`)
- Domain-specific tests (IPD, Laboratory, DICOM, Patient Billing)

---

## 4. RISK ASSESSMENT

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|------------|
| Infrastructure not available in test environment | HIGH | HIGH | Provision staging PG externally; use Testcontainers if possible |
| Missing mandatory env vars (MFA key, PACS credentials) | HIGH | HIGH | Validate all HMS_* vars before deployment; checklist in Section 2 |
| Database migration failure | MEDIUM | HIGH | Run `flyway validate` on baseline V25 first; V26 seed idempotent |
| Application startup failure due to missing config | HIGH | MEDIUM | Pre-deployment config validation; fail fast on missing secrets |
| MFA not functional without encryption key | HIGH | HIGH | `HMS_SECURITY_MFA_ENCRYPTION_KEY` is mandatory — no default |

---

## 5. APPROVAL REQUEST

**Request**: Approve staging infrastructure provisioning and HMS SaaS v0.1.0-SNAPSHOT deployment to staging environment.

**Condition**: All prerequisites in Sections 2.1 and 2.3 must be satisfied before deployment begins. Infrastructure must be provisioned before approval can be granted.

**Success Criteria (for RA-002 approval grant)**:
- PostgreSQL staging database provisioned and accessible
- All mandatory `HMS_*` environment variables set
- `mvn compile` BUILD SUCCESS
- `mvn test` → 733 tests, 0 failures, 0 errors
- Application starts and `/actuator/health` returns healthy
- All 8 release gates pass in staging validation checklist
- Flyway: 26/26 migrations verified, V26 as latest

**Approval Outcome**:
- [ ] **APPROVE** — Proceed with staging infrastructure provisioning and deployment (after infrastructure provisioned)
- [ ] **DEFER** — Wait until infrastructure is available; re-submit later
- [ ] **REJECT** — Cannot approve without infrastructure; revisit requirements

---

## 6. EVIDENCE REQUIRED AFTER DEPLOYMENT

After successful staging deployment, the following evidence must be compiled and attached to RA-002:

| Evidence | Source |
|----------|--------|
| `mvn compile` output (BUILD SUCCESS) | Maven build log |
| `mvn test` results (733/733 passing) | Maven test execution log |
| `flyway info` output (26/26 migrations) | Flyway validation |
| `/actuator/health` response | Application health endpoint |
| Permission catalog verification | V26__seed_permission_catalog.sql × service code review |
| Tenant isolation test results | LabResultService org/branch scoping tests |
| PACS permission code verification | PacsService × V26 catalog review |
| Smoke test suite results | Integration test execution output |

**Report generated**: 2026-10-14 (date of approval request)  
**Next review**: After staging infrastructure provisioning and deployment  
**Approval ID tracking**: RA-002 in 23_RELEASE_APPROVAL_REGISTER.md

## 2. REQUIREMENTS FOR APPROVAL

### 2.1 Infrastructure Prerequisites (Must Be Complete Before Deployment)

| Requirement | Status | Notes |
|-------------|--------|-------|
| PostgreSQL database (version 14+) | NOT_STARTED | Target: clean database or V25 baseline |
| `spring.profiles.active=staging` | NOT_STARTED | Configure in application.yml or application-staging.yml |
| `HMS_PAYMENT_WEBHOOK_SECRET` | NOT_STARTED | No default; mandatory for payment webhook validation |
| `HMS_REFRESH_TOKEN_LIFETIME_DAYS` | NOT_STARTED | Default configurable; set per organization policy |
| `HMS_ACCESS_TOKEN_TTL_MINUTES` | NOT_STARTED | Access token time-to-live in minutes |
| `HMS_PASSWORD_MIN_LENGTH` | NOT_STARTED | Minimum password length policy |
| `HMS_PASSWORD_REQUIRE_UPPERCASE` | NOT_STARTED | true/false policy enforcement |
| `HMS_PASSWORD_REQUIRE_LOWERCASE` | NOT_STARTED | true/false policy enforcement |
| `HMS_PASSWORD_REQUIRE_DIGIT` | NOT_STARTED | true/false policy enforcement |
| `HMS_SECURITY_MFA_ENABLED` | NOT_STARTED | Boolean; enable/disable MFA feature |
| `HMS_SECURITY_MFA_ENCRYPTION_KEY` | NOT_STARTED | **MANDATORY — No default**; symmetric key for MFA token encryption |
| `HMS_SECURITY_MFA_ISSUER` | NOT_STARTED | MFA issuer identifier (e.g., "HMS SaaS") |
| `HMS_SECURITY_MFA_REQUIRED_ROLES` | NOT_STARTED | Comma-separated roles that require MFA |
| `HMS_BREAK_GLASS_DEFAULT_TTL_MINUTES` | NOT_STARTED | Default break-glass session TTL |
| `HMS_PACS_PROVIDER` | NOT_STARTED | PACS vendor/identifier |
| `HMS_PACS_BASE_URL` | NOT_STARTED | **MANDATORY — No default**; PACS server base URL |
| `HMS_PACS_USERNAME` | NOT_STARTED | **MANDATORY — No default**; PACS authentication username |
| `HMS_PACS_PASSWORD` | NOT_STARTED | **MANDATORY — No default**; PACS authentication password |
| `HMS_PACS_AUTH_TOKEN` | NOT_STARTED | **MANDATORY — No default**; PACS authentication token |
| `HMS_NOTIFICATION_GATEWAY_ENABLED` | NOT_STARTED | Boolean; enable/disable notification gateway |
| `HMS_NOTIFICATION_GATEWAY_URL` | NOT_STARTED | **MANDATORY IF GATEWAY ENABLED**; notification service endpoint |
| `HMS_NOTIFICATION_GATEWAY_TOKEN` | NOT_STARTED | **MANDATORY IF GATEWAY ENABLED**; auth token for gateway |
| `HMS_RATE_LIMIT_DEFAULT_LIMIT` | NOT_STARTED | Default rate limit count per window |
| `HMS_RATE_LIMIT_DEFAULT_WINDOW_SECONDS` | NOT_STARTED | Rate limit window duration in seconds |
| `HMS_DOCUMENT_ACCESS_SECRET` | NOT_STARTED | **MANDATORY**; secret for document access signing |
| `HMS_REPORT_ACCESS_SECRET` | NOT_STARTED | **MANDATORY**; secret for report access signing |
| `HMS_REDIS_ENABLED` | NOT_STARTED | Boolean; enable/disable Redis caching |
| `HMS_REDIS_HOST` | NOT_STARTED | Redis host if enabled |
| `HMS_REDIS_PORT` | NOT_STARTED | Redis port if enabled |
| `HMS_REDIS_PASSWORD` | NOT_STARTED | **MANDATORY IF REDIS ENABLED**; Redis authentication password |

### 2.2 Application Configuration

| Requirement | Status | Notes |
|-------------|--------|-------|
| `spring.datasource.url` pointing to staging PostgreSQL | NOT_STARTED | JDBC connection string |
| `spring.redis.host/port` if Redis enabled | NOT_STARTED | Only if HMS_REDIS_ENABLED=true |
| `application-staging.yml` or `application.yml` with staging profile | NOT_STARTED | Profile activation via `spring.profiles.active=staging` |

### 2.3 Pre-Deployment Verification (Must Pass Before Proceeding)

| Check | Status | Notes |
|-------|--------|-------|
| `mvn compile` BUILD SUCCESS | NOT_STARTED | Clean compile of all 851 Java files |
| `mvn test` → 733 tests, 0 failures, 0 errors | NOT_STARTED | Must pass on V25 baseline first |
| `flyway validate` → 26/26 migrations verified | NOT_STARTED | V26 as latest applied |
| Application startup without Spring errors | NOT_STARTED | `java -jar hms-saas-0.1.0-SNAPSHOT.jar` |
| `/actuator/health` returns healthy | NOT_STARTED | Post-startup health check |

---

## 3. DEPLOYMENT STEPS (After Approval)

### Step 1: Provision Staging Infrastructure
1. Provision PostgreSQL database (version 14+), create empty database or use V25 baseline
2. Provision Redis instance if `HMS_REDIS_ENABLED=true`
3. Set all `HMS_*` environment variables (see Section 2.1)
4. Configure `spring.datasource.url` to staging database URL
5. Set Redis configuration if enabled

### Step 2: Deploy Application
1. `mvn package` → produces `hms-saas-0.1.0-SNAPSHOT.jar`
2. `java -jar hms-saas-0.1.0-SNAPSHOT.jar` (or Docker container)
3. Verify application startup logs
4. Check `/actuator/health` returns healthy status

### Step 3: Post-Deployment Validation
1. Login test — JWT authentication works
2. MFA test — If `HMS_SECURITY_MFA_ENABLED=true`, verify MFA flow
3. Tenant isolation test — Organization/branch scoping works
4. API smoke test — Key endpoints (admission, lab, billing, etc.)
5. Permission test — V26 permission codes seeded and effective
6. Flyway check — No pending migrations

### Step 4: Smoke Test Suites
- Security integration tests (`com.hms.auth.AuthenticationIntegrationTests`)
- RBAC security tests (`com.hms.rbac.RbacSecurityTest`)
- Tenant context tests (`com.hms.common.tenant.TenantContextFilterTest`)
- Domain-specific tests (IPD, Laboratory, DICOM, Patient Billing)

---

## 4. RISK ASSESSMENT

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|------------|
| Infrastructure not available in test environment | HIGH | HIGH | Provision staging PG externally; use Testcontainers if possible |
| Missing mandatory env vars (MFA key, PACS credentials) | HIGH | HIGH | Validate all HMS_* vars before deployment; checklist in Section 2 |
| Database migration failure | MEDIUM | HIGH | Run `flyway validate` on baseline V25 first; V26 seed idempotent |
| Application startup failure due to missing config | HIGH | MEDIUM | Pre-deployment config validation; fail fast on missing secrets |
| MFA not functional without encryption key | HIGH | HIGH | `HMS_SECURITY_MFA_ENCRYPTION_KEY` is mandatory — no default |

---

## 5. APPROVAL REQUEST

**Request:** Approve staging infrastructure provisioning and HMS SaaS v0.1.0-SNAPSHOT deployment to staging environment.

**Condition:** All prerequisites in Sections 2.1 and 2.3 must be satisfied before deployment begins.

**Success Criteria (for RA-002 approval grant):**
- PostgreSQL staging database provisioned and accessible
- All mandatory `HMS_*` environment variables set
- `mvn compile` BUILD SUCCESS
- `mvn test` → 733 tests, 0 failures, 0 errors
- Application starts and `/actuator/health` returns healthy
- All 8 release gates pass in staging validation checklist
- Flyway: 26/26 migrations verified, V26 as latest

**Approval Outcome:**
- [ ] **APPROVE** — Proceed with staging infrastructure provisioning and deployment
- [ ] **DEFER** — Wait until infrastructure is available; re-submit later
- [ ] **REJECT** — Cannot approve without infrastructure; revisit requirements

---

## 6. EVIDENCE REQUIRED AFTER DEPLOYMENT

After successful staging deployment, the following evidence must be compiled and attached to RA-002:

| Evidence | Source |
|----------|--------|
| `mvn compile` output (BUILD SUCCESS) | Maven build log |
| `mvn test` results (733/733 passing) | Maven test execution log |
| `flyway info` output (26/26 migrations) | Flyway validation |
| `/actuator/health` response | Application health endpoint |
| Permission catalog verification | V26__seed_permission_catalog.sql × service code review |
| Tenant isolation test results | LabResultService org/branch scoping tests |
| PACS permission code verification | PacsService × V26 catalog review |
| Smoke test suite results | Integration test execution output |

**Report generated:** 2026-10-14 (date of approval request)  
**Next review:** After staging infrastructure provisioning and deployment  
**Approval ID tracking:** RA-002 in 23_RELEASE_APPROVAL_REGISTER.md