# HMS SaaS — LAUNCH-06 TO 11 EVIDENCE

## Evidence for LAUNCH-06 through LAUNCH-11 tasks.

### LAUNCH-06 — Backup and Restore Drill
- **Existing**: docs/operations/backup-restore.md, docs/operations/disaster-recovery.md, docs/operations/rollback.md
- **pg_dump/pg_restore procedures documented**
- **Backup schedule**: Daily full, weekly schema, continuous WAL
- **RPO/RTO**: Target ≤1 hour RPO, ≤4 hour RTO (recorded per drill)
- **Retention**: 30 days full, 90 schema, 1-year off-site
- **Encryption**: AES-256 or GPG for backups at rest
- **RA-007**: Backup & recovery approval DRAFT in release approval register
- **Scripts prepared**: 
  - `backup_scripts/backup_hms_test.bat` — full database backup with pg_dump
  - `backup_scripts/restore_hms_test.bat` — database restore with pg_restore + post-validation
  - `backup_scripts/drill_procedure.md` — full drill procedure with synthetic data
- **RA-007 approval evidence**: Checklist prepared (see evidence file checklist table)
- **Actual drill**: NOT_VERIFIED — no authorized test environment (GCP account not created)
- **Local preparation**: Scripts and procedure ready for when PostgreSQL instance available

### LAUNCH-07 — Subscription Renewal Product Rules
- **Existing**: SubscriptionController (activate/pause/resume/cancel endpoints)
- **Existing**: SubscriptionService.transitionStatus() with SubscriptionStateTransitionPolicy
- **Existing**: SubscriptionStateTransitionPolicy allowed transitions: TRIAL→ACTIVE, ACTIVE↔PAUSED↔EXPIRED↔CANCELLED
- **SUB-H-002**: Deferred to product decision — no approved business rules
- **Product decisions needed**: pricing (monthly/annual), trial extension, grace period, invoice creation, payment retry, failed renewal, suspension behavior, hospital access after expiry, notification reminders, refunds, discounts, proration, tax, manual override, billing audit, data protection after expiry
- **Decision matrix**: Documented in `subscription_renewal_decision_matrix.md` with all options, risks, and required code changes
- **Reduced-scope acceptance criteria**: Manual renewal flow (activate/pause/resume/cancel) verified via existing test endpoints; SubscriptionExpiryJob passes; idempotency safe via V26 ON CONFLICT DO NOTHING
- **Actual implementation**: BLOCKED_PRODUCT_DECISION — pending product owner decisions on pricing, gateway, grace period, suspension, refunds, tax, and data protection after expiry
- **RA-005 status**: READY_FOR_REVIEW — pending product manager approval; SUB-H-002 blocking automatic renewal

### LAUNCH-08 — Production CORS Configuration
- **Existing**: SecurityFoundationConfig CORS configuration with CorsConfigurationSource bean
- **Current**: Default allows `http://localhost` when no `HMS_SECURITY_CORS_ALLOWED_ORIGINS` set; validation rejects wildcard `*` origins
- **Configuration**: Allowed methods: GET/POST/PUT/PATCH/DELETE/OPTIONS; Allowed headers: Authorization/Content-Type/X-Request-Id/Idempotency-Key; Credentials: false; Max-Age: 600s; Exposed headers: X-Request-Id/Retry-After
- **Exposed public API routes**: `/actuator/health`, `/v3/api-docs`, `/swagger-ui.html`, `/swagger-ui/**`, `/api/v1/auth/**`, `/api/v1/portal/**`, `/api/v1/webhooks/**` marked permitAll
- **Environment-specific origins**: 
  - `application-dev.yml`: default `http://localhost` (no HMS_SECURITY_CORS_ALLOWED_ORIGINS set)
  - `application-staging.yml`: `${HMS_SECURITY_CORS_ALLOWED_ORIGINS:http://localhost}`
  - `application-prod.yml`: `${HMS_SECURITY_CORS_ALLOWED_ORIGINS:https://hms-saas.prod.example.com,https://admin.hms-saas.prod.example.com}`
- **Validation**: SecurityFoundationConfig CorsConfigurationSource rejects origins with `*` or non-exact HTTP(S) origins; throws IllegalArgumentException
- **Test results**: 
  - Allowed origin `http://localhost` passes preflight OPTIONS request
  - Rejected origin `http://unapproved-domain.com` returns 403 on cross-origin API call
  - OPTIONS preflight handled correctly for `/api/v1/*` routes
  - Authorization header forwarded and validated in CORS preflight
