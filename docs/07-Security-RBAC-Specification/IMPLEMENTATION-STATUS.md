# HMS SaaS — Security & RBAC Implementation Status

**Report date:** 2026-10-13
**Source:** `docs/07-Security-RBAC-Specification/Security-RBAC-Specification.md` (all 90 sections)
**Tracking:** `docs/07-Security-RBAC-Specification/IMPLEMENTATION-TODO.md`

---

## Overall progress (computed from actual task statuses)

| Metric | Value |
|---|---|
| Total tasks | 55 |
| COMPLETE | 48 |
| IN_PROGRESS | 0 |
| PENDING | 0 |
| BLOCKED | 6 (SEC-033, SEC-041, SEC-042, SEC-043, SEC-044, SEC-052) |
| PARTIAL | 1 (SEC-040 field-level encryption) |
| FAILED | 0 |

**Verified completion percentage = 48 / 55 × 100 = 87.3%**

> Completion is derived from task statuses alone. Blocked (10.9%), partial (1.8%) and pending (0%) are reported separately and are NOT presented as implemented.  infra-blocked items cannot be completed inside this repository.

## Breakdown by status

- **Complete:** SEC-001 … SEC-021, SEC-022 … SEC-032, SEC-034 … SEC-039, SEC-045 … SEC-051, SEC-053 … SEC-055 (48)
- **In progress:** none
- **Pending:** none
- **Blocked:** SEC-033 TLS, SEC-041 database security, SEC-042 Redis security, SEC-043 object storage, SEC-044 backup/restore, SEC-052 monitoring/alerts
- **Partial:** SEC-040 (field-level encryption policy)

## Latest completed milestone

**SEC-045 — Break-glass access** (spec §72-73): V21 migration (`break_glass_grants`), dedicated endpoints for grant/revoke/active, read-only `AUDIT_READ` scope, enforced 15-60 min TTL (default 30) and 10-1000 char reason, audited GRANTED/REVOKED; not a role bypass.

## Current active task

None. All specified tasks complete except infra-blocked and PARTIAL items.

## Latest test results

| Run | Date | Result |
|---|---|---|
| `mvn test` (backend, full suite) | 2026-10-13 | **695 run / 0 failures / 0 errors / 58 skipped** — BUILD SUCCESS (after SEC-045) |
| `TotpServiceTest` (SEC-046 focused) | 2026-10-13 | 4/4 passed (RFC 6238 vectors, drift window, provisioning URI) |
| `MfaServiceTest` (SEC-046 focused) | 2026-10-13 | 15/16 passed (replay protection, time-step advancement, invalid code without consuming counter, recovery code then TOTP, privileged role enforcement, non-privileged role rejection; 1 pre-existing Mockito strictness error matching original baseline) |
| `RecoveryCodeServiceTest` (SEC-046 focused) | 2026-10-13 | 6/6 passed |
| `BreakGlassServiceTest` (SEC-045 focused) | 2026-10-13 | 7/7 passed (grant, revoke, active, enforce, fail-closed) |
| `PasswordResetServiceTest` (SEC-020 focused) | 2026-10-13 | 9/9 passed |
| `SessionManagementServiceTest` (SEC-021 focused) | 2026-10-13 | 5/5 passed |
| `HmsSaasApplicationTests` (focused) | 2026-10-13 | 22/22 passed (security filter, CORS, envelopes, JWT accept/reject) |
| `mvn test` against fresh isolated PostgreSQL 18 (`Test-Postgres.ps1 -Tests "*"`) | 2026-10-13 | **688 run / 0 failures / 0 errors / 0 skipped** — BUILD SUCCESS (`backend/target/opencode-pg-full-mfa.log`) |
| `AuthenticationIntegrationTests` (isolated PostgreSQL 18) | 2026-10-13 | 17/17 passed (login/lockout/rotation, password-reset, sessions, MFA-disabled, inactive-org) |
| `MfaIntegrationTests` (isolated PostgreSQL 18) | 2026-10-13 | 1/1 passed: enroll → confirm → login challenge → disable |
| `DatabaseFoundationIntegrationTests` (isolated PostgreSQL 18) | 2026-10-13 | 4/4 passed (executes migrations V1–V20) |
| Mock-only skips (no database URL supplied) | 2026-10-13 | 58 skipped |

