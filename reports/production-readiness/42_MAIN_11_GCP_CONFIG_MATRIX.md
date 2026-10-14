# HMS SaaS — GCP Configuration Matrix (Phase 1: LAUNCH-01 to LAUNCH-05)

## Google Cloud Platform Configuration Summary
**Target region**: asia-south1 (Mumbai), subject to availability, legal approval, and cost  
**Project status**: Not yet created (GCP account not created as of 2026-10-14)  
**Cloud SQL**: Not yet provisioned  
**Artifact Registry**: Not yet configured  
**Cloud Build**: Not yet configured  
**Secret Manager**: Not yet configured  
**Cloud Storage**: Not yet configured  
**Cloud Scheduler**: Not yet configured  
**Redis**: Not yet provisioned (optional, HMS_REDIS_ENABLED defaults to false)  

## 1. GCP SERVICE MAP

| GCP Service | Purpose | Status | Notes |
|-------------|---------|--------|-------|
| Cloud SQL PostgreSQL | Primary database | NOT_PROVISIONED | Target: asia-south1; separate staging/prod instances |
| Artifact Registry | Container image storage | NOT_CONFIGURED | For `hms-saas-0.1.0-SNAPSHOT` artifact |
| Cloud Run | Application hosting | NOT_DEPLOYED | Modular monolith JAR; can run on any JVM container |
| Cloud Build | CI/CD pipeline | NOT_CONFIGURED | Pipeline: build, test, package, Flyway validate |
| Secret Manager | Secret storage | NOT_CONFIGURED | HMS_* secrets: JWT key, MFA encryption, webhook, PACS, document/report |
| Cloud Storage | Object storage | NOT_CONFIGURED | If PACS images stored; backup repository |
| Cloud Scheduler | Scheduled jobs | NOT_CONFIGURED | Cron-based: token cleanup, report export, subscription expiry |
| Cloud Scheduler | Redis scheduler | NOT_CONFIGURED | If HMS_REDIS_ENABLED=true |
| Cloud Monitoring | Monitoring & alerts | NOT_CONFIGURED | Dashboards; alert escalation |
| Cloud Logging | Log aggregation | NOT_CONFIGURED | Structured SLF4J correlation IDs |
| Cloud Scheduler | Scheduler service | NOT_CONFIGURED | Job execution coordination |

## 2. SECRET MANAGER MAPPING

