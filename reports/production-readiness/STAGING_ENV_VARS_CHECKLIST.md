# HMS SaaS — Staging Environment Variables Checklist

**Purpose:** Ready-to-copy checklist of all `HMS_*` environment variables required for staging deployment.
**Source:** 21_STAGING_EXECUTION_PLAN.md §1.1 — Environment variables
**Status:** DRAFT — To be populated with actual values before deployment
**Profile:** `spring.profiles.active=staging`

---

## 1. MANDATORY — No Default Values

| Variable | Category | Required | Default | Notes |
|----------|----------|----------|---------|-------|
| `HMS_PAYMENT_WEBHOOK_SECRET` | Payment | YES | — | No default; mandatory for webhook signature verification |
| `HMS_SECURITY_MFA_ENCRYPTION_KEY` | MFA | YES | — | **MANDATORY — No default**; symmetric key for MFA token encryption |
| `HMS_PACS_BASE_URL` | PACS/DICOM | YES | — | No default; PACS server base URL |
| `HMS_PACS_USERNAME` | PACS/DICOM | YES | — | No default; PACS authentication username |
| `HMS_PACS_PASSWORD` | PACS/DICOM | YES | — | No default; PACS authentication password |
| `HMS_PACS_AUTH_TOKEN` | PACS/DICOM | YES | — | No default; PACS authentication token |
| `HMS_DOCUMENT_ACCESS_SECRET` | Document | YES | — | Mandatory; secret for document access signing |
| `HMS_REPORT_ACCESS_SECRET` | Report | YES | — | Mandatory; secret for report access signing |

---

## 2. MANDATIFIC IF FEATURE ENABLED

| Variable | Category | Required If | Default | Notes |
|----------|----------|-------------|---------|-------|
| `HMS_SECURITY_MFA_ENABLED` | MFA | If MFA feature active | false | Boolean; enable/disable MFA feature |
| `HMS_SECURITY_MFA_ISSUER` | MFA | If `HMS_SECURITY_MFA_ENABLED=true` | "HMS SaaS" | MFA issuer identifier |
| `HMS_SECURITY_MFA_REQUIRED_ROLES` | MFA | If MFA enabled | — | Comma-separated roles that require MFA |
| `HMS_BREAK_GLASS_DEFAULT_TTL_MINUTES` | Break-glass | — | 15 | Default break-glass session TTL in minutes |
| `HMS_BREAK_GLASS_MIN_TTL_MINUTES` | Break-glass | — | 1 | Minimum TTL in minutes |
| `HMS_BREAK_GLASS_MAX_TTL_MINUTES` | Break-glass | — | 60 | Maximum TTL in minutes |
| `HMS_NOTIFICATION_GATEWAY_ENABLED` | Notification | If notification gateway active | false | Boolean; enable/disable notification gateway |
| `HMS_NOTIFICATION_GATEWAY_URL` | Notification | If `HMS_NOTIFICATION_GATEWAY_ENABLED=true` | — | No default; notification service endpoint |
| `HMS_NOTIFICATION_GATEWAY_TOKEN` | Notification | If `HMS_NOTIFICATION_GATEWAY_ENABLED=true` | — | No default; auth token for gateway |
| `HMS_REDIS_ENABLED` | Redis | If Redis caching active | false | Boolean; enable/disable Redis |
| `HMS_REDIS_HOST` | Redis | If `HMS_REDIS_ENABLED=true` | localhost | Redis host |
| `HMS_REDIS_PORT` | Redis | If `HMS_REDIS_ENABLED=true` | 6379 | Redis port |
| `HMS_REDIS_PASSWORD` | Redis | If `HMS_REDIS_ENABLED=true` and Redis requires auth | — | No default; Redis authentication password |
| `HMS_RATE_LIMIT_DEFAULT_LIMIT` | Rate limiting | — | 100 | Default rate limit count per window |
| `HMS_RATE_LIMIT_DEFAULT_WINDOW_SECONDS` | Rate limiting | — | 60 | Rate limit window duration in seconds |

---

## 3. CONFIGURABLE WITH DEFAULTS

| Variable | Category | Default | Notes |
|----------|----------|---------|-------|
| `HMS_REFRESH_TOKEN_LIFETIME_DAYS` | Auth | 30 | Refresh token lifetime in days |
| `HMS_ACCESS_TOKEN_TTL_MINUTES` | Auth | 60 | Access token time-to-live in minutes |
| `HMS_PASSWORD_MIN_LENGTH` | Security | 8 | Minimum password length |
| `HMS_PASSWORD_REQUIRE_UPPERCASE` | Security | false | True/false policy enforcement |
| `HMS_PASSWORD_REQUIRE_LOWERCASE` | Security | true | True/false policy enforcement |
| `HMS_PASSWORD_REQUIRE_DIGIT` | Security | true | True/false policy enforcement |
| `HMS_ACCESSIBLE_ROLES` | RBAC | — | Comma-separated roles with access |

---

## 4. PRODUCTION PROFILE VARIABLES (Also Required for Staging)

| Variable | Category | Notes |
|----------|----------|-------|
| `spring.datasource.url` | Database | JDBC connection string to staging PostgreSQL; format: `jdbc:postgresql://host:port/db_name` |
| `spring.redis.host` | Redis | If `HMS_REDIS_ENABLED=true` |
| `spring.redis.port` | Redis | If `HMS_REDIS_ENABLED=true` |
| `spring.profiles.active` | Profile | `staging` (set via `spring.profiles.active=staging` in application.yml or command line) |
| `management.endpoints.web.exposure.include` | Actuator | `health` (minimum); can add `info`, `metrics` as needed |