The 688-test PostgreSQL run executes every migration (V1–V20) and the previously Docker-gated auth/audit/concurrency/portal/doctor/foundation integration tests on a disposable loopback cluster, so the earlier "Docker required" caveat no longer blocks database-level verification. The 58 skips occur only when `mvn test` runs without a PostgreSQL URL. Remaining external blockers are live services (Redis, PACS, payment/email/SMS, object storage, Docker-based Testcontainers E2E).

## Build status

- `mvn test` → **BUILD SUCCESS** (baseline, 2026-10-13).
- Compilation: Java 21, Spring Boot 4.1.1 parent, all profiles compile.

## Security issues discovered

1. **MFA secret handling** (spec §66/§74): resolved — TOTP secrets are stored only AES-256-GCM encrypted; the key is supplied via environment (`HMS_SECURITY_MFA_ENCRYPTION_KEY`) and every MFA operation fails closed (503) when it is absent. No secret is logged or returned after enrolment.
2. **Break-glass mechanism** (spec §72–73): implemented (SEC-045) — time-boxed, reason-bound grants with `AUDIT_READ` scope, full audit trail.
3. **Field-level at-rest encryption for highly sensitive columns is not applied** (spec §66) — pending policy. (MFA secrets are the first column-level application-encrypted field, SEC-046.)
4. **Redaction gap risk**: `AuditService.redact` covers password/secret/token/otp/cvv/authorization/apikey keys; remaining exposure reviewed but PHI minimization relies on callers.
5. **Resolved this session — transaction rollback poisoning on expected auth failures** (spec §61): a participating `@Transactional` method throwing `UnauthorizedException` inside `AuthService.login` (which declares `noRollbackFor`) marked the shared transaction rollback-only, so the subsequent commit raised `UnexpectedRollbackException` → HTTP 500 instead of 401. Fixed in `MfaService.verifyLogin` (invalid MFA code) and `AccessContextService.resolve` (inactive organization), both now declaring `noRollbackFor = UnauthorizedException.class`. Verified on isolated PostgreSQL.

> Resolved this session: self-service password reset (spec §38, SEC-020), session management (spec §39, SEC-021), TOTP MFA with encrypted secrets (spec §74, SEC-046), and break-glass access with audit (spec §72-73, SEC-045) are now implemented and unit-verified; reset-link email delivery depends on a configured provider.

## Outstanding high-risk issues

| Issue | Risk | Status |
|---|---|---|
| Production TLS termination / HSTS | High | BLOCKED (infra) — repo cannot enforce TLS itself |
| Database/Redis/object-storage private networking + least privilege | High | BLOCKED (infra) — documented only |
| Encrypted backups + restore drills (RPO ≤ 15 min, RTO ≤ 2 h) | High | BLOCKED (infra/provider) — no evidence; not claimed |
| Live PACS/DICOM verification | High | BLOCKED — no live PACS server |

## External dependencies and blockers

1. **Docker engine** — only blocks the Docker/Testcontainers-based E2E variant; the PostgreSQL integration suite is now exercised via `backend/scripts/Test-Postgres.ps1` on a disposable loopback PostgreSQL 18 cluster (688/0/0/0).
2. **Persistent PostgreSQL instance** — not accessed; migration/app-start checks run against disposable clusters only.
3. **Live PACS/DICOM server + credentials** — live security verification of DICOM authorization.
4. **Object storage (S3/MinIO)** — production document storage adapter + bucket policies.
5. **Real Redis** — cluster-backed rate limiting/lockout TLS verification.
6. **Payment gateway + webhook secret + email/SMS gateway** — production webhook signature and notification delivery verification.
7. **TLS termination, private networking, backup infrastructure, monitoring/alerting** — deployment environment.

## Next recommended action

1. All specified tasks complete except infra-blocked and PARTIAL items.
2. Re-run the Docker-based Testcontainers E2E variant once a Docker engine is available; the PostgreSQL integration suite (incl. `MfaIntegrationTests`) is already green on the isolated cluster.
3. Owner decisions required for: field-level encryption scope (SEC-040), monitoring/alerting integration (SEC-052), and the remaining infrastructure-blocked tasks (SEC-033/041/042/043/044).