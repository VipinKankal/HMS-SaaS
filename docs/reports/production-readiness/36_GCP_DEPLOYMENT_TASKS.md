# HMS SaaS — Google Cloud Deployment Tasks

## GCP Account Status
- **Account**: NOT CREATED — owner does not have a GCP account
- **Project ID**: NOT INVENTORIED — cannot invent a GCP project ID
- **Billing**: NOT ENABLED — cannot enable billing without an account
- **Status**: BLOCKED_GCP_ACCOUNT — all infrastructure-dependent checks blocked until GCP account is created

## Required GCP Services (for when account is created)

### 1. Cloud SQL PostgreSQL
- **Purpose**: Staging and production PostgreSQL database
- **Region**: Must choose appropriate region; consider `europe-west1` or `us-central1`
- **Version**: PostgreSQL 14 or compatible
- **Configuration**:
  - Instance name: `hms-staging-db` (staging), `hms-prod-db` (production)
  - Root password: managed via Secret Manager
  - Networks: Restricted to Cloud Run VPC connector or authorized networks
  - Backup: Automated daily backup enabled
  - Storage: SSD; size appropriate for workload (e.g., 10GB minimum)
  - Connection pool: HikariCP limits tuned for Cloud Run scaling (max 10-20 connections)

### 2. Secret Manager
- **Purpose**: Store all HMS_* secrets securely
- **Secret names and values**:
  - `hms/mfa-encryption-key` — `HMS_SECURITY_MFA_ENCRYPTION_KEY` (mandatory, no default)
  - `hms/payment-webhook-secret` — `HMS_PAYMENT_WEBHOOK_SECRET`
  - `hms/pacs-auth-token` — `HMS_PACS_AUTH_TOKEN` (mandatory — no default)
  - `hms/pacs-username` — `HMS_PACS_USERNAME` (mandatory — no default)
  - `hms/pacs-password` — `HMS_PACS_PASSWORD` (mandatory — no default)
  - `hms/pacs-base-url` — `HMS_PACS_BASE_URL` (mandatory — no default)
  - `hms/notification-gateway-token` — `HMS_NOTIFICATION_GATEWAY_TOKEN` (mandatory if gateway enabled)
  - `hms/notification-gateway-url` — `HMS_NOTIFICATION_GATEWAY_URL` (mandatory if gateway enabled)
  - `hms/document-access-secret` — `HMS_DOCUMENT_ACCESS_SECRET` (mandatory)
  - `hms/report-access-secret` — `HMS_REPORT_ACCESS_SECRET` (mandatory)
  - `hms/jwt-private-key` — `HMS_JWT_PRIVATE_KEY_LOCATION` (private key in PEM format)
  - `hms/redis-password` — `HMS_REDIS_PASSWORD` (mandatory if Redis enabled)
  - `hms/redis-token` — HMAC token for Redis authentication
  - `hms/break-glass-default-ttl` — `HMS_BREAK_GLASS_DEFAULT_TTL_MINUTES` default 30
  - `hms/rate-limit-default-limit` — `HMS_RATE_LIMIT_DEFAULT_LIMIT` default 100
  - `hms/rate-limit-default-window` — `HMS_RATE_LIMIT_DEFAULT_WINDOW_SECONDS` default 60

### 3. Cloud Run
- **Purpose**: Application hosting; stateless request processing
- **Configuration**:
  - Service name: `hms-saas-staging` (staging), `hms-saas-prod` (production)
  - Region: Same as Cloud SQL instance
  - Memory: `-Xmx512m -Xms256m`; auto-scaling min 0, max 100
  - CPU: 1 core minimum; 2 cores recommended
  - Concurrency: 80 requests per instance (default); adjust based on load
  - Scale-to-zero: Enabled; **critical** — @Scheduled jobs DO NOT scale reliably; use Cloud Run Jobs
  - Port: 8080 ( Spring Boot default); Cloud Run manages PORT env var
  - Health endpoint: `/actuator/health` must return 200 OK
  - Startup probe: `/actuator/health`; must be healthy before accepting traffic
  - Termination grace period: 30 seconds minimum for `@PreDestroy`

### 4. Cloud Run Jobs
- **Purpose**: Reliable periodic execution of background jobs (STG-16)
- **Job configuration**:
  - `SubscriptionExpiryJob`: daily/every-8h execution
  - `TokenCleanupJob`: every-6h execution
  - `ReportExportDispatchJob`: every-30s execution
- **Docker image**: Same base image as Cloud Run service
- **Execution environment**: `run job` command; not scale-to-zero; reliable
- **Dead-letter handling**: Configure via `--retry-count` and `--max-retry-duration`
- **Idempotency**: Already implemented in job logic; Cloud Run Jobs guarantees at-least-once execution

