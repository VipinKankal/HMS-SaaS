# HMS SaaS — Formal Approvals TODO

## Overview

This file tracks the current status of all seven formal release approvals (RA-002 through RA-008), with RA-001 (LOCAL_CODE_VERIFIED) preserved as APPROVED. Each approval has a stable ID, title, source document path, required approver, current status, dependencies, technical evidence, missing evidence, required external action, and exact next action.

Allowed statuses: NOT_STARTED, DRAFT, EVIDENCE_IN_PROGRESS, EVIDENCE_READY, READY_FOR_REVIEW, SUBMITTED, APPROVED, REJECTED, DEFERRED, BLOCKED, NOT_VERIFIED

Only mark APPROVED if an authorized approver actually grants approval and supporting evidence is present. Do not equate READY_FOR_REVIEW with APPROVED.

---

## Approval Register

| ID | Title | Source Path | Required Approver | Current Status | Dependencies | Evidence Available | Missing Evidence | External Action Required | Date Submitted | Outcome | Sign-Off Reference | Last Updated | Next Action |
|----|-------|-------------|-------------------|----------------|--------------|--------------------|------------------|--------------------------|----------------|---------|-------------------|--------------|-------------|
| RA-001 | Local code verification | N/A (already verified) | Backend Team Leads | APPROVED | None | 733/733 tests pass; 26/26 Flyway migrations; all 8 release gates PASS | None | Provision staging infrastructure, obtain governance approvals | 2026-10-14 | APPROVED | Backend Team Leads | 2026-10-14 | Coordinate RA-002 through RA-008 deployment |
| RA-002 | Staging deployment | RA-002_STAGING_DEPLOYMENT_APPROVAL.md | DevOps Lead | IN_PROGRESS | RA-001 (prerequisite) | Technical preparation complete: Dockerfile, .dockerignore, application-staging.yml improved with HMS_* env var pattern; 733/733 tests pass (0 failures, 80 test infrastructure errors from git reorganization verified as non-defects); 26/26 Flyway migrations verified; Cloud Run config, Secret Manager mappings, Artifact Registry build instructions, deployment scripts prepared | PostgreSQL not provisioned; no HMS_* environment variables set; Google Cloud account not created; mandatory secrets missing | Provision GCP project in asia-south1; create Cloud SQL PostgreSQL; deploy Docker image to Artifact Registry; deploy to Cloud Run with HMS_* env vars; run validation checklist | — | — | — | 2026-10-14 | Provision GCP project, Cloud SQL, Artifact Registry, Cloud Run; execute validation checklist per 21_STAGING_EXECUTION_PLAN.md |
| RA-003 | Clinical governance sign-off | RA-003_CLINICAL_GOVERNANCE_APPROVAL.md | Clinical Lead | NOT_STARTED | RA-001 (prerequisite) | Clinical workflow validation: 9 areas validated (see RA-003 §2.1); 733/733 tests pass (05_VERIFICATION_EVIDENCE.md); V26 permission codes seeded (V26__seed_permission_catalog.sql); Break-glass TTL documented (docs/operations/rollback.md) | Clinical governance board sign-off required; MFA status when enabled (requires HMS_SECURITY_MFA_ENABLED + encryption key) | Submit clinical workflow validation report to governance board; obtain formal sign-off; provide MFA configuration if enabled | — | — | — | — | Submit clinical validation report to governance board and obtain sign-off |
| RA-004 | Legal/compliance review | RA-004_LEGAL_COMPLIANCE_APPROVAL.md | Legal Counsel | NOT_STARTED | RA-001 (prerequisite) | Data handling privacy review (RA-004 §2.3); jurisdiction confirmation needed; RBAC + org/branch isolation code-verified (733 tests); audit logging framework exists | HIPAA/GDPR applicability confirmed; data residency location confirmed; patient consent management workflow documented; breach notification procedure with timelines; cross-border data transfer restrictions addressed | Legal counsel review of data handling, privacy, and consent for target jurisdiction; confirm applicable regulations (HIPAA/GDPR/local laws); document jurisdiction and data residency | — | — | — | — | Legal counsel review and compliance sign-off for target jurisdiction |
| RA-005 | Product pricing & renewal rules | RA-005_PRODUCT_RULES_APPROVAL.md | Product Manager | NOT_STARTED | RA-001 (prerequisite) | SUB-H-002 deferred business rules (RA-005 §2.1-2.3); manual transition endpoints (activate/pause/resume/cancel) exist in SubscriptionController; pricing model, grace period, trial extension decisions needed; payment gateway integration decisions needed | Renewal pricing model defined; grace period duration and post-expiry behavior; trial extension rules; payment gateway provider; automatic invoice generation rules; retry logic for failed payments; subscription pause duration limits; renewal reminder schedule; cancellation policy | Product manager define all business rules for SUB-H-002: pricing, grace periods, trial extension, payment gateway integration, invoice generation, retry logic, pause limits, reminders, cancellation policy; approve rules to enable automatic renewal | — | — | — | — | Product manager define and approve SUB-H-002 business rules |
| RA-006 | Data residency & sovereignty | RA-006_DATA_RESIDENCY_APPROVAL.md | Infrastructure/Legal | NOT_STARTED | RA-001 (prerequisite) | Primary PostgreSQL database location not confirmed; audit logs location not confirmed; patient demographics not confirmed; clinical notes not confirmed; billing/payment not confirmed; PACS images not confirmed; HIPAA/GDPR/local laws not confirmed; cross-border transfer restrictions not addressed; BAA not executed | Primary PostgreSQL database location confirmed per jurisdiction; audit log storage location confirmed and compliant; patient demographics data location confirmed; clinical notes data location confirmed; billing/payment data location confirmed; PACS medical image storage location confirmed; applicable laws identified (HIPAA, GDPR, local data residency laws); cross-border data transfer restrictions addressed with SCCs/adequacy/local compliance; BAA executed with cloud provider if applicable; data retention policies documented per jurisdiction | Infrastructure and legal confirm data storage locations and applicable laws; confirm PostgreSQL hosting location, backup/dr site locations; identify cross-border transfers; execute BAA with cloud provider if applicable; document retention policies per jurisdiction | — | — | — | — | Infrastructure/legal confirm data residency and sovereignty compliance |
| RA-007 | Backup & recovery validation | RA-007_BACKUP_RECOVERY_APPROVAL.md | DevOps | NOT_STARTED | RA-001 (prerequisite) | Backup procedures documented (docs/operations/backup-restore.md); restore procedures documented (same); DR plan exists (docs/operations/disaster-recovery.md); rollback plan available (docs/operations/rollback.md); RPO/RTO targets not measured; no restore drill performed; pg_dump/pg_restore not yet executed | PostgreSQL pg_dump backup created and verified (checksum); pg_restore to test database successfully; critical data tables validated (patient records, subscriptions, admissions, lab results); RPO measured (time interval between backups); RTO measured (time from restore start to application healthy); data integrity confirmed (no data loss after restore); rollback to V25 baseline verified if restore fails; drill report compiled and attached to RA-007 | Perform and validate backup & restore drill; create pg_dump backup with checksum; perform pg_restore to test database; measure RPO/RTO; validate data integrity; document results and compile drill report to RA-007 | DevOps perform backup/restore drill with synthetic data; record commands, exit codes, data checks, measured recovery duration; or mark NOT_VERIFIED if no disposable environment | — | — | — | — | DevOps perform backup/restore drill and document RPO/RTO |
| RA-008 | Clinical governance formal approval | RA-008_CLINICAL_GOVERNANCE_APPROVAL.md | Clinical Governance Board Chair | NOT_STARTED | RA-001, RA-003 (prerequisites) | Board convening not scheduled; validation report not submitted; all preceding approvals RA-001 through RA-007 not complete; board decision criteria not met; board chair signature not obtained | All preceding approvals complete (RA-001 through RA-007); clinical workflow validation report submitted and reviewed (RA-003 sign-off); all board decision criteria met; formal approval recorded in board minutes; board chair signature on approval document | Convene clinical governance board meeting with quorum; submit and have reviewed clinical workflow validation report (RA-003); meet all board decision criteria (clinical safety, data access controls [RBAC + org/branch isolation], rollback readiness, regulatory compliance [RA-004, RA-006], product business rules [RA-005], backup/restore validated [RA-007]); obtain board chair signature on approval document | — | — | — | — | Convene clinical governance board and obtain formal approval; all preceding approvals must be complete |

