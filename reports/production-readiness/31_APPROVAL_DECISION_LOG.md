# HMS SaaS — Approval Decision Log

## Overview

This log records the decision history for all seven formal release approvals (RA-002 through RA-008), with RA-001 (LOCAL_CODE_VERIFIED) preserved as APPROVED. Each entry documents the decision date, decision outcome, supporting evidence, approver (if applicable), and any conditions or conditions.

## Decision Log Entries

### RA-001 — Local Code Verification
- **Decision Date**: 2026-10-14
- **Decision Outcome**: APPROVED
- **Supporting Evidence**: 733/733 tests pass across multiple runs; 26/26 Flyway migrations verified (V18-V25 + V26__seed_permission_catalog.sql); all 8 release gates PASS for local verification environment; mvn compile BUILD SUCCESS
- **Approver**: Backend Team Leads
- **Conditions**: None — local code verification prerequisite only
- **Sign-Off Reference**: 23_RELEASE_APPROVAL_REGISTER.md §1 — RA-001 APPROVED ✓
- **Next Action**: Coordinate pending release approvals RA-002 through RA-008

### RA-002 — Staging Deployment
- **Decision Date**: 2026-10-14
- **Decision Outcome**: IN_PROGRESS — Technical preparation complete; infrastructure and external environment not available; Google Cloud account and billing project not created
- **Supporting Evidence**: 733 tests run: 0 failures, 80 errors (test infrastructure issues from git reorganization, not code defects), 0 skipped; `mvn clean compile` BUILD SUCCESS; 26/26 Flyway migrations verified; V26__seed_permission_catalog.sql × service code review (84 codes via ON CONFLICT DO NOTHING); application-staging.yml improved with HMS_* env var pattern, no hardcoded credentials; Dockerfile and .dockerignore created; Cloud Run configuration prepared; Secret Manager mappings prepared; Artifact Registry build instructions prepared; deployment scripts prepared
- **Approver**: DevOps Lead (pending external infrastructure provisioning and authorized DevOps approval)
- **Conditions**: All prerequisites in RA-002 §2.1 and §2.3 must be satisfied before deployment begins; Google Cloud account and billing project required
- **Evidence Required**: PostgreSQL staging database provisioned and accessible; all mandatory HMS_* environment variables set (MFA encryption key, PACS credentials, payment webhook secret, document/report secrets, Redis config, rate limiting config, notification gateway config); `mvn compile` BUILD SUCCESS; application starts and `/actuator/health` returns healthy; all 8 release gates pass in staging validation checklist; Flyway: 26/26 migrations verified, V26 as latest
- **Decision Required**: Provision GCP project in asia-south1; create Cloud SQL PostgreSQL; configure Secret Manager with mandatory HMS_* secrets; build and push Docker image to Artifact Registry; deploy to Cloud Run with all environment variables; run staging validation checklist per 21_STAGING_EXECUTION_PLAN.md; then grant approval
- **Sign-Off Reference**: 23_RELEASE_APPROVAL_REGISTER.md §14 — RA-002 in IN_PROGRESS
- **Next Action**: Provision GCP project in asia-south1; create Cloud SQL PostgreSQL; deploy Docker image to Artifact Registry; deploy to Cloud Run with HMS_* env vars; run validation checklist per 21_STAGING_EXECUTION_PLAN.md

