# HMS SaaS — Next Development Roadmap

**Generated**: 2026-10-14  
**Based on**: Complete verification of 26 domains, 733 tests passing, 61 active findings (16 critical/high)

---

## SECTION A — CURRENT PROJECT STATE

### What Is Complete
- **All 26 domains implemented** with controllers, services, repositories, entities
- **733 automated tests passing** (0 failures, 0 errors, 0 skipped) including Testcontainers integration tests
- **25 Flyway migrations** validated; Hibernate schema validation passes
- **Core security**: JWT auth, MFA, RBAC, tenant isolation (org/branch), break-glass, audit logging
- **Business workflows**: Patient→Appointment→OPD→Clinical→Billing, Patient→IPD→Bed→Discharge, Lab/Radiology orders→results→reports
- **Clean production build** with executable fat JAR (~68 MB)

### What Is Incomplete / Unverified
| Area | Status | Details |
|------|--------|---------|
| Subscription expiry/renewal | ❌ Not implemented | No worker, no auto-invoicing |
| PACS/DICOM storage | ⚠️ Metadata only | No C-STORE SCP, HTTP bridge mocked |
| Multi-instance readiness | ⚠️ Partial | No distributed locks, report tokens random per JVM |
| Cross-tenant master data | ❌ Defective | ServiceMaster/Department list reads all orgs |
| Permission seed data | ❌ Missing | Fresh DB unusable without manual inserts |
| Monitoring/alerting | ❌ Not configured | Only `/actuator/health` exposed |

### What Prevents Production Deployment
1. **No permission seed migration** — fresh deployments fail all `requirePermission` checks
2. **Document token secret defaults to random** — breaks multi-instance
3. **No CI/CD pipeline** — no automated deployment validation
4. **No tested backup/restore/rollback** — operational risk
5. **No production secrets verified** — JWT key, webhook secrets, CORS origins

---

## SECTION B — IMMEDIATE RELEASE BLOCKERS

| ID | Priority | Domain | Defect / Gap | Evidence | Required Fix | Est. Effort |
|----|----------|--------|--------------|----------|--------------|-------------|
| RBAC-BLOCK-001 | P0 | rbac | No permission seed data | Grep: no migration inserts permissions | Add V26 migration with full permission catalog | S |
| DOC-BLOCK-001 | P0 | document | `HMS_REPORT_ACCESS_SECRET` / `HMS_DOCUMENT_ACCESS_SECRET` default to random | `application.yml:69`, `DocumentAccessTokenService:35-37` | Require in prod profile; document required env vars | XS |
| AUTH-BLOCK-001 | P0 | auth | MFA disabled blocks privileged roles | `MfaService.isPrivilegedRole` fixed but default `enabled=false` | Set `hms.security.mfa.enabled=true` in prod; document | XS |
| TENANT-BLOCK-001 | P0 | master | ServiceMaster/Department list = cross-tenant read | `ServiceMasterService.list()` no org filter | Add org filter + branch validation | S |
| SAAS-BLOCK-001 | P1 | saasbilling | Invoice create lacks idempotency | `SaasInvoiceController` has header but service no natural key | Add client-provided idempotency key to service | M |
| SUB-BLOCK-001 | P1 | subscription | No expiry worker | `SubscriptionAccessPolicy` enforces at read only | Create scheduled job for ACTIVE→EXPIRED transitions | M |
| OPS-BLOCK-001 | P1 | ops | No CI/CD pipeline | No `.github/workflows` or Jenkinsfile | Add GitHub Actions: build, test, security scan, docker build | M |
| OPS-BLOCK-002 | P1 | ops | No backup/restore tested | No scripts, no DR documentation | Document pg_dump/pg_restore procedure; test quarterly | L |

---

## SECTION C — NEXT DEVELOPMENT PHASES

