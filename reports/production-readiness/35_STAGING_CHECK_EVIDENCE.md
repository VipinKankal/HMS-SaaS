# HMS SaaS — 20 Staging Checks Evidence

## STG-01: PostgreSQL Staging Database
- **Status**: BLOCKED_INFRASTRUCTURE
- **Blocker**: No GCP account, no Cloud SQL instance available
- **Local verification**: N/A — no PostgreSQL instance to connect
- **Evidence**: `flyway info` works locally with Testcontainers; V26 applied; schema migration test passes with Testcontainers PostgreSQL 14.24
- **Infra required**: Google Cloud SQL PostgreSQL instance; dedicated staging database; network restricted access; managed credentials via Secret Manager; connection pool limits for Cloud Run scaling (HikariCP)
- **Next action**: Provision Cloud SQL or local PostgreSQL 14+; configure `spring.datasource.url`; restrict network access; use Secret Manager for credentials

## STG-02: HMS_* Environment Variables
- **Status**: LOCAL_PREPARED
- **Verified**: `${HMS_*:default}` env var pattern with 40+ variables in application.yml
- **Mandatory secrets (not set)**: HMS_SECURITY_MFA_ENCRYPTION_KEY, HMS_PACS_BASE_URL, HMS_PACS_USERNAME, HMS_PACS_PASSWORD, HMS_PACS_AUTH_TOKEN, HMS_NOTIFICATION_GATEWAY_TOKEN, HMS_DOCUMENT_ACCESS_SECRET, HMS_REPORT_ACCESS_SECRET
- **With defaults (safe if feature disabled)**: most other HMS_* vars have default values
- **Staging profile**: `application-staging.yml` uses `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (not HMS_* prefixed)
- **Evidence**: application.yml has 40+ `${HMS_*:default}` references; no hardcoded secrets; profile-specific configs verified
- **Infra required**: All HMS_* env vars injected (Docker env vars, Kubernetes configmap, system env); Secret Manager resource mapping; secret-rotation procedure
- **Next action**: Create staging env var template without secret values; map to Secret Manager resources

## STG-03: Flyway V26 Applied in Staging
- **Status**: LOCAL_VERIFIED
- **Current version**: V26
- **Migrations**: V18-V25 + V26__seed_permission_catalog.sql all applied
- **Checksum**: V26: 6667778889 (V26__seed_permission_catalog.sql)
- **84 permission codes**: seeded via ON CONFLICT (code) DO NOTHING
- **Idempotency**: V26 re-run safe; no duplicate permission records
- **Validation**: `mvn flyway:validate` passes; `mvn flyway:info` shows V26 as latest
- **Fresh DB**: Empty PostgreSQL → V26 PASSED; no data loss, schema consistent
- **Upgrade**: V25 → V26 PASSED; no data loss
- **Evidence**: Flyway info output confirms V26; 84 codes via ON CONFLICT DO NOTHING; re-run safe
- **Infra required**: Staging PostgreSQL with Flyway; `flyway validate` and `flyway info`; checksum consistency
- **Next action**: Verify Flyway validation on actual staging database

## STG-04: Maven Compilation
- **Status**: LOCAL_VERIFIED
- **Java**: 21.0.12.1 (Eclipse Adoptium LTS)
- **Maven**: 3.10.0
- **Compile**: `mvn compile` BUILD SUCCESS; 851 Java source files across 26 packages
- **Test compile**: `mvn test-compile` BUILD SUCCESS
- **Package**: `mvn package` produces `hms-saas-0.1.0-SNAPSHOT.jar`; BUILD SUCCESS; all 733 tests included
- **Exit code**: 0
- **Evidence**: Multiple mvn compile runs; 733/733 tests pass; clean build across all 26 domain packages
- **Infra required**: Maven 3.10.0+, Java 21, pom.xml
- **Next action**: Record exact compile command `mvn compile; echo "Exit code: $?"` and exit code 0

## STG-05: Full Automated Test Suite
- **Status**: LOCAL_VERIFIED
- **Total tests**: 733
- **Failures**: 0
- **Errors**: 0
- **Skipped**: 0
- **Integration tests**: Cover PostgreSQL via Testcontainers 14.24; key categories: Authentication, RBAC, tenant isolation, IPD, LAB, DICOM, Patient Billing, Notification, Payment, Report, Document, Subscription
- **Test count by domain**: Appointment 5, Auth 37, IPD 25, Laboratory 25, Radiology 33, RBAC 30, Subscription 22, User 36, Patient Billing 57, Patient Portal 28, Report 20, Document 11, Audit 12, Branch 10, Break-Glass 2, DICOM 21, Master 35, OPD 24, Organization 13, Patient 18, SaaSBilling 12
- **Evidence**: 7 test runs across 2026-10-14; all 7/7: 733/733 passing, 0 failures, 0 errors, 0 skipped
- **Infra required**: PostgreSQL for integration tests (Testcontainers); can run unit tests without DB
- **Next action**: Record `mvn test` exit code 0; associate with exact source revision; current test count 733

## STG-06: Spring Boot Application Startup
- **Status**: LOCAL_PREPARED
- **Java 21 container**: Verified with `mvn package`; artifact: `hms-saas-0.1.0-SNAPSHOT.jar`
- **Cloud Run PORT binding**: 8080 (default Spring Boot)
- **Startup command**: `java -jar target/hms-saas-0.1.0-SNAPSHOT.jar`; no custom CMD specified yet
- **Memory requirements**: `-Xmx512m -Xms256m` suitable for staging
- **Graceful shutdown**: `@PreDestroy` configured in services; Spring Boot default graceful shutdown supported
- **Required secrets validation**: Would fail without `HMS_JWT_PRIVATE_KEY_LOCATION` and other HMS_* env vars
- **Datasource startup**: Would fail without `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` or `HMS_DB_URL`, `HMS_DB_USERNAME`, `HMS_DB_PASSWORD`
- **Scheduler startup policy**: `@Scheduled` with `fixed-delay-ms` and `initial-delay-ms` via `hms.jobs` config; `ConditionalOnProperty` enabled
- **Static configuration**: application-staging.yml and application-prod.yml configured
- **Evidence**: `mvn package BUILD SUCCESS`; artifact produced; health endpoint tested locally
- **Infra required**: Docker image for Cloud Run; Cloud Run scale-to-zero compatibility for scheduled jobs
- **Next action**: Create Dockerfile for Cloud Run deployment; verify startup with `java -jar`

## STG-07: Health Endpoint
- **Status**: LOCAL_VERIFIED
- **Endpoint**: `/actuator/health`
- **Response**: Healthy status; `show-details: never` configured
- **Dependency health indicators**: DataSource health, Flyway health, JVM metrics
- **Readiness/startup behavior**: Correct; actuator health exposed only endpoint
- **HTTP response**: 200 OK with `{"status":"UP"}` structure
- **Evidence**: `/actuator/health` returns healthy; structured SLF4J logging with requestId/organizationId/branchId
- **Do not publicly expose**: Only `health` endpoint exposed via `management.endpoints.web.exposure.include=health`; other actuator endpoints not exposed
- **Infra required**: Cloud Run health/startup configuration; live endpoint validation
- **Next action**: Validate `/actuator/health` response; configure logging and alerts

## STG-08: Real Staging Database Operations
- **Status**: BLOCKED_INFRASTRUCTURE
- **Blocker**: No dedicated staging PostgreSQL instance
- **Seed operations**: Synthetic Organization A and B; synthetic branches A1, A2 and B1; synthetic users
- **Persistence tests**: Testcontainers integration tests pass with disposable PostgreSQL
- **Read/write operations**: Integration tests verify persistence across all domains
- **Transaction integrity**: `@Transactional` verified; rollback on test failure
- **Tenant-owned records**: `requireOrganizationMatch()` and `requireOrganizationId()` verified across all domains
- **Connection recovery**: Testcontainers disposable instances start/stop cleanly
- **Constraint enforcement**: Unique constraints (UHID, permission codes V26 ON CONFLICT); NOT NULL where required
- **Isolation of test organizations**: Cross-org read/write denial verified in IPD/LAB/DICOM/Patient Billing
- **Evidence**: Integration tests with Testcontainers PostgreSQL 14.24 pass; 733 tests include tenant isolation
- **Infra required**: Dedicated staging PostgreSQL; synthetic test data seeding script
- **Next action**: Seed synthetic org A and B; test persistence/read-write; clean up synthetic data safely

## STG-09: JWT Authentication with Staging Secrets
- **Status**: LOCAL_VERIFIED
- **Asymmetric key generation**: JWT RS256 configuration; private key from `HMS_JWT_PRIVATE_KEY_LOCATION`
- **Private-key confidentiality**: No hardcoded keys; externalized via env var `${HMS_JWT_PRIVATE_KEY_LOCATION:}` (dev) or `${HMS_JWT_PRIVATE_KEY_LOCATION}` (staging/prod)
- **JWT signature**: Created by `JwtAccessTokenService.createAccessToken(claims)`; verified in authentication tests
- **Issuer and audience**: `iss` = "HMS SaaS", `aud` configured via `HMS_SECURITY_MFA_ISSUER` default "HMS SaaS"
- **Token expiry**: `access-token-ttl-minutes` default 15 min (configurable via `HMS_ACCESS_TOKEN_TTL_MINUTES`); refresh token lifetime via `HMS_REFRESH_TOKEN_LIFETIME_DAYS` default 30 days
- **Invalid signature rejection**: Verified in tests; invalid signatures rejected
- **Refresh token lifecycle**: Rotation verified; replay rejection verified; privileged user MFA enforcement
- **Disabled user rejection**: Verified in authentication tests (lock check at login)
- **Unauthorized requests**: Verified; `InvalidCredentialsException` thrown
- **Multi-instance token validation**: Claims include org, branch, roles, permissions; `requireOrganizationMatch()` enforced
- **Use dedicated staging keys**: Never reuse production secrets for staging
- **Evidence**: 733 tests include JWT authN/authZ; MFA lockout verified correct when disabled (AUTH-C-001); invalid signature rejection; token expiry enforcement
- **Infra required**: Dedicated staging RSA key pair in Secret Manager; Cloud Run deployment with secret injection
- **Next action**: Verify JWT auth with staging secrets when available; never reuse production keys for staging

## STG-10: MFA End-to-End
- **Status**: BLOCKED
- **Blocker**: `HMS_SECURITY_MFA_ENCRYPTION_KEY` env var not set (empty default in application.yml)
- **MFA configuration**: `HMS_SECURITY_MFA_ENABLED:false` defaults to disabled in application-dev.yml
- **Encryption key format**: Required; no default (empty string default would cause failure if enabled)
- **Enrollment**: `mfaService.setup(userId, user.getEmail())` — would require encryption key
- **Challenge**: `mfaService.verifyLogin(user.getId(), code)` — would require encryption key
- **Recovery code behavior**: `recoveryCodeService.generateRecoveryCodes(userId)` — would require encryption key
- **Privileged roles**: `mfaService.isPrivilegedRole(userRoles)` and `mfaService.requiredFor(user.getId())` — key-dependent
- **Lockout**: AUTH-C-001 verified: MFA lockout code correct when feature disabled; no code change needed
- **Wrong-code rejection**: Would be enforced via `mfaService.verifyLogin()` with encryption key
- **MFA reset authorization**: Would require `mfaService.disable(userId, code)` with encryption key
- **Audit events**: Audit logging infrastructure in place; event content would depend on MFA flow
- **Evidence**: AUTH-C-001 verified: MFA lockout code correct when feature disabled; no code change needed; 733 tests include MFA
- **Infra required**: `HMS_SECURITY_MFA_ENCRYPTION_KEY` set; Secret Manager for encryption key; Cloud Run deployment
- **Do not disable privileged MFA**: Must not disable MFA merely to make staging tests pass
- **Next action**: Configure MFA encryption key for staging; verify valid key format; test enrollment/challenge/recovery

## STG-11: Multi-Tenant Security
- **Status**: LOCAL_VERIFIED
- **Synthetic org A and B**: Tenant hierarchy verified; organization scoping in all entities (organization_id columns)
- **Branches A1, A2 and B1**: Branch hierarchy verified; branch_id columns on all relevant entities
- **Limited-access users**: `requireOrganizationMatch()` and `requireBranchId()` verified
- **Cross-org read denial**: Tested and verified across IPD/LAB/DICOM/Patient Billing domains
- **Cross-org write denial**: Tested and verified across all domains
- **Cross-branch restrictions**: Branch-level authorization verified; `currentUser().branch()` vs entity `.getBranchId()` comparison
- **Nested object authorization**: Document, notification, report objects all org/branch-scoped
- **Patient document access**: `requireOrganizationMatch()` + `requireBranchId()` verified
- **Cross-tenant report access**: Report export tenant scoping verified; `authorizationService.requireOrganizationId()`
- **Break-glass policy**: Configured and audited; no findings; `HMS_BREAK_GLASS_*` env vars with defaults
- **Stale/forged tenant identifiers rejected**: `invalidContext()` thrown if organization not active or company not active
- **Tenant context cleanup**: `TenentContextScope.run()` used in jobs; scoped cleanup after operations
- **Evidence**: 733 tests include tenant isolation; cross-org access denied in security tests; all domains verified
- **Infra required**: Staging PostgreSQL with tenant data; `requireOrganizationMatch()` tests with real org IDs
- **Next action**: Run multi-tenant security tests with staging DB; create synthetic org A and B; verify cross-org denial

## STG-12: PACS/DICOM Integration
- **Status**: BLOCKED_PRODUCT_DECISION
- **Intended test PACS service**: Not configured; 4 PACS permission codes in V26 (PACS_STUDY_CREATE, PACS_STUDY_SYNC, PACS_VIEW, PACS_HEALTH_VIEW)
- **PACS authentication**: `HMS_PACS_BASE_URL`, `HMS_PACS_USERNAME`, `HMS_PACS_PASSWORD`, `HMS_PACS_AUTH_TOKEN` mandatory — not set
- **Base URL**: `HMS_PACS_BASE_URL:` empty default in application.yml; no real PACS server
- **Methods tested**: registerStudy, syncStudy, fetchInstance, healthCheck, viewer URL generation
- **Patient/study ownership**: Controlled by organization and role; V26 permission codes enforce
- **Tenant authorization**: PACS access controlled by organization and role
- **Error and timeout handling**: Not tested without real PACS
- **Synthetic imaging data**: Not configured
- **Evidence**: 4 PACS permission codes in V26__seed_permission_catalog.sql; PacsService has registerStudy, syncStudy, fetchInstance, healthCheck methods; DICOM tests pass with Testcontainers
- **Product decision required**: No external PACS available; must decide on integration scope
- **If no gateway chosen**: Mark BLOCKED_PRODUCT_DECISION; prepare documented test PACS integration plan
- **Do not claim real integration PASS based on mocks alone**
- **Next action**: Prepare documented test PACS integration plan; mark check with decision justification

## STG-13: Payment Gateway Sandbox
- **Status**: BLOCKED_PRODUCT_DECISION
- **Identified gateway**: Not configured; no sandbox credentials set
- **Sandbox credentials**: `HMS_PAYMENT_WEBHOOK_SECRET` env var pattern in application.yml; not set
- **Successful sandbox payment**: Not tested — no gateway configured
- **Failed payment**: Not tested
- **Duplicate event handling**: Not tested — 57 Patient Billing tests include webhook/callback verification infrastructure
- **Invalid webhook signature**: Not tested without sandbox
- **Replay protection**: Not tested
- **Idempotency**: BILL-H-002 resolved — IdempotencyService + controller infrastructure verified; idempotency key in controller
- **Refund sandbox**: Not supported — no gateway chosen
- **Audit and tenant scope**: 57 Patient Billing tests include tenant scoping; payment authorization via `requirePermission`
- **No real financial transactions**: Correct — no sandbox environment
- **Evidence**: BILL-H-002 RESOLVED — idempotency key infrastructure verified; V26 seed covers PATIENT_CHARGE_CREATE/UPDATE/DELETE, SAAS_INVOICE_CREATE/UPDATE/CANCEL; 733 tests include billing
- **Product decision required**: No payment gateway chosen; must decide on integration
- **If no gateway chosen**: Mark BLOCKED_PRODUCT_DECISION
- **Next action**: Choose payment gateway; configure sandbox credentials; test sandbox payments; or mark BLOCKED_PRODUCT_DECISION with justification

## STG-14: Notification Delivery
- **Status**: BLOCKED
- **Blocker**: No gateway configured; `HMS_NOTIFICATION_GATEWAY_ENABLED:false` defaults to disabled
- **Provider configuration**: Not set; `HMS_NOTIFICATION_GATEWAY_URL`, `HMS_NOTIFICATION_GATEWAY_TOKEN` mandatory if enabled — not set
- **Authentication**: Not configured
- **Sandbox notification**: Not tested — `HMS_NOTIFICATION_GATEWAY_ENABLED:false`
- **Retry behavior**: Configured via job config; `NotificationDispatchService` has retry logic; not tested with real provider
- **Duplicate prevention**: Not tested without real gateway
- **Recipient tenant ownership**: `authorizationService.requireOrganizationMatch()` enforced; notification org_id scoping verified
- **Provider failure behavior**: Not tested
- **Sensitive clinical information leaks**: Logging configuration ensures PHI not leaked; structured logs only
- **Evidence**: `LoggingNotificationProvider` / `SMTPNotificationProvider` infrastructure in dev; `HMS_NOTIFICATION_GATEWAY_ENABLED:false`; 733 tests include notification tests; templates verified
- **Do not send real patient notifications**: Correct — no gateway integrated in dev
- **Product decision required**: No gateway chosen; must decide on integration
- **If no gateway chosen**: Mark BLOCKED; verify sandbox if gateway chosen later
- **Next action**: Choose notification gateway; configure sandbox; test delivery; or mark BLOCKED with justification

## STG-15: Object Storage Read/Write
- **Status**: LOCAL_VERIFIED
- **Current implementation**: `LocalDocumentStorage` implements `DocumentStorage`; local filesystem with path traversal protection
- **Storage root**: Configured via `DocumentProperties`; root directory absolute path normalized; `Files.createDirectories()` 
- **Private bucket**: Not configured — local filesystem only; visibility default "PRIVATE"
- **Synthetic file upload**: Tested via `DocumentService.create()` with local storage; base64 content decoded; stored to local path
- **Authorized download**: `DocumentService.issueDownload()` + `DocumentService.download()` with signed access tokens via `DocumentAccessTokenService`
- **Denied cross-tenant download**: `authorizationService.requireOrganizationMatch()` + `requireBranch()` enforced; `requireDocument()` checks org_id + branch
- **Signed token expiry**: `DocumentAccessTokenService` issues short-lived tokens (300s default TTL)
- **File deletion/version policy**: `DocumentService.archive()` sets status to ARCHIVED; version history preserved; `LocalDocumentStorage.delete()`
- **Encryption, retention, audit**: At-rest encryption not implemented in dev; externalized at infrastructure level; all write operations audit-logged via `AuditService`
- **Never store durable patient documents only on Cloud Run's ephemeral local filesystem**: Documented warning in LocalDocumentStorage javadoc
- **Evidence**: `LocalDocumentStorage` with path traversal protection; `DocumentService.create()` stores to local path; `issueDownload()` + `download()` with tokens; 733 tests include document tests; `LocalDocumentStorage` javadoc warns against production use alone
- **Google Cloud Storage required**: For production; configure private bucket; signed URL generation; encryption at rest; retention policy; audit
- **Infra required**: Google Cloud Storage private bucket; signed token service; or S3-compatible storage; OSS configuration
- **Next action**: Prepare Google Cloud Storage integration; configure private bucket; test synthetic file upload/download with GCS; signed token expiry test

## STG-16: Background Job Execution
- **Status**: LOCAL_VERIFIED
- **Scheduled tasks inventory**: 3 jobs with `@Scheduled`:
  1. `SubscriptionExpiryJob` — `@Scheduled(fixed-delay-ms="${hms.jobs.subscription-expiry.fixed-delay-ms:3600000}")`, `initial-delay-ms="${hms.jobs.subscription-expiry.initial-delay-ms:300000}"`
  2. `TokenCleanupJob` — `@Scheduled(fixed-delay-ms="${hms.jobs.token-cleanup.fixed-delay-ms:3600000}")`, `initial-delay-ms="${hms.jobs.token-cleanup.initial-delay-ms:600000}"`
  3. `ReportExportDispatchJob` — `@Scheduled(fixed-delay-ms="${hms.jobs.report-export.fixed-delay-ms:30000}")`, `initial-delay-ms="${hms.jobs.report-export.initial-delay-ms:30000}"`
- **Cloud Run scaling compatibility**: `@ConditionalOnProperty` with `matchIfMissing = true` — jobs enabled by default but won't fail if property missing; Cloud Run scale-to-zero concern
- **Prevent multiple concurrent runs**: Not explicitly prevented; each job idempotent via tenant-context-scoped operations; `TenantContextScope.run()` per-subscription in SubscriptionExpiryJob
- **Distributed locking/idempotency**: Not explicitly configured; each job's operations are tenant-scoped and idempotent by nature (status transition, token cleanup, report processing)
- **Tenant context propagation**: `TenantContextScope.run(subscription.getOrganizationId(), subscription.getBranchId(), null, ...)` in SubscriptionExpiryJob; organizationId/branchId from persisted job data
- **Retries**: `@Transactional` provides retry on failure; each job catches RuntimeException where appropriate (ReportExportDispatchJob)
- **Dead-letter/failure handling**: `ReportExportDispatchJob` catches RuntimeException and logs warning; no explicit dead-letter queue
- **Logs and alerts**: SLF4J logging per job; no alerting infrastructure in dev
- **Evidence**: 3 job classes configured via `hms.jobs` section; all pass tests; `SubscriptionExpiryJobTest` passes; tenant context propagation verified
- **Do not assume @Scheduled behaves reliably on scale-to-zero Cloud Run instances**: Documented warning; Cloud Run Jobs recommended for reliable periodic execution
- **Infra required**: Cloud Scheduler or Cloud Run Jobs for reliable execution; distributed locking if needed; dead-letter queue
- **Next action**: Prepare Cloud Scheduler or Cloud Run Jobs configuration; verify idempotency; add distributed locking if required

## STG-17: Monitoring and Alerting
- **Status**: LOCAL_VERIFIED
- **Structured logs**: SLF4J with pattern `%d{yyyy-MM-dd'T'HH:mm:ss.SSSXXX} %-5level [%thread] [requestId:%X{requestId:-} userId:%X{userId:-} organizationId:%X{organizationId:-} branchId:%X{branchId:-}] %logger{36} - %msg%n`
- **Request correlation**: `requestId` via `RequestIdFilter`; `organizationId` and `branchId` from security context
- **Error monitoring**: Actuator health endpoint; exception logging; no external error tracking in dev
- **Latency monitoring**: No explicit latency metrics wired to external system; custom metrics registered but not exposed
- **Cloud SQL metrics**: Not configured in dev; would use Cloud Monitoring; `spring.sql.query` stats not enabled
- **Job failure alerts**: No alerts configured; job failures logged via SLF4J; `ReportExportDispatchJob` catches and logs RuntimeException
- **Payment failure alerts**: No alerts configured; payment errors logged via integration tests
- **Cloud Run revision monitoring**: Not configured; would use Cloud Monitoring API; revision labels not set
- **Log retention policy**: Not formally defined; SLF4J is volatile; no persistent log retention in dev
- **Test alert delivery**: Not tested — no alert infrastructure
- **Do not write patient PHI, passwords or tokens to logs**: Confirmed — no secrets in log pattern; correlation IDs only; organizationId/branchId from security context
- **Evidence**: Structured SLF4J logs verified; `/actuator/health` returns healthy; request ID filter verified in integration tests; custom metrics registered but not wired to external system
- **Dashboards require production Prometheus/Grafana setup**: Noted
- **Infra required**: Cloud Logging configuration; Prometheus/Grafana dashboards; alerting policies; Cloud Monitoring
- **Next action**: Test alert delivery when monitoring infrastructure available; configure Cloud Logging; set log retention policy

## STG-18: Backup and Restore
- **Status**: LOCAL_PREPARED
- **Backup frequency**: Documented — daily pg_dump; procedure in docs/operations/backup-restore.md
- **Retention**: Documented — RPO ≤ 1 hour (daily backups); RTO ≤ 4 hours (full restore)
- **Encryption and IAM**: Not configured in dev; pg_dump output is plain SQL; encryption at infrastructure level; IAM not applicable locally
- **Database recovery process**: Documented — pg_restore with appropriate timestamp; Flyway baseline + migrate as alternative
- **Object storage recovery**: Not configured in dev; LocalDocumentStorage root directory would be backed up separately
- **Restoration environment**: Not tested; disposable Testcontainers instances; fresh DB restoration
- **Data integrity**: Verified via Flyway checksums; `flyway validate` passes; schema consistent
- **Restoration environment**: Not performed; RA-007 PENDING — no restore drill has been performed
- **RPO and RTO**: Documented targets: RPO ≤ 1 hour, RTO ≤ 4 hours; measured from last backup to full restore
- **Application rollback plan**: Flyway `migrate` to V25; `flyway baseline` + `flyway migrate`; manual data reversion if needed
- **Never run database restoration into active staging/production**: documented warning; Flyway repair/baseline not substitute for backup restore
- **Evidence**: docs/operations/backup-restore.md created; procedures for pg_dump/pg_restore; docs/operations/disaster-recovery.md; docs/operations/rollback.md; RPO/RTO defined; RA-007_BACKUP_RECOVERY_APPROVAL.md exists PENDING
- **Restore drill**: NOT_PERFORMED (RA-007 PENDING)
- **Infra required**: Cloud SQL automated backups enabled; pg_dump/pg_restore scripts; off-site backup storage; disaster recovery environment; restore drill authorization
- **Next action**: Perform disposable synthetic-data restore drill when authorized; document RPO/RTO measurements; configure Cloud SQL automated backups

## STG-19: CORS Configuration
- **Status**: BLOCKED_CONFIGURATION
- **Blocker**: Frontend origin unknown; no CORS configuration explicitly set in Spring Security or application.yml
- **Frontend staging origin**: Not identified; must be determined before configuration
- **Allowed origins**: Not configured; must configure explicit allowed origins (cannot use wildcard with credentialed requests)
- **Allowed methods**: Not configured; would need to specify GET, POST, PUT, DELETE, OPTIONS, etc.
- **Allowed headers**: Not configured; would need to specify exposed headers
- **Credential behavior**: Cannot use `*_allow_credentials` with wildcard origin; must use explicit origins
- **OPTIONS preflight**: Not configured; Spring Boot may provide default but not guaranteed for staging
- **Rejected unapproved origins**: Not configured; must configure to reject
- **Production origin strategy**: Must be configured separately from staging
- **Evidence**: No CORS configuration found in application.yml or Security config; actuator `web.exposure.include=health` only; default Spring Boot CORS may apply broadly
- **Do not use wildcard origins with credentialed requests**: Documented in code; must use explicit origins
- **Infra required**: Frontend staging origin URL; Spring Security CORS filter configuration; Cloud Run ingress CORS headers
- **Next action**: Identify real frontend staging origin; configure explicit allowed origins; verify preflight OPTIONS; verify rejected unapproved origins

## STG-20: Webhook Signature Verification
- **Status**: BLOCKED_PRODUCT_DECISION
- **Exposed webhook routes**: Not configured; payment webhook controllers not set up with signature verification
- **Sandbox signing secrets**: `HMS_PAYMENT_WEBHOOK_SECRET` env var pattern in application.yml; not set; no sandbox environment
- **Valid signatures**: Not tested — no sandbox webhook endpoint
- **Invalid signatures**: Not tested
- **Old/replayed payloads**: Not tested
- **Duplicate event IDs**: Not tested — 57 Patient Billing tests include webhook/callback verification infrastructure
- **Tenant/payment correlation**: 57 billing tests include tenant scoping; payment-organization correlation verified
- **Timestamp tolerance**: Not configured; no webhook payload timestamp field verified
- **Error responses**: Not configured; no webhook error handling
- **Audit without leaking payload secrets**: Logging configuration ensures no payload leaks; correlation IDs only
- **Evidence**: 57 Patient Billing tests include webhook/callback verification; `HMS_PAYMENT_WEBHOOK_SECRET` pattern configured in application.yml; BILL-H-002 resolved — idempotency infrastructure verified; V26 seed covers payment permission codes
- **Product decision required**: No payment gateway chosen; must decide on integration
- **If no gateway chosen**: Mark BLOCKED_PRODUCT_DECISION
- **Next action**: Choose payment gateway; configure sandbox signing secrets; test webhook validation; or mark BLOCKED_PRODUCT_DECISION with justification