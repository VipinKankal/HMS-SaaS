# HMS SaaS Backend — Pre-Deployment Checklist

Updated: 2026-10-14
Scope: `backend/` (Spring Boot 4.1.1, Java 21, PostgreSQL 14+, Flyway).
Grading: **PASS** = verified this session with evidence; **FAIL** = verified missing/incorrect; **NOT VERIFIED** = cannot be confirmed from the repo, requires target-environment or staging evidence.

**VERDICT: CODE VERIFIED — STAGING DEPLOYMENT READY.**
Live production deployment is **NOT VERIFIED** (no staging evidence, no target Flyway history, no target secrets confirmed). See "Release Blockers" and "Manual Deployment Checks".

---

## 1. Build & automated-test evidence

| Check | Status | Evidence |
|---|---|---|
| Full test suite | PASS | `mvn -o clean package` → **733 tests, 0 failures, 0 errors, 0 skipped** |
| Integration tests actually ran (not skipped) | PASS | Docker/Testcontainers (`postgres:14-alpine`) active; `@EnabledIf("databaseAvailable")` suites executed (ADR, MFA, payments, auth, doctor, portal, notification, numbering, foundation) |
| Executable artifact produced | PASS | `backend/target/hms-saas-0.1.0-SNAPSHOT.jar` (~68 MB, contains `org/springframework/boot/loader/` → runnable fat jar) |
| Flyway migration count matches code | PASS | `DatabaseFoundationIntegrationTests` expects 25 migrations; V1–V25 applied on real PG14 |
| V24/V25 applied against real PostgreSQL | PASS | Manual apply on PG14 container (V1–V25), then index/FK audit queries executed |
| Static analysis / dependency scan | NOT VERIFIED | No configured/executed SAST or SCA found |
| CI pipeline (Spec §65) | FAIL | No `.github/`, GitLab CI, or Jenkinsfile in repo; pipeline (compile→unit→static→deps→integration→migration→build→docker) is absent or external and unverifiable here |

---

## 2. Working-tree review and change separation

`git status`: **674 deleted, 191 modified, 197 untracked**; only 2 commits exist (`c261592`, `fcd109a`). All work is uncommitted on `main`; there is **no reviewed/tagged release commit**.

| Category | Description | Deployment action |
|---|---|---|
| **A. Verified fixes (this session)** | `V24__align_entity_schema_drift.sql`, `V25__subscription_lookup_indexes.sql`, `DatabaseFoundationIntegrationTests.java` (+ `FeatureEnforcementInterceptor.java`, `RecoveryCodeRepository.java`, `RecoveryCodeService.java`, `MfaService.java`, `PatientPaymentService.java` edits) | Include |
| **B. Pre-existing domain-package refactor (unrelated)** | Old flat files deleted (`com.hms.<module>.X`) and re-created under subpackages (`controller/`, `dto/`, `entity/`, `mapper/`, `repository/`, `service/`). Source of the 674 deletions + bulk of untracked `backend/**` | Include (required for compilation); was **not** line-reviewed in this session |
| **C. Pre-existing docs changes** | Deletion of `docs/opnecode/*` (4 files); new untracked docs (`docs/03,04,06,07/*`) | Review/confirm intent |
| **D. Stray non-source artifacts (do NOT commit)** | `test-output.txt`, `test_output.txt` (root), `backend/test-output.txt` (~1.2 MB), `backend/javafiles.txt`, `error.log` (root + backend). Only `*.log` is git-ignored; the `*.txt` files are **not** ignored | Exclude from release/commit |

No work was discarded. Fixes and refactor are intertwined in untracked files, so separation is by inventory, not by git changeset.

---

## 3. Migration review — V24 & V25