### PHASE 0 — Release Blockers (Must Fix Before Any Deployment)
| Task | Dependencies | Acceptance |
|------|--------------|------------|
| Add permission seed migration (V26) | — | Fresh DB + `mvn flyway:migrate` → all `requirePermission` pass |
| Fix document/report token secrets for prod | — | `application-prod.yml` sets secrets; multi-instance tokens work |
| Enable MFA for privileged roles in prod config | — | `application-prod.yml` has `hms.security.mfa.enabled=true` |
| Fix master data cross-tenant reads | — | `ServiceMasterService.list()` filters by org; tests verify |
| Add invoice idempotency key to SaaS billing | — | Duplicate create with same key returns existing invoice |
| Implement subscription expiry worker | — | ACTIVE subscriptions auto-transition to EXPIRED daily |
| Add CI/CD pipeline | — | GitHub Actions runs on PR: compile, test, security scan |
| Document backup/restore procedure | — | `docs/operations/backup-restore.md` with tested steps |

### PHASE 1 — Backend Completion (Functional Gaps)
| Task | Dependencies | Acceptance |
|------|--------------|------------|
| Add subscription renewal workflow | PHASE 0 (expiry worker) | Auto-invoice generation 30 days before period end; webhook for payment |
| Implement PACS C-STORE SCP or document external bridge | — | DICOM files received and stored; metadata linked |
| Add distributed scheduler locks (ShedLock) | PHASE 0 (multi-instance) | No duplicate job runs across instances |
| Fix Patient domain nullable tenant columns | DB migration (V27) | `patients.organization_id` NOT NULL; sub-entities get org/branch |
| Fix Appointment/OPD nullable tenant columns | DB migration (V27) | `appointments`, `opd_visits` org/branch NOT NULL |
| Fix DoctorProfile tenant columns | DB migration (V27) | Add `organization_id`, `branch_id` denormalized |
| Fix Clinical entities tenant columns | DB migration (V27) | Add denormalized org/branch to consultations, diagnoses, prescriptions, notes |
| Fix PatientBilling nullable tenant columns | DB migration (V27) | `patient_bills` org/branch NOT NULL |
| Implement Patient domain permission checks | — | `PATIENT_VIEW/CREATE/UPDATE` enforced on all endpoints |
| Implement IPD permission model | — | `IPD_VIEW/CREATE/UPDATE/DELETE` on all endpoints |
| Add notification RBAC | — | `NOTIFICATION_VIEW/CREATE/MANAGE` on all endpoints |
| Add report export retry with backoff | — | Failed exports retry 3x with exponential backoff |

### PHASE 2 — API & Frontend Integration
| Task | Dependencies | Acceptance |
|------|--------------|------------|
| Stabilize API contracts for Phase 1 domains | PHASE 1 complete | No breaking changes for 30 days; Swagger accurate |
| Implement frontend auth flow (login, MFA, refresh, branch select) | PHASE 0 | Frontend can authenticate and maintain session |
| Implement Patient/Appointment/OPD/Clinical/Doctor UI | PHASE 1 | CRUD + state transitions work end-to-end |
| Implement Lab/Radiology UI | PHASE 1 | Order → Result → Report workflow |
| Implement Patient Billing UI | PHASE 1 | Bill create, payment, refund, receipt |
| Implement IPD UI | PHASE 1 | Admission, bed assignment, discharge |
| Implement Organization/Branch/Company admin UI | PHASE 0 | Tenant admin can manage hierarchy |
| Implement Subscription/Feature UI | PHASE 0 | Plan selection, feature matrix, status |

### PHASE 3 — Operational Hardening
| Task | Dependencies | Acceptance |
|------|--------------|------------|
| Add Prometheus metrics + Grafana dashboards | PHASE 0 | JVM, HTTP, DB, business metrics visible |
| Add structured logging + correlation IDs | — | All logs have requestId; searchable in ELK/Loki |
| Configure alerting (PagerDuty/Slack) | — | Critical alerts: DB down, error rate >5%, disk >80% |
| Implement rate limiting on all write endpoints | — | `RateLimitProperties` covers all mutating routes |
| Add database connection pool tuning | — | HikariCP config for expected load; tested under load |
| Implement graceful shutdown | — | SIGTERM drains requests; 30s timeout |
| Add load testing baseline | PHASE 2 | k6/Gatling script: 1000 concurrent users, <500ms p95 |