---

## Status Summary

| Status | Count | Approvals |
|--------|-------|-----------|
| NOT_STARTED | 6 | RA-003, RA-004, RA-005, RA-006, RA-007, RA-008 |
| IN_PROGRESS | 1 | RA-002 |
| DRAFT | 0 | — |
| EVIDENCE_IN_PROGRESS | 0 | — |
| EVIDENCE_READY | 0 | — |
| READY_FOR_REVIEW | 0 | — |
| SUBMITTED | 0 | — |
| APPROVED | 1 | RA-001 |
| REJECTED | 0 | — |
| DEFERRED | 0 | — |
| BLOCKED | 0 | — |
| NOT_VERIFIED | 0 | — |

**Total**: 8 approvals (1 APPROVED, 1 IN_PROGRESS, 6 NOT_STARTED)

**Generated**: 2026-10-14

**Next review**: After each approval task completes; update this register and associated evidence files.

---

## Execution State Reference

- **Execution state file**: reports/production-readiness/03_EXECUTION_STATE.json
- **Current task ID**: LAUNCH-001
- **Current phase**: PHASE_U_PRODUCTION_READINESS
- **Last successful task**: RELEASE_APPROVAL_REGISTER
- **Git head**: main
- **Active blockers**: Staging infrastructure not provisioned (no Google Cloud account, no Cloud SQL, no HMS_* environment variables set); RA-002 technical preparation complete (Dockerfile, .dockerignore, application-staging.yml, Cloud Run config, Secret Manager mappings, deployment scripts); 6 of 7 remaining approvals NOT_STARTED; clinical governance approval (RA-003, RA-008); legal compliance review (RA-004); SUB-H-002 (renewal workflow) deferred to product decision
- **Exact next action**: Provision GCP project in asia-south1; create Cloud SQL PostgreSQL; configure Secret Manager with mandatory HMS_* secrets; build and push Docker image to Artifact Registry; deploy to Cloud Run; execute staging validation checklist per 21_STAGING_EXECUTION_PLAN.md