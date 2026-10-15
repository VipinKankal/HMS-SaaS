# HMS SaaS — Human Decisions Required

**Report Date**: 2026-10-14
**Decision Types**: 7 human decisions required across 7 approvals
**Current Status**: All 7 approvals (RA-002 through RA-008) in NOT_STARTED or PARTIAL state; awaiting human decisions

## Overview

This document lists each human decision that must be made and documented to advance the HMS SaaS release through the seven formal approval gates (RA-002 through RA-008). RA-001 (LOCAL_CODE_VERIFIED) is already APPROVED and requires no further human decision.

Each decision item includes the decision context, options, recommended choice, and the approval gate it supports.

## Required Human Decisions

### Decision 1: Staging Infrastructure Provisioning (supports RA-002)

- **Decision Title**: Provision staging PostgreSQL instance and environment variables
- **Decision Status**: PENDING
- **Decision Context**: RA-002 staging deployment blocked by no PostgreSQL instance available and no HMS_* environment variables set. 12/20 staging checks LOCAL_VERIFIED/LOCAL_PREPARED, 8 BLOCKED_INFRASTRUCTURE.
- **Decision Options**:
  1. Provision a PostgreSQL v14+ staging instance (recommended): Configure spring.datasource.url, set all 40+ HMS_* environment variables, deploy the compiled artifact, and run the validation checklist
  2. Defer staging deployment indefinitely: Release blocked at RA-002, cascading to all subsequent approvals
- **Recommended**: Option 1 — Provision staging PostgreSQL v14+ instance; configure all HMS_* env vars per STAGING_ENV_VARS_CHECKLIST.md; deploy artifact; run validation checklist
- **Decision Owner**: DevOps / Infrastructure
- **Decision Deadline**: 2026-10-21
- **Approval Gate**: RA-002 — Staging Deployment

### Decision 2: Clinical Governance Board Sign-Off (supports RA-003)

- **Decision Title**: Submit clinical validation report and obtain governance board sign-off
- **Decision Status**: PENDING
- **Decision Context**: RA-003 clinical governance awaiting board sign-off. Clinical workflow validation report compiled; 733 tests pass; V26 permission codes seeded; break-glass TTL documented.
- **Decision Options**:
  1. Submit clinical validation report to governance board and obtain formal sign-off (recommended): Schedule board meeting, present validation evidence, record minutes with sign-off
  2. Defer clinical governance sign-off indefinitely: Release blocked at RA-003, cascading to RA-008
- **Recommended**: Option 1 — Submit clinical validation report to governance board; obtain formal sign-off and minutes
- **Decision Owner**: Clinical Governance Lead
- **Decision Deadline**: 2026-10-28
- **Approval Gate**: RA-003 — Clinical Governance

### Decision 3: Legal Compliance Review (supports RA-004)

- **Decision Title**: Legal counsel review of data handling, privacy, consent, and cross-border transfers
- **Decision Status**: PENDING
- **Decision Context**: RA-004 legal compliance awaiting review. HIPAA/GDPR applicability not confirmed; data residency location not confirmed; patient consent management not documented; breach notification not defined; cross-border restrictions not addressed; BAA not executed; data retention policy not defined.
- **Decision Options**:
  1. Legal counsel review of data handling, privacy, consent for target jurisdiction; confirm applicable regulations; document jurisdiction and data residency; execute BAA with cloud provider if applicable; define data retention policies per jurisdiction (recommended)
  2. Defer legal compliance review indefinitely: Release blocked at RA-004, cascading to RA-008
- **Recommended**: Option 1 — Full legal compliance review as described
- **Decision Owner**: Legal Counsel
- **Decision Deadline**: 2026-10-28
- **Approval Gate**: RA-004 — Legal Compliance

### Decision 4: Product Pricing & Renewal Business Rules (supports RA-005)