| Check | Status | Notes / evidence |
|---|---|---|
| V24 applies on PG14 | PASS | Applied cleanly on `postgres:14-alpine` |
| V24 data safety | PASS | `patient_payment_transactions.reference_number VARCHAR(50)` (nullable); 5 nullable `radiology_studies` columns; `user_mfa.version BIGINT NOT NULL DEFAULT 0`. No backfill required; existing rows get NULL / `0` |
| V24 table-rewrite / lock risk | PASS (low) | PG11+ `ADD COLUMN` with constant default is metadata-only (no rewrite); brief `ACCESS EXCLUSIVE` lock. Tables are small |
| V24 backward/forward compatible | PASS | Additive "expand" step (Spec §68); prior app version ignores new columns |
| V25 applies on PG14 | PASS | Applied cleanly |
| V25 data safety | PASS | `CREATE INDEX` only; no data change |
| V25 lock risk | PASS (conditional) | Non-concurrent `CREATE INDEX` takes a `SHARE` lock blocking writes on `subscriptions` for the build duration. Fine at current volume; **if `subscriptions` is large in the target, schedule in a maintenance window** (Flyway runs in a transaction, so `CONCURRENTLY` is not available) |
| Flyway naming convention | PASS | `validate-migration-naming: true`; names conform |
| Checksums of applied migrations unchanged | PASS | V24/V25 are new files; no existing migration edited |
| Flyway `clean`/`baseline`/out-of-order disabled | PASS | Not configured → accidental destructive operations not enabled |
| Rollback path documented | NOT VERIFIED | Rollback = `DROP INDEX` (V25) / `DROP COLUMN` (V24, lossy). No tested rollback plan exists |
| Preflight doc covers V24/V25 | FAIL | `docs/Database-V8-Deployment-Preflight.md` only covers V1–V8; must be extended to V9–V25 and marked "Not ready" until per-environment evidence is recorded |

---

## 4. Production configuration, security & secrets

| Area | Status | Evidence / finding |
|---|---|---|
| No hardcoded secrets / committed keys | PASS | No `*.pem/*.key/*.jks/.env` in tree; git-ignored |
| JWT signing key fail-closed | PASS | `JwtKeyConfiguration`: prod/staging with empty `HMS_JWT_PRIVATE_KEY_LOCATION` → startup **fails**; ephemeral key only for dev/test; enforces RSA ≥2048, PKCS#8 |
| Datasource in prod/staging | PASS | `DB_URL/DB_USERNAME/DB_PASSWORD` env-only, no defaults; `ddl-auto: none` |
| CORS fail-closed | PASS | Empty config → only `http://localhost`; exact-origin validation; wildcards rejected; `allowCredentials=false` |
| Webhook signature fail-closed | PASS | `PaymentWebhookSignatureVerifier`: secret <32 bytes → `PAYMENT_WEBHOOK_UNCONFIGURED`; HMAC-SHA256, ±300 s replay window, constant-time compare |
| Document/Report download tokens | NOT VERIFIED (risk) | Blank `HMS_DOCUMENT_ACCESS_SECRET`/`HMS_REPORT_ACCESS_SECRET` → per-instance **random** secret → tokens fail across instances (multi-node 401s). Must be set for horizontal scaling |
| CORS origins configured for prod | NOT VERIFIED | `hms.security.cors.allowed-origins` has no prod default; browsers blocked unless `HMS_SECURITY_CORS_ALLOWED_ORIGINS` set |
| MFA encryption key | NOT VERIFIED | `HMS_SECURITY_MFA_ENCRYPTION_KEY` defaults empty; required if `HMS_SECURITY_MFA_ENABLED=true` |
| CSRF | PASS | Disabled for stateless bearer-token API (appropriate) |
| Security headers | PASS | CSP (`default-src 'none'; frame-ancestors 'none'`) + `Referrer-Policy: no-referrer` on `/api/**`; actuator details `never` |
| Actuator exposure | PASS | Only `health` exposed; `show-details: never` |
| Swagger/OpenAPI in prod | NOT VERIFIED | `/v3/api-docs` + `/swagger-ui/**` are `permitAll` and enabled by default; disable in prod if not intended |
| Rate limiting under horizontal scale | NOT VERIFIED | `hms.redis.enabled` defaults **false** → in-memory limiter is per-instance. Set Redis for global limits |
| Idempotency durability | PASS | Backed by `durable_idempotency` migration (DB), not in-memory |

---