---

## 5. CHECKLIST — Ready-to-Use Format

Copy this format and fill in actual values before deployment. Can be used as shell env var export commands or Docker/Kubernetes config:

```bash
# MANDATORY — No defaults
export HMS_PAYMENT_WEBHOOK_SECRET="changeme-but-replace-with-real-secret"
export HMS_SECURITY_MFA_ENCRYPTION_KEY="changeme-but-replace-with-real-encryption-key"
export HMS_PACS_BASE_URL="https://pacs.example.local"
export HMS_PACS_USERNAME="hms_service_user"
export HMS_PACS_PASSWORD="hms_service_pwd"
export HMS_PACS_AUTH_TOKEN="hms_pacs_auth_token_value"
export HMS_DOCUMENT_ACCESS_SECRET="doc_access_secret_value"
export HMS_REPORT_ACCESS_SECRET="report_access_secret_value"

# MANDATIFIC IF FEATURE ENABLED
export HMS_SECURITY_MFA_ENABLED="true"
export HMS_SECURITY_MFA_ISSUER="HMS SaaS"
export HMS_SECURITY_MFA_REQUIRED_ROLES="ROLE_IPD,ROLE_LAB,ROLE_RAD"
export HMS_BREAK_GLASS_DEFAULT_TTL_MINUTES="30"
export HMS_BREAK_GLASS_MIN_TTL_MINUTES="1"
export HMS_BREAK_GLASS_MAX_TTL_MINUTES="60"
export HMS_NOTIFICATION_GATEWAY_ENABLED="false"  # or "true" if configured
export HMS_NOTIFICATION_GATEWAY_URL=""  # only if enabled
export HMS_NOTIFICATION_GATEWAY_TOKEN=""  # only if enabled
export HMS_REDIS_ENABLED="false"  # or "true" if configured
export HMS_REDIS_HOST="redis.example.local"  # only if enabled
export HMS_REDIS_PORT="6379"  # only if enabled
export HMS_REDIS_PASSWORD=""  # only if enabled + auth required
export HMS_RATE_LIMIT_DEFAULT_LIMIT="100"
export HMS_RATE_LIMIT_DEFAULT_WINDOW_SECONDS="60"

# CONFIGURABLE WITH DEFAULTS
export HMS_REFRESH_TOKEN_LIFETIME_DAYS="30"
export HMS_ACCESS_TOKEN_TTL_MINUTES="60"
export HMS_PASSWORD_MIN_LENGTH="8"
export HMS_PASSWORD_REQUIRE_UPPERCASE="false"
export HMS_PASSWORD_REQUIRE_LOWERCASE="true"
export HMS_PASSWORD_REQUIRE_DIGIT="true"

# PRODUCTION PROFILE
export spring_datasource_url="jdbc:postgresql://staging-db.example.local:5432/hms_staging"
export spring_profiles_active="staging"
```

---

## 6. VALIDATION BEFORE DEPLOYMENT

Run these checks before starting the application:

| Check | Command | Expected |
|-------|---------|----------|
| All mandatory vars set | `env | grep ^HMS_` | All 15+ mandatory vars present (no empty values) |
| No placeholder secrets | `env | grep changeme` | No `changeme` strings in HMS_* vars |
| Database reachable | `psql $SPRING_DATASOURCE_URL` | Connection successful |
| Redis reachable (if enabled) | `redis-cli -h $HMS_REDIS_HOST -p $HMS_REDIS_PORT ping` | PONG response |
| Application compile | `mvn compile` | BUILD SUCCESS |
| Test suite | `mvn test` | 733 tests, 0 failures, 0 errors, 0 skipped |
| Flyway validation | `mvn flyway:validate` | 26/26 migrations verified; V26 as latest |

---

## 7. DOCKER / KUBERNETES INJECTION

For Docker deployment, add to `docker run` or `docker-compose.yml`:

```bash
# Example docker run
docker run -e HMS_PAYMENT_WEBHOOK_SECRET="..." \
  -e HMS_SECURITY_MFA_ENCRYPTION_KEY="..." \
  -e HMS_PACS_BASE_URL="..." \
  -e HMS_SECURITY_MFA_ENABLED="true" \
  -e HMS_SECURITY_MFA_ISSUER="HMS SaaS" \
  -e HMS_RATE_LIMIT_DEFAULT_LIMIT="100" \
  -e spring_profiles_active="staging" \
  hms-saas:0.1.0-SNAPSHOT
```

For Kubernetes, add to Deployment `spec.template.spec.containers.env`:

```yaml
env:
- name: HMS_PAYMENT_WEBHOOK_SECRET
  value: "..."
- name: HMS_SECURITY_MFA_ENCRYPTION_KEY
  value: "..."
- name: HMS_PACS_BASE_URL
  value: "..."
- name: spring_profiles_active
  value: "staging"
# ... other HMS_* vars as needed
```

---

## 8. RECOMMENDED ORDER FOR POPULATION

1. **Start with minimal viable set** — Mandatory vars only (15 items above)
2. **Enable features incrementally** — Add `HMS_SECURITY_MFA_ENABLED=true` and config if MFA needed
3. **Add PACS/DICOM** — If radiology integration required
4. **Add Redis** — If caching needed (performance optimization)
5. **Add notification gateway** — If Twilio/SendGrid or other gateway configured
6. **Add rate limiting** — If request throttling required
7. **Validate full suite** — Run `mvn test` and `flyway validate` after each addition

**Report generated:** 2026-10-14  
**Next action:** Populate with actual values; validate via `mvn compile` and `mvn test`; then deploy to staging per 21_STAGING_EXECUTION_PLAN.md.