- **Decision Title**: Define and approve all SUB-H-002 business rules
- **Decision Status**: PENDING
- **Decision Context**: RA-005 product pricing & rules. Manual transition endpoints (activate/pause/resume/cancel) exist in SubscriptionController; SUB-H-002 business rules deferred. No approved rules for renewal pricing, invoice generation, or payment gateway integration.
- **Decision Options**:
  1. Product manager define and approve all SUB-H-002 business rules: pricing model, grace period duration and actions, trial extension rules, payment gateway provider, automatic invoice generation rules, retry logic for failed payments, subscription pause duration limits, renewal reminder schedule, cancellation policy (refund eligibility, cooling-off period, final billing) (recommended)
  2. Defer product rule definitions indefinitely: Release blocked at RA-005, cascading to RA-008; automatic renewal disabled; manual operation only
- **Recommended**: Option 1 — Define and approve all business rules as listed
- **Decision Owner**: Product Manager
- **Decision Deadline**: 2026-10-28
- **Approval Gate**: RA-005 — Product Pricing & Rules

### Decision 5: Data Residency & Sovereignty Configuration (supports RA-006)

- **Decision Title**: Confirm data storage locations, applicable laws, cross-border transfers, BAA, and retention policies
- **Decision Status**: PENDING
- **Decision Context**: RA-006 data residency & sovereignty. Data residency evidence matrix assembled; outstanding decisions identified. PostgreSQL hosting location not confirmed; applicable laws not confirmed; cross-border transfer restrictions not addressed; BAA not executed; data retention policies not defined.
- **Decision Options**:
  1. Infrastructure/legal confirm data storage locations per jurisdiction; identify applicable laws (HIPAA/GDPR/local); address cross-border transfers with SCCs/adequacy/local compliance; execute BAA with cloud provider if applicable; document retention policies per jurisdiction (recommended)
  2. Defer data residency confirmation indefinitely: Release blocked at RA-006, cascading to RA-008; uncertain data sovereignty compliance
- **Recommended**: Option 1 — Full data residency and sovereignty confirmation as described
- **Decision Owner**: Legal / Infrastructure
- **Decision Deadline**: 2026-11-04
- **Approval Gate**: RA-006 — Data Residency & Sovereignty

### Decision 6: Backup & Recovery Drill Execution (supports RA-007)

- **Decision Title**: Perform backup/restore drill with synthetic data and document RPO/RTO
- **Decision Status**: PENDING
- **Decision Context**: RA-007 backup & recovery validation. Backup procedures documented (docs/operations/backup-restore.md); restore procedures documented; DR plan exists (docs/operations/disaster-recovery.md); rollback plan available (docs/operations/rollback.md); RPO/RTO targets not measured; no restore drill performed; pg_dump/pg_restore not yet executed.
- **Decision Options**:
  1. DevOps perform backup/restore drill with synthetic data; record commands, exit codes, data checks, measured recovery duration; compile drill report (recommended)
  2. Defer backup drill indefinitely: Release blocked at RA-007, cascading to RA-008; RPO/RTO unvalidated; recovery procedures untested
- **Recommended**: Option 1 — Perform backup/restore drill, measure RPO/RTO, compile report
- **Decision Owner**: DevOps
- **Decision Deadline**: 2026-10-21
- **Approval Gate**: RA-007 — Backup & Recovery

### Decision 7: Clinical Governance Board Convening (supports RA-008)

- **Decision Title**: Convene clinical governance board meeting and obtain formal approval
- **Decision Status**: PENDING
- **Decision Context**: RA-008 clinical governance board. All preceding approvals RA-001 through RA-007 must be complete first. Board convening cannot occur until all preceding approvals are granted. Board decision criteria not met; board chair signature not obtained; validation report not submitted.
- **Decision Options**:
  1. Complete all preceding approvals RA-001 through RA-007; then convene clinical governance board meeting with quorum; submit clinical workflow validation report (RA-003 sign-off); meet all board decision criteria; obtain board chair signature on approval document (recommended, but dependent on Decisions 1-6 completing first)
  2. Convene board without preceding approvals complete: Not valid; board cannot grant approval without evidence from all preceding gates