### PHASE 4 — Production Launch Preparation
| Task | Dependencies | Acceptance |
|------|--------------|------------|
| Migration rehearsal on staging (V1→V25) | PHASE 0 | Zero-downtime migration validated; rollback tested |
| Production secrets injected (Vault/SealedSecrets) | PHASE 0 | No secrets in config; rotation documented |
| Penetration test (OWASP API Top 10) | PHASE 2 | No critical/high findings |
| Load/soak test (24h) | PHASE 3 | No memory leaks; error rate <0.1% |
| Runbook documentation | PHASE 3 | All failure scenarios have runbook |
| Go/no-go checklist sign-off | All above | Stakeholder approval |

### PHASE 5 — Post-Launch Improvements
| Task | Priority | Notes |
|------|----------|-------|
| Subscription entitlement caching (PERF-003) | Low | Only with guaranteed invalidation |
| Forced password rotation (MISSING-005) | Low | Product decision required |
| Large service class refactor (TD-002) | Low | Non-functional; defer |
| Direct repository access cleanup (TD-003) | Low | Non-functional; defer |
| Multi-currency support for SaaS billing | Medium | If international expansion |
| Advanced DICOM viewer integration | Medium | If radiology workflow demands |

---

## SECTION D — DEVELOPMENT TASK BACKLOG

| ID | Priority | Domain | Task | Reason | Dependency | Acceptance Criteria | Effort | Status |
|----|----------|--------|------|--------|------------|---------------------|--------|--------|
| V26 | P0 | rbac | Permission seed migration | Fresh DB unusable | — | 200+ permissions inserted | S | PENDING |
| V27 | P0 | db | NOT NULL tenant columns on core entities | Data integrity | V26 | Migration applies cleanly; tests pass | M | PENDING |
| CFG-001 | P0 | ops | Prod config: MFA enabled, secrets required | Security baseline | V26 | `application-prod.yml` validated | XS | PENDING |
| CI-001 | P1 | ops | GitHub Actions pipeline | Automated quality gate | — | PR runs: build, test, scan | M | PENDING |
| JOB-001 | P1 | subscription | Expiry worker | Auto-transition ACTIVE→EXPIRED | V26 | Daily job transitions expired subs | M | PENDING |
| JOB-002 | P1 | subscription | Renewal workflow | Auto-invoice + payment webhook | JOB-001 | 30-day advance invoice; webhook updates status | L | PENDING |
| JOB-003 | P1 | jobs | Distributed locks (ShedLock) | Multi-instance safety | CFG-001 | Zero duplicate runs | M | PENDING |
| BILL-001 | P1 | saasbilling | Invoice idempotency key | Prevent duplicate invoices | — | Same key returns existing | S | PENDING |
| BILL-002 | P1 | patientbilling | Patient domain permissions | Close authZ gap | V26 | All endpoints check PATIENT_* perms | S | PENDING |
| BILL-003 | P1 | ipd | IPD permission model | Close authZ gap | V26 | All endpoints check IPD_* perms | M | PENDING |
| NOTIF-001 | P1 | notification | Notification RBAC | Close authZ gap | V26 | All endpoints check NOTIFICATION_* perms | S | PENDING |
| MASTER-001 | P0 | master | ServiceMaster/Department org filter | Cross-tenant leak | V26 | List/get scoped to org+branch | S | PENDING |
| DOC-001 | P0 | document | Report/Document token secrets | Multi-instance | CFG-001 | Secrets in prod env; tokens portable | XS | PENDING |
| DOC-002 | P2 | document | MIME/size validation | Security hardening | — | Configurable whitelist + max size | S | PENDING |
| DOC-003 | P3 | document | Version retention policy | Storage management | — | Configurable retention + cleanup job | M | PENDING |
| REPORT-001 | P1 | report | Export retry with backoff | Reliability | — | 3 retries, exponential backoff | S | PENDING |
| PACS-001 | P2 | dicom | C-STORE SCP or bridge doc | Real DICOM storage | — | Files received + metadata linked | XL | PENDING |
| TENANT-001 | P0 | patient/appointment/opd/clinical/doctor/billing | NOT NULL tenant columns | Data integrity | V27 | All core entities have NOT NULL org/branch | L | PENDING |
| TENANT-002 | P0 | clinical | Denormalized tenant on clinical entities | Defense-in-depth | V27 | Consultation/Diagnosis/Prescription/Note have org/branch | M | PENDING |
| TENANT-003 | P0 | doctor | DoctorProfile tenant columns | Defense-in-depth | V27 | DoctorProfile has org/branch | S | PENDING |
| PERF-001 | P3 | subscription | Entitlement caching (deferred) | Performance | — | Only with invalidation guarantees | M | DEFERRED |
| SEC-001 | P3 | auth | Forced password rotation (deferred) | Policy | Product decision | UX + communication plan | M | DEFERRED |
| TD-001 | P4 | all | Large service refactor | Maintainability | — | Non-blocking | L | DEFERRED |