### Secret mappings for GCP deployment:
| Secret ID | HMS Variable | Type | Rotation | Notes |
|-----------|-------------|------|----------|-------|
| `hms/jwt/private-key` | `HMS_JWT_PRIVATE_KEY_LOCATION` | RS256 private key (PKCS#8) | Manual; generated locally, uploaded | Must be unencrypted; ≥2048 bits |
| `hms/mfa/encryption-key` | `HMS_SECURITY_MFA_ENCRYPTION_KEY` | AES-256-GCM key | Manual; 256-bit | Mandatory; no default; MFA fails closed if missing |
| `hms/payment/webhook-secret` | `HMS_PAYMENT_WEBHOOK_SECRET` | HMAC secret | Manual | Mandatory; no default; webhook signature verification |
| `hms/pacs/base-url` | `HMS_PACS_BASE_URL` | String URL | None | Mandatory; PACS server base URL |
| `hms/pacs/username` | `HMS_PACS_USERNAME` | String | None | Mandatory; PACS authentication username |
| `hms/pacs/password` | `HMS_PACS_PASSWORD` | String | None | Mandatory; PACS authentication password |
| `hms/pacs/auth-token` | `HMS_PACS_AUTH_TOKEN` | String | None | Mandatory; PACS authentication token |
| `hms/document/access-secret` | `HMS_DOCUMENT_ACCESS_SECRET` | String | None | Mandatory; document access signing |
| `hms/report/access-secret` | `HMS_REPORT_ACCESS_SECRET` | String | None | Mandatory; report access signing |
| `hms/notification/gateway-token` | `HMS_NOTIFICATION_GATEWAY_TOKEN` | String | None | If `HMS_NOTIFICATION_GATEWAY_ENABLED=true` |
| `hms/redis/password` | `HMS_REDIS_PASSWORD` | String | None | If `HMS_REDIS_ENABLED=true` and Redis requires auth |

### Secret Manager API usage example:
```java
// Access secret from Secret Manager
String privateKey = SecretManagerServiceAccessor.getSecret("hms/jwt/private-key");
// MFA encryption key
String mfaKey = SecretManagerServiceAccessor.getSecret("hms/mfa/encryption-key");
// Payment webhook secret
String webhookSecret = SecretManagerServiceAccessor.getSecret("hms/payment/webhook-secret");
// PACS credentials
String pwBaseUrl = SecretManagerServiceAccessor.getSecret("hms/pacs/base-url");
String pwUser = SecretManagerServiceAccessor.getSecret("hms/pacs/username");
String pwPass = SecretManagerServiceAccessor.getSecret("hms/pacs/password");
String pwToken = SecretManagerServiceAccessor.getSecret("hms/pacs/auth-token");
```

## 3. CLOUD SQL CONFIGURATION

### Target configuration (asia-south1 region):
| Parameter | Value | Notes |
|-----------|-------|-------|
| Database region | asia-south1 (Mumbai) | Subject to availability and legal approval |
| Database name | hms_staging (staging); hms_production (production) | Separate instances |
| Connection type | Private (Private IPv4 + Cloud SQL Auth Proxy) | Preferred; no public IP |
| Pymax_connections | 100 | Hikari maxPoolSize: 20 (conservative) |
| Backup retention | 30 days | Daily pg_dump to Cloud Storage |
| Point-in-time recovery (PITR) | Enabled | ≥1 day retention |
| Charset | UTF-8 | Required for international support |
| Collation | en_IN.UTF-8 | Default; may need utf8_general_ci |
| Maintenance window | Mondays 02:00-03:00 | Optional; legal approval may override |

### Cloud SQL Auth Proxy configuration:
```bash
# Start Cloud SQL Auth Proxy for private connectivity
cloud-sql-proxy \
  --socket=/cloudsql \
  --credential-file=/secrets/cloud-sql-adj-creds.json \
  --region=asia-south1
```

### Connection pool sizing vs Cloud Run:
| Cloud Run Instance Count | Recommended Hikari maxPoolSize | Rationale |
|--------------------------|--------------------------------|-----------|
| 1 | 20 | Conservative; one connection per instance minimum |
| 2-5 | 30-40 | Accommodates modest scaling |
| 10+ | 50+ | Heavy load; ensure DB connection limit not exceeded |
| Max DB connections | 150 | PostgreSQL default max_connections; set < 100 |

### Cloud Run instance scaling vs DB connection limits:
- **Important**: Each Cloud Run instance has its own JVM process → separate connection pool
- **Recommendation**: maxPoolSize ≤ 50 per instance; use min/max instances to manage load
- **Connection budget**: maxPoolSize × instanceCount ≤ 150 (safety margin from DB max_connections)
- **Alternative**: Use Cloud SQL Proxy connection pooling (built-in; limits apply)

## 4. CLOUD RUN CONFIGURATION

### Required Cloud Run settings:
| Setting | Value | Notes |
|---------|-------|-------|
| Memory | 1GB minimum | Minimum for production; may need 2GB+ |
| CPU | 1 vCPU minimum | Minimal; scale based on load |
| Maximum instances | 100+ | Scale as needed; ensure DB connection budget |
| Timeout | 300 seconds (5 min) | Max request timeout; adjustable |
| VPC Connector | Required | For private Cloud SQL connectivity |
| Service account | Cloud SQL Auth Proxy service account | For private DB connectivity |
| Environment variables | All HMS_* + spring profiles | Must be set at deployment |

### Dockerfile for Cloud Run:
```dockerfile
FROM eclipse-temurin:21-jre-alpine as builder
WORKDIR /app
COPY build/libs/hms-saas-0.1.0-SNAPSHOT.jar app.jar
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/app.jar app.jar
ENV spring_profiles_active=staging
ENV spring_datasource_url=jdbc:postgresql://...
ENV HMS_JWT_PRIVATE_KEY_LOCATION=...
# ... all HMS_* env vars
ENTRYPOINT ["java", "-Xms512m", "-Xmx1g", "-jar", "app.jar"]
```

### Health check endpoints:
- `/actuator/health` — exposed (minimum); returns healthy status
- Custom: `/hms/health` — not configured; could add if needed

## 5. CLOUD STORAGE CONFIGURATION (Optional)

### If PACS images stored in Cloud Storage:
| Parameter | Value | Notes |
|-----------|----iliate | |
| Bucket name | `hms-pacs-images-asia-south1` | Bucket naming: global DNS |
| Region | asia-south1 | Same region as deployment |
| Encryption | Google-managed | Default; meets most requirements |
| Retention policy | 7-30 days | Per jurisdiction requirements |
| Object lifecycle | Auto-delete after N days | Configurable |

### Cloud Storage API access:
```java
// Access bucket via Spring Cloud GCS
@Value("${hms.document.provider:local}")
String documentProvider;
// If cloud: Bucket bucket = StorageOptions.getDefaultBucket();
// Download: blob.getContentAsBytes()
// Upload: blob.createFrom(ByteString.copyFrom(data), ContentType.get(contentType))
```

## 6. RISING CONFIGURATION FOR DISabled FEATURES

### When features disabled (default state):
| Feature | HMS Variable | Default | Effect |
|---------|-------------|---------|--------|
| MFA | `HMS_SECURITY_MFA_ENABLED` | false | MFA disabled; `MfaService.enabled()` returns false |
| Redis | `HMS_REDIS_ENABLED` | false | Redis auto-configured disabled |
| Notification gateway | `HMS_NOTIFICATION_GATEWAY_ENABLED` | false | Notification worker disabled |
| PACS | `HMS_PACS_PROVIDER` | generic | PACS enabled (code-level) but no real server |

### GCP resource savings when features disabled:
- Redis not provisioned (optional)
- Notification gateway not configured (no Twilio/SendGrid)
- PACS images not stored in Cloud Storage (if metadata-only model)
- Cloud Scheduler jobs reduced (only enabled ones: token cleanup, report export, subscription expiry)

## 5. PRODUCTION BLOCKERS — GCP-SPECIFIC

| Blocker | Status | Required Action | Owner | Effort |
|---------|--------|----------------|-------|--------|
| GCP account not created | BLOCKED_GCP_ACCOUNT | Create GCP project/account; approve legal entity | Infra team | 1 day |
| Cloud SQL not provisioned | BLOCKED_CONFIGURATION | Provision staging/prod Cloud SQL instances (asia-south1) | DBA | 1 day |
| Secret Manager not configured | BLOCKED_CONFIGURATION | Create secret mappings for all mandatory HMS_* secrets | Security | 0.5 day |
| Artifact Registry not configured | BLOCKED_CONFIGURATION | Initialize repository; configure Cloud Build pipeline | DevOps | 0.5 day |
| Cloud Run not deployed | BLOCKED_CONFIGURATION | Deploy artifact with all HMS_* env vars | DevOps | 1 day |
| Cloud Scheduler not configured | DEFERRED | Set up cron jobs for scheduled jobs (token cleanup, report export, subscription expiry) | DevOps | 0.5 day |
| Cloud Monitoring not configured | DEFERRED | Set up dashboards and alert escalation | Operations | 1-2 days |
| Cloud Logging not configured | DEFERRED | Enable correlation ID tracing from API to audit log | Operations | 0.5 day |
| Data residency jurisdiction unconfirmed | BLOCKED_HUMAN_APPROVAL | Legal counsel confirms data storage location | Legal | 1-2 weeks |
| Clinical governance not approved | BLOCKED_HUMAN_APPROVAL | RA-003/RA-008 sign-off required | Clinical Lead | 1-2 weeks |
| Legal compliance not approved | BLOCKED_HUMAN_APPROVAL | RA-004/RA-006 sign-off required | Legal Counsel | 1-2 weeks |
| Product pricing rules deferred | BLOCKED_HUMAN_APPROVAL | SUB-H-002 product decision required | Product | 1-2 weeks |

## 6. GCP CONFIG MATRIX — ENVIRONMENT COMPARISON

| Variable | staging | production | dev |
|----------|---------|------------|-----|
| `spring.profiles.active` | `staging` | `prod` | `dev` (default) |
| `spring.datasource.url` | Real Cloud SQL URL | Real Cloud SQL URL | `HMS_DB_URL` |
| `spring.datasource.username` | DB_USERNAME | DB_USERNAME | `HMS_DB_USERNAME` |
| `spring.datasource.password` | DB_PASSWORD | DB_PASSWORD | `HMS_DB_PASSWORD` |
| `HMS_JWT_PRIVATE_KEY_LOCATION` | Secret Manager path | Secret Manager path | Empty default → ephemeral key |
| `HMS_SECURITY_MFA_ENABLED` | May be `true` | May be `true` | false (default) |
| `HMS_SECURITY_MFA_ENCRYPTION_KEY` | Mandatory | Mandatory | Empty default → fails closed |
| `HMS_PACS_*` | Mandatory if enabled | Mandatory if enabled | Defaults (empty) |
| `HMS_NOTIFICATION_GATEWAY_TOKEN` | Optional | Optional | false (disabled) |
| `HMS_REDIS_ENABLED` | Optional | Optional | false (default) |
| `spring.profiles.default` | dev (base) | dev (base) | dev (default) |

## 7. CLOUD RUN ENVIRONMENT VARIABLE TEMPLATE

```bash
# Mandatory (must set for any deployment)
export HMS_PAYMENT_WEBHOOK_SECRET="real-secret-here"
export HMS_SECURITY_MFA_ENCRYPTION_KEY="encryption-key-here"
export HMS_JWT_PRIVATE_KEY_LOCATION="secrets-manager-path://hms/jwt/private-key"
export HMS_PACS_BASE_URL="https://pacs.example.local"
export HMS_PACS_USERNAME="hms_service_user"
export HMS_PACS_PASSWORD="hms_service_pwd"
export HMS_PACS_AUTH_TOKEN="pacs-auth-token-value"
export HMS_DOCUMENT_ACCESS_SECRET="doc-access-secret-value"
export HMS_REPORT_ACCESS_SECRET="report-access-secret-value"

# Feature-gated (required if feature enabled)
export HMS_SECURITY_MFA_ENABLED="true"
export HMS_SECURITY_MFA_ISSUER="HMS SaaS"
export HMS_SECURITY_MFA_REQUIRED_ROLES="SUPER_ADMIN,COMPANY_ADMIN,HOSPITAL_OWNER,HOSPITAL_ADMIN"
export HMS_NOTIFICATION_GATEWAY_ENABLED="false"
export HMS_NOTIFICATION_GATEWAY_URL="https://gateway.example.com"
export HMS_NOTIFICATION_GATEWAY_TOKEN=""  # only if enabled
export HMS_REDIS_ENABLED="false"
export HMS_REDIS_HOST="redis.example.local"  # only if enabled
export HMS_REDIS_PORT="6379"  # only if enabled
export HMS_REDIS_PASSWORD=""  # only if auth required
export HMS_RATE_LIMIT_DEFAULT_LIMIT="100"
export HMS_RATE_LIMIT_DEFAULT_WINDOW_SECONDS="60"
export HMS_BREAK_GLASS_DEFAULT_TTL_MINUTES="30"
export HMS_BREAK_GLASS_MIN_TTL_MINUTES="1"
export HMS_BREAK_GLASS_MAX_TTL_MINUTES="60"
export HMS_ACCESSIBLE_ROLES=""

# Configurable with defaults
export HMS_REFRESH_TOKEN_LIFETIME_DAYS="30"
export HMS_ACCESS_TOKEN_TTL_MINUTES="60"
export HMS_PASSWORD_MIN_LENGTH="8"
export HMS_PASSWORD_REQUIRE_UPPERCASE="false"
export HMS_PASSWORD_REQUIRE_LOWERCASE="true"
export HMS_PASSWORD_REQUIRE_DIGIT="true"

# Cloud Run / GCP
export spring_profiles_active="staging"
export spring_datasource_url="jdbc:postgresql://asia-south1-sql-proxy:5432/hms_staging"
```

---
**GCP configuration matrix last updated**: 2026-10-14  
**Project status**: GCP account not yet created  
**Next action**: Create GCP project; provision Cloud SQL; configure Secret Manager; deploy to Cloud Run  
**Region**: asia-south1 (Mumbai) — subject to availability, legal approval, and cost