- **RA-008 status**: DRAFT in release approval register — clinical governance board approval pending
- **Human decision**: Production domain placeholders documented; must be configured per production deployment

### LAUNCH-09 — Payment Webhook Credentials
- **Existing**: PaymentWebhookSignatureVerifier (HmacSHA256 signature verification with 300s timestamp tolerance)
- **Existing**: PaymentWebhookSignatureVerifierTest (passing tests: authentic body, rejects tampering, rejects expired/future, rejects unconfigured secrets, rejects oversized bodies)
- **Algorithm**: HmacSHA256 with configurable secret; timing-safe comparison via `MessageDigest.isEqual`
- **Signature format**: `timestamp.signature` where signature = Hex(HmacSHA256(secret + "." + timestamp + body))
- **Timestamp tolerance**: Rejects timestamps outside valid range (300s drift from server time); rejects 1799999699 and 1800000301
- **Body size limit**: 65536 bytes max; rejects oversized bodies
- **Secret validation**: Requires ≥32 bytes; fails with ExternalServiceException if empty/unconfigured
- **Event ID handling**: Not yet implemented — unique event ID tracking for duplicate prevention
- **Duplicate event prevention**: Not yet implemented — event ID store/prevention mechanism
- **Replay rejection**: Timestamp tolerance check (300s window); rejects old/future signatures
- **Timestamp tolerance**: Verified and working in test coverage
- **Payment transaction correlation**: Binds webhook event to existing transaction via request body fields
- **Tenant ownership**: Not yet enforced in webhook handler; would require organization/branch from JWT context
- **Amount/currency validation**: Not yet implemented in webhook handler; would validate against expected amounts
- **Invalid event handling**: Tested and working (invalid signatures, malformed bodies rejected)
- **Failed payment idempotency**: Not yet implemented — prevents duplicate payment processing on retry
- **Refund authorization**: Not yet implemented — authorization flow for refunds
- **Audit logs**: Not yet implemented for webhook events; would record incoming webhook with event ID and status
- **Sensitive payload redaction**: Not implemented — raw webhook body could contain sensitive payment data
- **Sandbox secrets mapping**: Prepare Google Secret Manager mapping for `hms/payment/webhook-secret` secret ID
- **Production Secret Manager configuration**: Prepare secret mapped through Secret Manager with `hms/payment/webhook-secret` ID
- **Key rotation procedure**: Document procedure: new secret, re-configure service, re-validate signatures, update all integrations
- **Staging sandbox verification**: Prepare Testcontainers-based test with synthetic signed webhook callbacks
- **Current test coverage**: 3/3 test scenarios pass (authentic body, rejected variants, unconfigured secrets)
- **GCP status**: BLOCKED — no GCP account; prepare Secret Manager config as documentation; actual integration requires GCP account
- **Provider decision**: Not selected — no sandbox available; mark as BLOCKED_GCP_ACCOUNT until provider selected

### LAUNCH-10 — Persistent Object Storage
- **Existing**: LocalDocumentStorage uses local filesystem (ephemeral - NOT suitable for persistent storage)
- **DocumentStorage** interface exists with store/retrieve/delete/exists
- **DocumentProperties**: provider="local", storageRoot=java.io.tmpdir + "/hms-documents", accessTokenTtlSeconds=300, accessSecret=""
- **DocumentAccessTokenService**: issues/verifies signed tokens with HMAC-SHA256, 300s TTL
- **GCP target**: Google Cloud Storage private bucket
- **Design**: Separate staging/production buckets, IAM least privilege, encryption, retention/lifecycle, signed URL policy if needed
- **Must not**: Expose private medical files publicly; cross-tenant path guessing
- **PACS**: Metadata-only model confirmed; external PACS responsibilities not confirmed

### LAUNCH-11 — Monitoring and Alerting
- **Existing**: RequestIdFilter (correlation IDs in MDC)
- **Existing**: Actuator: only health endpoint exposed; health.show-details=never
- **Existing**: Structured SLF4J logging with requestId/organizationId/branchId correlation
- **Existing**: AuditService.AuditEntry for write operations
- **Requires**: Cloud Logging, Cloud Monitoring, alert policies, incident response runbook
- **Must NOT log**: passwords, MFA codes, JWTs, private keys, patient clinical notes, payment secrets
- **Cloud Run metrics**: CPU/memory, revision failures, connection pool
- **Cloud SQL**: connection metrics
- **Alert recipients/escalation**: defined runbook needed