---

## SECTION E — RECOMMENDED IMPLEMENTATION ORDER

1. **V26 (Permission seed)** → Unblocks all permission checks; do first
2. **CFG-001 (Prod config)** → Documents required env vars; enables V26 validation
3. **V27 (NOT NULL tenant columns)** → DB integrity; run after V26 on staging
4. **MASTER-001 (Master data org filter)** → Fixes critical cross-tenant leak
5. **DOC-001 (Token secrets)** → Enables multi-instance document/report downloads
6. **CI-001 (GitHub Actions)** → Automates quality gate for all subsequent work
7. **JOB-001 (Expiry worker)** → Enables subscription lifecycle
8. **JOB-003 (Distributed locks)** → Required before multi-instance staging
9. **BILL-001 (Invoice idempotency)** → Prevents SaaS billing duplicates
10. **BILL-002/003/NOTIF-001 (Permission gaps)** → Close remaining authZ holes
10. **TENANT-001/002/003 (DB constraints)** → Harden data integrity (can parallelize)
11. **REPORT-001 (Export retry)** → Operational reliability
12. **DOC-002 (MIME/size)** → Security hardening
13. **JOB-002 (Renewal workflow)** → Completes subscription lifecycle
14. **PACS-001 (DICOM storage)** → If radiology needs it
15. **Load testing / Phase 3/4/5** → Operational readiness

**Parallelizable groups**: 
- V26 + CFG-001 (independent)
- BILL-002, BILL-003, NOTIF-001 (independent permission work)
- TENANT-001, TENANT-002, TENANT-003 (independent migrations, same V27)
- JOB-001, JOB-003, BILL-001 (independent)

---

## SECTION F — FRONTEND START DECISION

**FRONTEND CAN START WITH RESTRICTIONS**

### Start Immediately (Stable Contracts)
- Authentication (login, MFA, refresh, logout, password reset, branch select)
- Appointments (full CRUD + state machine)
- OPD Visits + Queue
- Clinical (consultations, diagnoses, prescriptions, notes)
- Doctors (profiles, schedules, leaves, fees)
- Patient Portal (patient auth, resource access)

### Wait for Backend Fixes (1-2 weeks)
- Patient Management (add PATIENT_* permissions)
- Patient Billing (add PATIENT_CHARGE_CREATE permission)
- Lab/Radiology (add branch checks to detail endpoints)
- Organization/Branch/Company (fix COMPANY_ADMIN list scoping)

### Wait for Significant Backend Work
- IPD (implement full permission model)
- Document (fix token re-validation)
- SaaS Billing (add idempotency, fix coupon race)
- Subscription (add expiry worker, renewal flow)
- Notification (add RBAC)
- Master Data (add org filters)
- DICOM (clarify PACS integration scope)

**Critical Prerequisite**: Set `hms.security.mfa.enabled=true` in frontend dev config or privileged roles cannot log in.

---

## SECTION G — DEPLOYMENT DECISION

**LOCAL CODE VERIFIED — STAGING DEPLOYMENT READY WITH BLOCKERS**

### Evidence
- ✅ 733 tests pass (unit + integration with Testcontainers PostgreSQL 14)
- ✅ Clean production build (`mvn -o clean package`)
- ✅ All 25 Flyway migrations validated
- ✅ Hibernate schema validation passes
- ✅ Core security: JWT, MFA, RBAC, tenant isolation, audit, break-glass
- ✅ Business workflows complete for core clinical/outpatient domains

