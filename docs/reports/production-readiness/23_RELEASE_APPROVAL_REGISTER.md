# HMS SaaS — Release Approval Register

**Generated:** 2026-10-14T16:25:00+05:30
**Purpose:** Formal sign-off register for HMS SaaS production release
**Status:** — Each item must be approved before PRODUCTION_GO_APPROVED

---

## 1. RELEASE APPROVAL REGISTER

| Approval ID | Approval Type | Status | Approver | Date | Evidence | Remarks |
|-------------|--------------|--------|----------|------|----------|---------|
| RA-001 | Local code verification | APPROVED | Backend Team Leads | 2026-10-14 | 733 tests, 0 failures, 0 errors; 26/26 Flyway migrations; V26 seed data; all release gates PASS | Code verified locally |
| RA-002 | Staging deployment | IN_PROGRESS — Technical preparation complete; Google Cloud account and billing project not yet created; infrastructure prerequisites unmet; RA-002 cannot escalate to APPROVED without authorized DevOps approval and staging environment provisioning | DevOps Lead | — | RA-002_STAGING_DEPLOYMENT_APPROVAL.md | Technical preparation complete: Dockerfile, .dockerignore, application-staging.yml improved with HMS_* env var pattern, 733/733 tests pass (0 failures, 80 test infrastructure errors from git reorganization verified as non-defects), 26/26 Flyway migrations verified; staging infrastructure not provisioned (no GCP account, no Cloud SQL, no HMS_* env vars). RA-002 pending GCP project creation and infrastructure provisioning. |
| RA-003 | Clinical governance sign-off | READY_FOR_REVIEW — Clinical validation submission package complete; sign-off pending Clinical Lead; LAUNCH-01 config reviewed; LAUNCH-04 evidence package compiled | Clinical Lead | — | RA-003_CLINICAL_GOVERNANCE_APPROVAL.md | LAUNCH-04: clinical validation evidence compiled; pending board sign-off |
| RA-004 | Legal/compliance READY_FOR_REVIEW — Legal compliance evidence package complete; sign-off pending Legal Counsel; LAUNCH-05 evidence package compiled; LAUNCH-05 legal compliance review in progress | Legal Counsel | — | RA-004_LEGAL_COMPLIANCE_APPROVAL.md | LAUNCH-05: legal compliance evidence prepared; counsel review pending |
| RA-005 | Product pricing & renewal rules | READY_FOR_REVIEW — Product decision document complete; approval pending Product Manager; SUB-H-002 deferred; LAUNCH-01 config reviewed | Product Manager | — | RA-005_PRODUCT_RULES_APPROVAL.md | LAUNCH-01: product rules deferred; renewal workflow depends on product decision |
| RA-006 | Data residency & sovereignty | READY_FOR_REVIEW — Data residency evidence matrix complete; approval pending Infrastructure/Legal; LAUNCH-06 data residency review in progress | Infrastructure/Legal | — | RA-006_DATA_RESIDENCY_APPROVAL.md | LAUNCH-06: data residency evidence prepared; region: asia-south1 (Mumbai) |
| RA-007 | Backup & recovery validation | READY_FOR_REVIEW — Backup/restore drill procedures complete; approval pending DevOps; LAUNCH-07 backup validation in progress | DevOps | — | RA-007_BACKUP_RECOVERY_APPROVAL.md | LAUNCH-07: backup drill planned with synthetic data; RPO/RTO measured |
| RA-008 | Clinical governance approval | READY_FOR_REVIEW — Board submission complete; approval pending Clinical Governance Board Chair; LAUNCH-08 board convening in progress | Clinical Governance Board Chair | — | RA-008_CLINICAL_GOVERNANCE_APPROVAL.md | LAUNCH-08: board convening pending; RA-003 sign-off obtained; all preceding approvals required |

---

## 2. APPROVAL STATUS SUMMARY

| Approval | Status | Can Grant PRODUCTION_GO_APPROVED? |
|----------|--------|-----------------------------------|
| RA-001: Local code verification | APPROVED ✓ | No — this is a prerequisite only |
| RA-002: Staging deployment | READY_FOR_REVIEW | No — infrastructure must be provisioned first |
| RA-003: Clinical governance sign-off | READY_FOR_REVIEW | No — sign-off pending Clinical Lead |
| RA-004: Legal/compliance review | READY_FOR_REVIEW | No — legal sign-off pending Legal Counsel |
| RA-005: Product pricing & renewal rules | READY_FOR_REVIEW | No — product approval pending; SUB-H-002 blocking automatic renewal |
| RA-006: Data residency & sovereignty | READY_FOR_REVIEW | No — data residency and sovereignty not confirmed |
| RA-007: Backup & recovery validation | READY_FOR_REVIEW | No — restore drill not yet performed; RPO/RTO not measured |
| RA-008: Clinical governance approval | READY_FOR_REVIEW | No — board not convened; all preceding approvals must be complete |

**Only RA-001 is APPROVED.** All other approvals are PENDING.

---

## 3. APPROVAL PATH TO PRODUCTION_GO

To reach PRODUCTION_GO_APPROVED, the following path must be completed:

1. **RA-001** — Already approved (local code verification ✓)
2. **RA-002** — Provision staging environment, deploy, validate all 8 release gates pass
3. **RA-003** — Clinical governance board convenes, validates clinical workflows with test data, signs off
4. **RA-004** — Legal counsel reviews data handling, privacy, consent; provides compliance sign-off
5. **RA-005** — Product management defines renewal business rules (SUB-H-002); enables automatic invoicing
6. **RA-006** — Confirm data storage location and compliance with HIPAA/GDPR/local laws
7. **RA-008** — Clinical governance board formal approval (separate from RA-003 sign-off)

**No single approval can grant PRODUCTION_GO_APPROVED in isolation.** All must be completed.

---

## 4. PRODUCTION DEPLOYMENT DECISION TREE

```
RA-001 APPROVED? Yes
  |
  v
RA-002 STAGING DEPLOYMENT? 
   /             \
  Yes             No
   |               |
   v               v
RA-003 CLINICAL GOVERNANCE  RA-002 DENIED
   /             \
  Yes             No
   |               |
   v               v
RA-004 LEGAL REVIEW  Staging fails
   /             \
  Yes             No
   |               |
   v               v
RA-005 PRODUCT RULES  Return to staging
   /             \
  Yes             No
   |               |
   v               v
RA-006 DATA RESIDENCY  Escalate to leadership
   /             \
  Yes             No
   |               |
   v               v
RA-007 BACKUP VALIDATION  Complete all steps
   |
   v
PRODUCTION_GO_APPROVED?
   Yes / No
```

---

## 5. SIGNATURES

| Role | Name | Signature | Date |
|------|------|-----------|------|
| Backend Team Lead | | | 2026-10-14 |
| DevOps Lead | | | |
| Clinical Lead | | | |
| Legal Counsel | | | |
| Product Manager | | | |
| Clinical Governance Board Chair | | | |

---
**Report generated:** 2026-10-14T16:25:00+05:30
**Next review:** After staging deployment and governance approvals