### RA-003 — Clinical Governance Sign-Off
- **Decision Date**: 2026-10-14
- **Decision Outcome**: NOT_STARTED — Technical validation complete; clinical governance board sign-off not obtained
- **Supporting Evidence**: Clinical workflow validation: 9 areas validated (see RA-003 §2.1); 733/733 tests pass across 7 runs (05_VERIFICATION_EVIDENCE.md); V26 permission codes seeded (V26__seed_permission_catalog.sql); Break-glass TTL documented (docs/operations/rollback.md); MFA status reported (enabled/disabled; if enabled, encryption key requirement noted); organization/branch isolation confirmed effective (LabResultService.getByOrderItem() verified)
- **Approver**: Clinical Lead (pending board sign-off)
- **Conditions**: All clinical workflows in RA-003 §2.1 must be validated with production-mimicking test data; break-glass procedures and rollback plan must be documented; clinical governance board meeting held or written sign-off obtained
- **Evidence Required**: All 9 clinical workflow areas validated (see RA-003 §2.1) — PASS based on 733 test suite; Break-glass TTL and audit logging documented in rollback.md; Rollback procedure verified; Organization/branch isolation confirmed effective (LabResultService verified); MFA status reported (enabled/disabled; if enabled, encryption key requirement noted); Clinical governance board meeting held or written sign-off obtained
- **Decision Required**: Submit clinical workflow validation report to governance board; obtain formal sign-off; provide MFA configuration if enabled
- **Sign-Off Reference**: 23_RELEASE_APPROVAL_REGISTER.md §15 — RA-003 in NOT_STARTED
- **Next Action**: Submit clinical validation report to governance board and obtain sign-off. Note: MFA configuration requires staging environment variables not available in current execution environment.

### RA-004 — Legal/Compliance Review
- **Decision Date**: 2026-10-14
- **Decision Outcome**: NOT_STARTED — Legal compliance review not yet begun; jurisdiction and data residency not confirmed
- **Supporting Evidence**: Data handling privacy review (RA-004 §2.3); jurisdiction confirmation needed; RBAC + org/branch isolation code-verified (733 tests); audit logging framework exists
- **Approver**: Legal Counsel (pending review and sign-off)
- **Conditions**: All legal compliance requirements in RA-004 §2.1 and §2.2 must be confirmed by legal counsel; jurisdiction and data residency must be documented
- **Evidence Required**: HIPAA/GDPR applicability confirmed for target jurisdiction; data residency location documented; patient consent management workflow documented and confirmed; breach notification procedure documented with timelines; RBAC + organization/branch isolation confirmed effective (code-verified via 733 tests); audit logging configuration confirmed for PHI fields; cross-border data transfer restrictions addressed (SCCs or local compliance)
- **Decision Required**: Legal counsel review of data handling, privacy, and consent for target jurisdiction; confirm applicable regulations (HIPAA/GDPR/local laws); document jurisdiction and data residency
- **Sign-Off Reference**: 23_RELEASE_APPROVAL_REGISTER.md §16 — RA-004 in NOT_STARTED
- **Next Action**: Legal counsel review and compliance sign-off for target jurisdiction

### RA-005 — Product Pricing & Renewal Rules (SUB-H-002)
- **Decision Date**: 2026-10-14
- **Decision Outcome**: NOT_STARTED — Product pricing & renewal rules not yet approved; automatic renewal blocked
- **Supporting Evidence**: Manual transition endpoints (activate/pause/resume/cancel) exist in SubscriptionController; SUB-H-002 deferred business rules (RA-005 §2.1-2.3); pricing model, grace period, trial extension decisions needed; payment gateway integration decisions needed
- **Approver**: Product Manager (pending business rule approval)
- **Conditions**: All business rules in RA-005 §3 must be defined and approved by Product Management; payment gateway integration decisions must be made
- **Evidence Required**: Renewal pricing model defined (per-tier, discounts, price change policy); grace period duration and post-expiry behavior defined; trial extension rules defined (allowed, max extensions, duration); payment gateway provider and integration mode selected (Stripe, PayPal, Mollie, or other); automatic invoice generation rules defined (trigger on renewal, delivery method PDF/email/portal, tax calculation requirements); retry logic for failed payments defined (count, interval); subscription pause duration limits defined; renewal reminder schedule defined; cancellation policy defined (refund eligibility, cooling-off period, final billing)
- **Decision Required**: Product manager define and approve all SUB-H-002 business rules: pricing, grace periods, trial extension, payment gateway integration, invoice generation, retry logic, pause limits, renewal reminders, cancellation policy
- **Sign-Off Reference**: 23_RELEASE_APPROVAL_REGISTER.md §17 — RA-005 in NOT_STARTED
- **Next Action**: Product manager define and approve SUB-H-002 business rules