### Remaining for Staging
| Blocker | Resolution |
|---------|------------|
| Permission seed migration (V26) | Add migration; test on fresh staging DB |
| Prod config (MFA enabled, secrets) | Update `application-staging.yml` |
| Master data cross-tenant fix | Deploy MASTER-001 fix |
| Document token secrets | Set `HMS_DOCUMENT_ACCESS_SECRET`, `HMS_REPORT_ACCESS_SECRET` in staging env |
| CI/CD pipeline | Add GitHub Actions for staging deploy |

### Not Ready For
- **Production** — No CI/CD, no backup/restore tested, no load test, no penetration test, no runbooks, no migration rehearsal
- **Multi-instance staging** — No distributed locks, report tokens not portable

---

## SECTION H — DECISIONS REQUIRED FROM PROJECT OWNER

| Decision | Domain | Context | Options |
|----------|--------|---------|---------|
| Password rotation policy | auth | MISSING-005 deferred | (a) Implement 90-day rotation with grace period (b) Keep manual only (c) External IdP handles |
| Backup retention / RPO/RTO | ops | No DR plan | Define: daily pg_dump, WAL archiving, 30-day retention, RPO 1h, RTO 4h |
| Deployment region / data residency | ops | Healthcare data | Single-region (e.g., eu-central-1) vs multi-region |
| Compliance scope | legal | HIPAA / DPDP / GDPR | Formal assessment required before production |
| Payment gateway production setup | saasbilling/patientbilling | Stripe/Razorpay/etc. | Select provider; configure webhooks; test sandbox→prod |
| Subscription pricing / trial policy | subscription | Plan.price, trialDays | Finalize plans, currencies, trial lengths |
| Required clinical workflows | clinical/ipd | Gap analysis shows partial | Confirm: discharge summaries, referral letters, ICD-10 coding, etc. |
| PACS integration scope | dicom | Metadata-only vs full storage | (a) External Orthanc bridge (b) Embedded dcm4chee (c) Cloud DICOM (AWS HealthImaging) |

---

## SECTION I — TOP 10 NEXT ACTIONS

| # | Action | Why | Files/Modules | Definition of Done | Dependencies |
|---|--------|-----|---------------|-------------------|--------------|
| 1 | Create V26 permission seed migration | Unblocks all authZ | `db/migration/V26__permission_catalog.sql` | Fresh DB + migrate → all `requirePermission` pass | — |
| 2 | Update `application-staging.yml` with MFA enabled + required secrets | Staging readiness | `application-staging.yml` | Staging deploy starts without config errors | V26 |
| 3 | Fix ServiceMaster/Department org filter (MASTER-001) | Critical cross-tenant leak | `ServiceMasterService.java`, `DepartmentService.java` | List/get scoped to org; tests verify isolation | V26 |
| 4 | Add GitHub Actions CI pipeline | Automated quality | `.github/workflows/ci.yml` | PR runs: compile, test, OWASP scan, docker build | — |
| 5 | Set document/report token secrets in staging env | Multi-instance downloads | Staging env vars / Vault | Tokens issued on instance A work on instance B | CFG-001 |
| 6 | Implement subscription expiry worker (JOB-001) | Auto-transition | `SubscriptionExpiryJob.java` (enhance) | Daily job transitions ACTIVE→EXPIRED; audit logged | V26 |
| 7 | Add SaaS invoice idempotency key (BILL-001) | Prevent duplicates | `SaasInvoiceService.create()`, `SaasInvoiceController` | Same key returns existing invoice; test verifies | — |
| 8 | Add Patient domain permissions (BILL-002) | Close authZ gap | `PatientController`, `PatientService`, `Patient*Service` | All endpoints check PATIENT_VIEW/CREATE/UPDATE | V26 |
| 9 | Implement NOT NULL tenant columns migration (V27) | Data integrity | `db/migration/V27__not_null_tenant_columns.sql` | Applies clean on staging; all tests pass | V26, MASTER-001 |
| 10 | Create backup/restore documentation + test | DR readiness | `docs/operations/backup-restore.md` | pg_dump/pg_restore tested quarterly; RPO/RTO documented | — |

---

## Summary

The backend is **functionally complete for core clinical workflows** with strong security foundations. **16 critical/high findings** block production but **staging deployment is achievable in 1-2 weeks** by addressing the Phase 0 blockers. Frontend integration can begin immediately on 6 stable domains while backend fixes proceed in parallel.