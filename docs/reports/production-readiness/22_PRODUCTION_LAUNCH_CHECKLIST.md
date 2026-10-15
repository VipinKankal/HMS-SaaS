# HMS SaaS — Production Launch Checklist

**Generated:** 2026-10-14T16:20:00+05:30
**Purpose:** Checklist for verifying all requirements before HMS SaaS production deployment
**Status:** — Use to track completion of each item before PRODUCTION_GO_APPROVED

---

## 1. CODE VERIFICATION CHECKLIST

| Item | Status | Evidence | Owner |
|------|--------|----------|-------|
| 733 tests pass (0 failures, 0 errors) | | `mvn test` output | QA |
| Maven compile BUILD SUCCESS | | `mvn compile` output | Build |
| 26 Flyway migrations verified (V18-V25 + V26) | | `flyway info` output | DBA |
| V26__seed_permission_catalog.sql applied | | Permission codes seeded, 733 tests pass | DBA |
| All `requirePermission()` calls have matching DB seed data | | V26 catalog × service code review | Security |
| All `requireOrganizationMatch()` paired with `requireOrganizationId()` | | Code review across all domains | Security |
| Branch isolation in Laboratory endpoints | | LabResultService.getByOrderItem() verified | IPD Lab Lead |
| IPD permission checks (ADMISSION_CREATE, BED_ASSIGN, BED_TRANSFER, BED_RELEASE) | | AdmissionService & BedAssignmentService verified | IPD Lead |
| PACS permission codes in V26 (CREATE, SYNC, VIEW, HEALTH_VIEW) | | V26 catalog × PacsService verified | Radiology Lead |
| SaaS invoice idempotency infrastructure verified | | Controller + IdempotencyService reviewed | Billing Lead |
| Subscription expiry job (@Scheduled) verified | | SubscriptionExpiryJobTest passes | Subscription Lead |
| MFA lockout code verified correct when feature disabled | | Code review + AUTH-C-001 resolution | Security |
| Password reset org scoping fixed | | Code review + SEC-004 resolution | Security |

---

## 2. INFRASTRUCTION CHECKLIST

| Item | Status | Evidence | Owner |
|------|--------|----------|-------|
| Production `application.yml` profile configured | Not yet — environment variables to be set | DevOps |
| Database connectivity (production PostgreSQL) | DB URL and credentials | DevOps |
| JWT keys and secrets configured | `HMS_*` env vars to be set | Security/DevOps |
| MFA configuration (enabled, roles, encryption key) | `HMS_SECURITY_MFA_*` env vars | Security |
| Redis configuration (host, port, password) | `HMS_REDIS_*` env vars | DevOps |
| PACS/DICOM provider configuration | `HMS_PACS_*` env vars | Radiology |
| Notification gateway configuration | `HMS_NOTIFICATION_*` env vars | Ops |
| Rate limiting configuration | `HMS_RATE_LIMIT_*` env vars | Ops |
| Document/report signing secrets | `HMS_DOCUMENT_ACCESS_SECRET`, `HMS_REPORT_ACCESS_SECRET` | Ops |
| Break-glass TTL configuration | Defaults via `HMS_BREAK_GLASS_*` env vars | Security |
| Portal session configuration | Defaults via `HMS_PORTAL_*` env vars | Product |
| CORS configuration for production domains | Not yet configured | Security |
| TLS/SSL certificate assumptions | Not yet configured | Infrastructure |
| Webhook credentials configured | `HMS_PAYMENT_WEBHOOK_SECRET` | Billing |
| Scheduled job configurations | All configured via `hms.jobs` section | Ops |
| Object storage configuration | Not yet configured | Infrastructure |
| Actuator endpoint exposure configured | | `management.endpoints.web.exposure.include=health` | Ops |
| **Staging checks preparation (STG-01 through STG-20)** | **LOCAL_CODE_VERIFIED** | **20 checks tracked; 12 LOCAL_VERIFIED/LOCAL_PREPARED, 8 BLOCKED by infrastructure/product decisions/configuration** | **Backend Team** |

---

## 3. CLINICAL AND LEGAL GOVERNANCE CHECKLIST

| Item | Status | Evidence | Owner | Deadline |
|------|--------|----------|-------|----------|
| Clinical workflow approval (admission, discharge, lab, billing) | | Not yet signed off | Clinical Lead | |
| Patient data privacy obligations confirmed | | Not yet confirmed | Legal Counsel | |
| Deployment jurisdiction confirmed | | Not yet confirmed | Legal Counsel | |
| Data retention and consent requirements confirmed | | Not yet confirmed | Legal Counsel | |
| Hospital user-role permissions validated | | Not yet validated | IPD Lab Lead | |
| Incident response ownership confirmed | | Not yet confirmed | DevOps | |
| Backup RPO/RTO documented and tested | | Not yet tested | DevOps | |
| Subscription renewal rules approved | | Not yet — SUB-H-002 deferred | Product Management | |
| PACS integration responsibilities confirmed | | Not yet confirmed | Radiology Lead | |

---

## 4. RELEASE APPROVAL REGISTER

| Gate | Status | Date | Owner | Remaining Blockers | Next Action |
|------|--------|------|-------|-------------------|-------------|
| LOCAL_CODE_VERIFIED | PASS | 2026-10-14 | Backend Team | None | Code verified, 733/733 tests pass |
| STAGING_PREPARATION_READY | NOT_VERIFIED | — | DevOps | Staging infra not provisioned | Provision staging PG, set env vars |
| STAGING_VERIFIED | NOT_VERIFIED | — | QA | Staging not deployed | Deploy to staging, run validation |
| PRODUCTION_RELEASE_CANDIDATE | NOT_VERIFIED | — | — | Depends on staging | Complete staging first |
| PRODUCTION_GO_APPROVED | NOT_VERIFIED | — | — | Depends on all above | Complete all checklists |
| PRODUCTION_DEPLOYMENT_VERIFIED | NOT_VERIFIED | — | — | Depends on staging + approvals | Deploy and monitor |

---

## 5. FINAL CHECKLIST — BEFORE PRODUCTION DEPLOYMENT

**Do not deploy to production until ALL of the following are complete:**

- [x] 733 tests pass with 0 failures, 0 errors, 0 skipped (VERIFIED ✓)
- [x] 26 Flyway migrations verified (VERIFIED ✓)
- [x] V26__seed_permission_catalog.sql applied (VERIFIED ✓)
- [ ] Production `application.yml` profile configured with all `HMS_*` env vars (NOT_STARTED)
- [ ] PostgreSQL database configured and accessible (NOT_STARTED)
- [ ] MFA configuration with encryption key (NOT_STARTED)
- [ ] Clinical governance approval obtained (NOT_STARTED)
- [ ] Legal compliance review completed (NOT_STARTED)
- [ ] Backup and restore drill performed (NOT_STARTED)
- [ ] Subscription renewal product rules defined (NOT_STARTED — SUB-H-002 deferred)
- [ ] CORS configuration for production domains (NOT_STARTED)
- [ ] Webhook credentials set (NOT_STARTED)
- [ ] Object storage configured (NOT_STARTED)
- [ ] Monitoring and alerting configured (NOT_STARTED)

**STATUS:** Code and quality verified. Infrastructure, governance, and approvals remain.

**Verdict:** LOCAL_CODE_VERIFIED ✓ — Backend code is verified and ready. 
STAGING_PREPARATION_IN_PROGRESS — Infrastructure and approvals pending.
PRODUCTION_GO_APPROVED — NOT YET — requires infrastructure + governance.

---
**Report generated:** 2026-10-14T16:20:00+05:30
**Next review:** After staging deployment and governance approvals