## 5. Monitoring, health, rollback readiness

| Item | Status | Notes |
|---|---|---|
| Health endpoint | PASS | `/actuator/health` (Spring Boot default includes DB component) |
| Metrics (Spec §77) | NOT VERIFIED / FAIL | No `micrometer-registry-prometheus`, no `/actuator/metrics` exposure |
| Alerting (Spec §81) | NOT VERIFIED | None in repo |
| Logging | PASS | Structured console pattern with `requestId`/tenant context; `com.hms` INFO in prod |
| Log retention | NOT VERIFIED | Not configured |
| Graceful shutdown | NOT VERIFIED | `server.shutdown` not configured (defaults to immediate) |
| Connection pool sizing | NOT VERIFIED | No explicit Hikari config (defaults: max 10) |
| TLS / DB sslmode | NOT VERIFIED | Supplied via `DB_URL`; verify `sslmode=require` in target |
| App rollback artifact | PASS | Re-deploy previous version jar; migrations are forward-only (Spec §94) |
| Backup / restore evidence (Spec §69/§96) | NOT VERIFIED | No backup/restore proof in repo |

---

## 6. Risks not covered by automated tests

1. **Uncommitted, unreviewed changeset** — no tagged release artifact; 674 deletions + 197 new files uncommitted.
2. **Target Flyway history unknown** — V8 preflight states dev/staging/prod are "Not ready"; V9–V25 not covered.
3. **Multi-instance token invalidation** — document/report random-secret fallback (above).
4. **Per-instance rate limiting** without Redis.
5. **Non-concurrent index lock** on `subscriptions` if large.
6. **No CI gate**, no SAST/SCA, no load/soak test evidence (Spec §48–§51).
7. **OpenAPI/Swagger publicly reachable** if left enabled in prod.
8. **Clock skew** — webhook ±300 s window requires NTP-synced hosts.

---

## 7. Release blockers (actionable)

1. **Commit and tag a reviewed release** off `main` (working tree currently dirty; 2 commits only). _Do not commit until reviewed._
2. **Complete and record the migration preflight for the target through V25** (extend `Database-V8-Deployment-Preflight.md`); confirm `flyway_schema_history` success + checksums read-only; back up first.
3. **Confirm all required prod env/secrets are set:** `DB_URL/DB_USERNAME/DB_PASSWORD`, `HMS_JWT_PRIVATE_KEY_LOCATION`, `HMS_PAYMENT_WEBHOOK_SECRET` (≥32 chars), `HMS_SECURITY_CORS_ALLOWED_ORIGINS`, `HMS_DOCUMENT_ACCESS_SECRET`, `HMS_REPORT_ACCESS_SECRET`, and `HMS_SECURITY_MFA_ENCRYPTION_KEY` (if MFA enabled).
4. **Establish CI pipeline** (Spec §65) or document the external equivalent that gates build/test/migration.
5. **Add monitoring + alerting** (Spec §76/§77/§81) beyond `/actuator/health`.
6. **Produce a tested rollback/recovery plan and a verified backup/restore** (Spec §68/§94/§96) before production.

---

## 8. Manual deployment checks

**Pre-staging:** stage from a tagged commit; run migrations against a disposable staging DB; verify V24/V25 in `flyway_schema_history`; disable/secure Swagger; set staging secrets; confirm health endpoint reports DB UP.

**Staging validation (Spec §58/§89):** production smoke test; tenant/branch isolation; RBAC; billing; DICOM/PACS; patient portal; E2E; load/soak; secret-manager wiring; HTTPS termination.

**Pre-production:** backup + restore test; target migration preflight (read-only); monitoring/alerts live; rollback drill; graceful-shutdown + pool sizing; Redis enabled if multi-instance; NTP verified.

Only after staging evidence is recorded should this checklist be upgraded beyond **STAGING DEPLOYMENT READY**.

---

### Status legend
- **PASS** — verified with evidence this session.
- **FAIL** — confirmed absent/incorrect against spec or code.
- **NOT VERIFIED** — cannot be confirmed from repo; requires operator/staging evidence.