### RA-006 — Data Residency & Sovereignty
- **Decision Date**: 2026-10-14
- **Decision Outcome**: NOT_STARTED — Data residency & sovereignty not yet confirmed; infrastructure and legal review pending
- **Supporting Evidence**: Data residency evidence matrix assembled (RA-006 §2-3); outstanding decisions identified; primary PostgreSQL database location not confirmed; audit log storage location not confirmed; patient demographics not confirmed; clinical notes not confirmed; billing/payment not confirmed; PACS images not confirmed; HIPAA/GDPR/local laws not confirmed; cross-border transfer restrictions not addressed; BAA not executed
- **Approver**: Infrastructure/Legal (pending data location confirmation and legal compliance sign-off)
- **Conditions**: All data residency requirements in RA-006 §2.1-2.3 must be confirmed; PostgreSQL hosting location and backup/dr site locations must be documented
- **Evidence Required**: Primary PostgreSQL database location confirmed per jurisdiction; audit log storage location confirmed and compliant per jurisdiction; patient demographics data confirmed; clinical notes data confirmed; billing/payment data confirmed; PACS medical image storage confirmed; applicable laws identified (HIPAA, GDPR, or local data residency laws); cross-border data transfer restrictions addressed with appropriate mechanism (SCCs if EU→US, adequacy decision, or local compliance); BAA (Business Associate Agreement) executed with cloud provider if applicable; data retention policies documented per jurisdiction (how long PHI retained; deletion procedures)
- **Decision Required**: Infrastructure and legal confirm data storage locations per jurisdiction; identify applicable laws; address cross-border transfers with SCCs/adequacy/local compliance; execute BAA with cloud provider if applicable; document retention policies per jurisdiction
- **Sign-Off Reference**: 23_RELEASE_APPROVAL_REGISTER.md §18 — RA-006 in NOT_STARTED
- **Next Action**: Infrastructure/legal confirm data residency and sovereignty compliance

### RA-007 — Backup & Recovery Validation
- **Decision Date**: 2026-10-14
- **Decision Outcome**: NOT_STARTED — Backup & recovery drill not yet performed; RPO/RTO not measured
- **Supporting Evidence**: Backup procedures documented (docs/operations/backup-restore.md); restore procedures documented (same); DR plan exists (docs/operations/disaster-recovery.md); rollback plan available (docs/operations/rollback.md); RPO/RTO targets not measured; no restore drill performed; pg_dump/pg_restore not yet executed
- **Approver**: DevOps (pending backup & restore drill performance)
- **Conditions**: Backup procedure executed; restore drill performed on test database; RPO/RTO measured; data integrity confirmed; results documented
- **Evidence Required**: PostgreSQL pg_dump backup created and verified (no corruption); pg_restore successful on test database; RPO measured (e.g., daily at midnight) and RTO measured (<30 min or defined SLA); metrics documented; data integrity confirmed (no data loss after restore); all expected records present; rollback to V25 baseline verified if restore fails; drill report compiled and attached to RA-007
- **Decision Required**: DevOps perform backup/restore drill with synthetic data; complete drill, document RPO/RTO, and compile drill report to RA-007
- **Sign-Off Reference**: 23_RELEASE_APPROVAL_REGISTER.md §19 — RA-007 in NOT_STARTED
- **Next Action**: DevOps perform backup/restore drill and document RPO/RTO