- **Recommended**: Option 1 — Complete Decisions 1-6 first, then convene board
- **Decision Owner**: Clinical Governance Lead
- **Decision Deadline**: 2026-11-11 (dependent on Decisions 1-6 completion)
- **Approval Gate**: RA-008 — Clinical Governance Board

## Decision Priority Order

Decisions must be completed in this order due to dependency chain:

1. **Decision 1** (RA-002) — Infrastructure provisioning — Must complete before any subsequent approval can proceed
2. **Decision 6** (RA-007) — Backup & recovery drill — Must complete before RA-008 can reference validated recovery procedures
3. **Decision 2** (RA-003) — Clinical governance sign-off — Must complete before RA-008 can reference board-approved clinical validation
4. **Decision 3** (RA-004) — Legal compliance — Must complete before RA-008 can reference legal compliance sign-off
5. **Decision 4** (RA-005) — Product pricing rules — Must complete before RA-008 can reference product-approved business rules
6. **Decision 5** (RA-006) — Data residency — Must complete before RA-008 can reference data sovereignty compliance
7. **Decision 7** (RA-008) — Clinical governance board — Can only begin after Decisions 1-6 are complete

## Decisions Summary Table

| # | Decision Title | Approval | Owner | Deadline | Status |
|---|----------------|----------|-------|----------|--------|
| 1 | Staging Infrastructure Provisioning | RA-002 | DevOps/Infra | 2026-10-21 | PENDING |
| 2 | Clinical Governance Board Sign-Off | RA-003 | Clinical | 2026-10-28 | PENDING |
| 3 | Legal Compliance Review | RA-004 | Legal | 2026-10-28 | PENDING |
| 4 | Product Pricing & Renewal Rules | RA-005 | Product | 2026-10-28 | PENDING |
| 5 | Data Residency & Sovereignty | RA-006 | Legal/Infra | 2026-11-04 | PENDING |
| 6 | Backup & Recovery Drill | RA-007 | DevOps | 2026-10-21 | PENDING |
| 7 | Clinical Governance Board Convening | RA-008 | Clinical | 2026-11-11 | PENDING (dependent on 1-6) |

## Decision Gates Impact Matrix

| Gate | Decisions Required | If Decided "Defer" | If Decided "Proceed" |
|------|-------------------|---------------------|----------------------|
| RA-002 | Decision 1 | Release blocked at staging; all subsequent approvals blocked | Staging deployed; can advance to RA-003 |
| RA-003 | Decision 2 | Release blocked at clinical governance; RA-008 blocked | Clinical sign-off obtained; can advance to RA-004 |
| RA-004 | Decision 3 | Release blocked at legal compliance; RA-008 blocked | Legal sign-off obtained; can advance to RA-005 |
| RA-005 | Decision 4 | Release blocked at product rules; automatic renewal disabled; manual operation only | Business rules approved; can advance to RA-006 |
| RA-006 | Decision 5 | Release blocked at data residency; data sovereignty uncertain | Data residency confirmed; can advance to RA-007 |
| RA-007 | Decision 6 | Release blocked at backup/recovery; RPO/RTO unvalidated | Drill performed; RPO/RTO measured; can advance to RA-008 |
| RA-008 | Decision 7 | Release blocked at board; cannot approve without all preceding | Board convened; all seven approvals complete; release ready |

## Next Steps

1. Complete Decision 1 (staging infrastructure) — unblocks progression to RA-003
2. Complete Decision 6 (backup drill) — provides evidence for RA-008
3. Complete Decisions 2-5 (clinical, legal, product, data residency) — provides evidence package for RA-008
4. Convene clinical governance board (Decision 7) — final approval gate; grants RA-008
5. Upon RA-008 approval, release can proceed to production

**Document Generated**: 2026-10-14

**Related files**:
- 55_SEVEN_APPROVALS_EXECUTION_REPORT.md — full execution report
- 30_APPROVAL_EVIDENCE_MATRIX.md — evidence matrix by approval
- 31_APPROVAL_DECISION_LOG.md — per-approval decision logs
- all RA-002 through RA-008 approval request documents
- STAGING_ENV_VARS_CHECKLIST.md — environment variable requirements