### 5. Cloud Storage
- **Purpose**: Object storage for patient documents and reports (STG-15)
- **Bucket name**: `hms-saas-staging-docs` (staging), `hms-saas-prod-docs` (production)
- **Location**: `europe-west1` or `us-central1` (same region as Cloud SQL for latency)
- **Default storage class**: `Standard`; set `BucketPolicyOnly` for IAM control
- **IAM**: `storage.objectAdmin` for service account; `storage.objectViewer` for read access
- **Bucket policy**: Private bucket; no public access; signed URLs for download
- **Encryption**: Customer-managed encryption key (CMEK) optionally; Google-managed encryption default
- **Retention policy**: Configure if compliance requires; default is infinite retention
- **Signed URL expiry**: 24h maximum; typically 15min-1h for document access

### 6. Cloud Scheduler
- **Purpose**: Trigger Cloud Run Jobs for background execution (STG-16)
- **Job schedule**: Cron expressions; every 6h, 8h, 30s as needed
- **Target**: Cloud Run Job service; `--region`, `--project`, `--job`
- **Retention**: Configure retry policy; dead-letter topic if needed
- **Integration**: Publishes message to Cloud Pub/Sub or directly invokes Cloud Run Job

### 7. Cloud Logging
- **Purpose**: Structured log collection and alerting (STG-17)
- **Integration**: Spring Boot SLF4J auto-logs to Cloud Logging
- **Correlation IDs**: `requestId` header propagated via `X-Request-Id`; custom `organizationId`, `branchId`
- **Log retention**: Configure retention policy (30 days minimum; 1 year for compliance)
- **Alerting**: Cloud Monitoring alerts on error rates, latency, Cloud SQL metrics, job failures

### 8. Cloud Monitoring / Dashboards
- **Metrics**: Custom application metrics registered; exposed via Actuator; graphed in Grafana/Prometheus
- **Alert policies**: Error budget, latency SLOs, Cloud SQL utilization, job failure rates, revision monitoring

### 9. VPC Connector (Optional)
- **Purpose**: Private connectivity between Cloud Run and Cloud SQL without public IP
- **Subnet**: Existing VPC subnet in same region as Cloud SQL
- **IP ranges**: Reserve /28 or larger; must not overlap with other VPC traffic

## Infrastructure-as-Code Preparation

### Terraform Scripts (to prepare, not execute)
- `main.tf`: GCP provider; Cloud Run service; Cloud SQL instance; Secret Manager secrets
- `variables.tf`: All configurable variables with defaults
- `outputs.tf`: Deployed service URL; database connection strings; secret names
- `cloudsql.tf`: Cloud SQL PostgreSQL instance configuration
- `secretmanager.tf`: Secret Manager secret resources
- `run.tf`: Cloud Run service and job configuration
- `storage.tf`: Cloud Storage bucket configuration

### Dockerfile (to create, not build yet)
- Base: `eclipse-temurin:21-jre` (minimal for production) or `maven:3.10.0-jdk-21` (for build)
- Copy: `target/hms-saas-0.1.0-SNAPSHOT.jar`
- Entrypoint: `java -jar hms-saas-0.1.0-SNAPSHOT.jar`
- Cloud Run: `ENTRYPOINT []`; `CMD ["java", "-jar", "hms-saas-0.1.0-SNAPSHOT.jar"]`
- Environment variables: All `HMS_*` vars mapped to secret manager references
- Health check: `/actuator/health`
- Liveness probe: Same as health
- Startup probe: Same as health

### Cloud Build Configuration
- `cloudbuild.yaml`: Cloud Build steps for CI/CD
  - `mvn package` → produce JAR
  - `docker build` → push to Artifact Registry
  - `gcloud run deploy` → deploy to Cloud Run
  - Secret injection from Secret Manager

## Cost/Budget Checklist (estimate, not provisioned)
- Cloud SQL PostgreSQL: ~$15-30/month (db-t1-small, 10GB storage)
- Cloud Run: ~$5-20/month (low traffic; scale-to-zero saves cost)
- Secret Manager: ~$0.06/secret/month + data operations
- Cloud Storage: ~$2-5/month (low document volume)
- Cloud Scheduler: ~$3-10/month (cron jobs every few hours/hours)
- Cloud Monitoring: ~$5-15/month (ingested logs, custom metrics)
- **Estimated total**: ~$30-80/month for staging environment

## Manual Account Creation Steps (owner to execute)
1. Create Google Cloud account
2. Enable billing (set spending limit if needed)
3. Create new GCP project: `hms-saas-staging` or `hms-saas-prod`
4. Enable APIs: Cloud SQL, Cloud Run, Secret Manager, Cloud Storage, Cloud Scheduler, Cloud Logging, Cloud Monitoring, Artifact Registry
5. Create Cloud SQL PostgreSQL instance (version 14+)
6. Create Secret Manager secrets with all HMS_* values
7. Create Cloud Run service and Cloud Run Jobs
8. Create Cloud Storage bucket for documents
9. Create Cloud Scheduler jobs for background execution
10. Configure VPC Connector if private connectivity needed
11. Deploy application with proper environment variable injection
12. Run Flyway migration on Cloud SQL; verify V26 applied
13. Test application startup; validate /actuator/health
14. Run staging validation checklist per 21_STAGING_EXECUTION_PLAN.md