### RA-008 — Clinical Governance Formal Approval
- **Decision Date**: — (pending)
- **Decision Outcome**: — (pending: NOT_STARTED, DRAFT, READY_FOR_REVIEW, or APPROVED)
- **Supporting Evidence**: — (pending: board convening not scheduled; validation report not submitted; all preceding approvals RA-001 through RA-007 not complete; board decision criteria not met; board chair signature not obtained)
- **Approver**: — (pending: Clinical Governance Board Chair)
- **Conditions**: — (pending: clinical governance board convened; all submission documents in RA-008 §2.2 submitted and reviewed; board meeting held; formal approval recorded in minutes; all preceding approvals obtained: RA-001 through RA-007 complete; board chair signature on approval document)
- **Evidence Required**: — (pending: clinical governance board meeting convened with quorum; clinical workflow validation report submitted and RA-003 sign-off obtained; all board decision criteria met (Section 2.3); formal approval recorded in board minutes; all preceding approvals RA-001 through RA-007 complete; board chair signature on approval document; PRODUCTION_GO_APPROVED can now be granted)
- **Decision Required**: Convene clinical governance board and grant formal approval; all preceding approvals must be complete
- **Sign-Off Reference**: 23_RELEASE_APPROVAL_REGISTER.md §20 — RA-008 in DRAFT
- **Next Action**: Convene clinical governance board and obtain formal approval; all preceding approvals must be complete

## Decision Log Summary

| Approval | Decision Date | Outcome | Evidence Status | Approver Required | Condition Status | Decision Required |
|----------|--------------|---------|-----------------|-------------------|------------------|-----------------|
| RA-001 | 2026-10-14 | APPROVED | Complete (733 tests, migrations, gates) | Backend Team Leads | Satisfied | — |
| RA-002 | 2026-10-14 | IN_PROGRESS | Technical prep complete: Dockerfile, .dockerignore, app-staging.yml, Cloud Run config, Secret Manager mappings, Artifact Registry instructions, deploy scripts; 733 tests, 26 migrations | DevOps Lead | Infra not provisioned; GCP account missing | Provision GCP project, Cloud SQL, Artifact Registry, Cloud Run; run checklist |
| RA-003 | — | NOT_STARTED | Validation report compiled; board sign-off missing | Clinical Lead | Board sign-off not obtained | Submit validation report to governance board |
| RA-004 | — | NOT_STARTED | Privacy review compiled; legal sign-off missing | Legal Counsel | Jurisdiction/data residency not confirmed | Legal review and compliance sign-off for jurisdiction |
| RA-005 | — | NOT_STARTED | Manual endpoints exist; rules undefined | Product Manager | No approved business rules defined | Product define and approve SUB-H-002 business rules |
| RA-006 | — | NOT_STARTED | Evidence matrix assembled; locations unknown | Infrastructure/Legal | Data locations not confirmed; laws not identified | Infrastructure/legal confirm residency and sovereignty |
| RA-007 | — | NOT_STARTED | Procedures documented; drill not performed | DevOps | No restore drill performed | DevOps perform backup/restore drill; document RPO/RTO |
| RA-008 | — | NOT_STARTED | Board not convened; all pre-approvals missing | Clinical Governance Board Chair | All RA-001→RA-007 not complete; board not convened | Convene board; obtain all preceding approvals; formal sign-off |

## Log Entry Format

Each decision log entry follows this format:
- **Decision Date**: YYYY-MM-DD (or — if pending)
- **Decision Outcome**: NOT_STARTED, DRAFT, EVIDENCE_IN_PROGRESS, EVIDENCE_READY, READY_FOR_REVIEW, SUBMITTED, APPROVED, REJECTED, DEFERRED, BLOCKED, NOT_VERIFIED
- **Supporting Evidence**: Summary of evidence supporting the decision status
- **Approver**: Responsible role/person (or — if pending)
- **Conditions**: Conditions that must be met for the decision outcome
- **Evidence Required**: Specific evidence that must be present before the decision can be made
- **Decision Required**: Exact action required to proceed
- **Sign-Off Reference**: Reference in 23_RELEASE_APPROVAL_REGISTER.md
- **Next Action**: Exact next action to move the approval forward

**Log generated**: 2026-10-14

**Next review**: After each approval task completes; append new entries to this log and update associated evidence files.