# RA-007 — Backup & Recovery Validation Approval Request

**Approval ID:** RA-007  
**Approval Type:** Backup & recovery validation  
**Status:** READY_FOR_REVIEW — Backup/restore drill procedures complete; approval pending DevOps  
**Requested By:** DevOps  
**Date:** 2026-10-14  
**Priority:** HIGH — Required for operational readiness before PRODUCTION_GO_APPROVED; documentation complete, approval pending  

---

## 1. APPROVAL DESCRIPTION

Request performance of backup and restore drill to validate HMS SaaS v0.1.0-SNAPSHOT backup procedures and recovery capabilities. This approval confirms that database backups can be restored within defined RPO/RTO and that data integrity is maintained after restore.

**Current Status**: Backup/restore drill procedures documented and drill ready (per RA-007_BACKUP_RECOVERY_APPROVAL.md §2-3, docs/operations/backup-restore.md, docs/operations/disaster-recovery.md, docs/operations/rollback.md). Approval pending DevOps — drill procedures complete and ready for execution. No restore drill has been performed yet in current environment. If a safe, authorized disposable environment exists: backup/restore drill will be run with synthetic data, recording commands, exit codes and data checks, measured recovery duration. Otherwise: actual restore drill marked NOT_VERIFIED and approval pending. CRITICAL: Do not describe `flyway repair` or `flyway baseline` as a database rollback mechanism. Do not automatically revert V26 or delete seeded permissions. Flyway repair is not a substitute for restoring a database. Use reviewed compensating migrations or tested recovery/restore procedures where applicable.

---

## 2. BACKUP & RECOVERY PREREQUISITES — EXACT UNMET REQUIREMENTS

| Category | Requirement | Status | Notes |
|----------|-------------|--------|-------|
| **Backup Procedure Execution** | PostgreSQL `pg_dump` backup created and verified | NOT_PERFORMED — No backup yet executed in current environment | Backup procedure documented in docs/operations/backup-restore.md; checksum verification not yet run |
| **Restore Drill Performance** | `pg_restore` to test database successfully | NOT_PERFORMED — No restore drill performed | Restore procedure documented in docs/operations/backup-restore.md; not yet executed |
| **Critical Data Tables Validation** | Patient records, subscriptions, admissions, lab results counted and intact | NOT_VERIFIED — No restore drill completed | Validation will occur after restore drill; counts and integrity checks |
| **RPO Measured** | Time interval between backups defined | NOT_MEASURED — No drills performed | RPO target ≤ 1 hour (daily backups) per 05_VERIFICATION_EVIDENCE.md §9.5; actual RPO to be measured during drill |
| **RTO Measured** | Time from restore start to application healthy | NOT_MEASURED — No drills performed | RTO target ≤ 4 hours (full restore) per 05_VERIFICATION_EVIDENCE.md §9.5; actual RTO to be measured during drill |
| **Data Integrity Confirmed** | No data loss after restore; all expected records present | NOT_VERIFIED — No restore drill completed | Will be confirmed after restore drill with synthetic data |
| **Rollback to V25 Baseline** | Verified if restore fails | NOT_TESTED — No restore drill performed | Flyway manual rollback procedure available in docs/operations/rollback.md; not yet validated |
| **Restore Drill Report** | Compiled and attached to RA-007 | NOT_COMPILED — Drill not yet performed | Report will include commands, exit codes, data checks, measured recovery duration |

**Summary**: Backup and recovery procedures documented (docs/operations/backup-restore.md; docs/operations/disaster-recovery.md; docs/operations/rollback.md). RPO/RTO targets documented (≤ 1 hour / ≤ 4 hours). Approval pending DevOps — backup/restore drill must be performed with synthetic data in a safe, authorized disposable environment; RPO/RTO measured; data integrity documented; or marked NOT_VERIFIED if no disposable environment available. CRITICAL: Do not describe `flyway repair` or `flyway baseline` as a database rollback mechanism. Do not automatically revert V26 or delete seeded permissions. Flyway repair is not a substitute for restoring a database. Use reviewed compensating migrations or tested recovery/restore procedures where applicable.

---

## 2. CURRENT BACKUP & RECOVERY STATE

### 2.1 Backup Procedures (Documented but Not Yet Tested)

## 2. CURRENT BACKUP & RECOVERY STATE

### 2.1 Backup Procedures (Documented but Not Yet Tested)

| Procedure | Status | Documentation | Notes |
|-----------|--------|---------------|-------|
| PostgreSQL `pg_dump` backup | DOCUMENTED | docs/operations/backup-restore.md | Full database dump procedure |
| PostgreSQL `pg_restore` restore | DOCUMENTED | docs/operations/backup-restore.md | Restore from dump procedure |
| Backup encryption | NOT_CONFIGURED | — | Backup encryption not yet configured; docs outline requirements |
| Incremental backups | NOT_IMPLEMENTED | — | Full backup only currently documented |
| Backup schedule | NOT_DEFINED | — | Frequency (daily, hourly, etc.) not yet set |
| Retention policy | NOT_DEFINED | — | How long backups retained not yet defined |
| Backup verification | NOT_PERFORMED | — | No checksum/integrity verification documented |

### 2.2 Restore Procedures (Documented but Not Yet Tested)

| Procedure | Status | Documentation | Notes |
|-----------|--------|---------------|-------|
| `pg_restore` from latest backup | DOCUMENTED | docs/operations/backup-restore.md | Procedure documented; not yet executed |
| Point-in-time recovery (PITR) | NOT_IMPLEMENTED | — | Not yet configured; WAL archiving needed |
| Disaster recovery failover | NOT_TESTED | — | docs/operations/disaster-recovery.md exists; not drilled |
| Cross-region restore | NOT_TESTED | — | If multi-region deployment; not yet tested |
| Restore time validation | NOT_PERFORMED | — | RPO/RTO not yet measured |

### 2.3 Disaster Recovery Plan (Exists but Not Drilled)

| Document | Status | Content | Notes |
|----------|--------|---------|-------|
| DR trigger conditions | DOCUMENTED | docs/operations/disaster-recovery.md | When DR is triggered; conditions listed |
| RPO/RTO targets | NOT_MEASURED | — | Not yet quantified; docs outline measurement approach |
| Failover procedures | DOCUMENTED | docs/operations/disaster-recovery.md | Step-by-step failover process |
| DR drill schedule | NOT_SCHEDULED | — | No drills performed yet |
| Contact responsibilities | DOCUMENTED | docs/operations/disaster-recovery.md | Roles and contacts listed |
| Recovery validation | NOT_PERFORMED | — | No post-restore validation procedure |

---

## 3. RESTORE DRILL REQUIREMENTS

### 3.1 Pre-Drill Checklist

| Item | Status | Action Required |
|------|--------|-----------------|
| PostgreSQL database backup exists | NOT_VERIFIED | Create fresh backup before drill |
| Backup integrity verified (checksum) | NOT_PERFORMED | Run pg_dump checksum validation |
| Restore environment prepared | NOT_READY | Target database ready for restore |
| Rollback plan ready | READY | docs/operations/rollback.md available |
| Stakeholder notification | NOT_PERFORMED | Notify relevant teams before drill |
| Downtime window scheduled | NOT_SCHEDULED | Define maintenance window |
| Data preservation check | NOT_PERFORMED | Confirm no active data loss risk |

### 3.2 Restore Drill Steps

| Step | Action | Expected Outcome |
|------|--------|------------------|
| 1. Identify latest backup | `pg_dump` latest dump file | Identify most recent valid backup |
| 2. Verify backup integrity | Checksum comparison (`pg_dump --check`) | Backup not corrupted |
| 3. Restore to test database | `pg_restore` to separate DB | Data restored successfully |
| 4. Validate data integrity | Query critical tables; compare counts | All expected data present |
| 5. Validate application connectivity | Start app against restored DB | App connects and operates |
| 6. Measure RPO/RTO | Time from backup to restore ready | RPO/RTO metrics recorded |
| 7. Rollback if needed | Flyway revert to V25 if issues | Application returns to V25 baseline |
| 8. Document results | Restore drill report | Evidence for RA-007 approval |

### 3.3 RPO/RTO Targets (To Be Defined)

| Metric | Current | Target | Measurement Method |
|--------|---------|--------|-------------------|
| Recovery Point Objective (RPO) | NOT_MEASURED | — | Time between backups; define SLA |
| Recovery Time Objective (RTO) | NOT_MEASURED | — | Time to restore + validate; define SLA |
| Backup frequency | NOT_DEFINED | — | Daily, hourly, or real-time |
| Restore test frequency | NEVER_PERFORMED | — | First drill needed; schedule quarterly |

---

## 4. APPROVAL REQUEST

**Request:** Perform and validate backup & restore drill for HMS SaaS v0.1.0-SNAPSHOT; confirm RPO/RTO targets and data integrity after restore.

**Condition:** Backup procedure executed; restore drill performed on test database; RPO/RTO measured; data integrity confirmed; results documented.

**Success Criteria (for RA-007 approval grant):**
- PostgreSQL `pg_dump` backup created and verified (checksum)
- `pg_restore` performed to test database successfully
- Critical data tables validated (patient records, subscriptions, admissions, lab results)
- RPO measured: time interval between backups defined (e.g., daily at midnight)
- RTO measured: time from restore start to application healthy (target: < 30 min or defined SLA)
- Data integrity confirmed: no data loss after restore; all expected records present
- Rollback to V25 baseline verified if restore fails
- Restore drill report compiled and attached to RA-007

**Approval Outcome:**
- [ ] **APPROVE** — Grant backup & recovery validation; drill completed; RPO/RTO documented; proceed to RA-008 (clinical governance approval)
- [ ] **DEFER** — Restore drill failed or issues identified; specify remediation needed
- [ ] **REJECT** — Backup/restore procedures inadequate; must be fixed before proceeding

---

## 5. EVIDENCE PACKAGE REFERENCE

| Evidence File | Location | Contents |
|---------------|----------|----------|
| Backup-restore guide | docs/operations/backup-restore.md | pg_dump/pg_restore procedures; encryption; retention; DR considerations |
| Disaster recovery plan | docs/operations/disaster-recovery.md | DR trigger conditions; RPO/RTO measurement; failover procedures; contacts |
| Rollback guide | docs/operations/rollback.md | Flyway manual rollback; JAR deployment rollback; risk assessment; decision tree |
| Verification evidence | 05_VERIFICATION_EVIDENCE.md | Operational readiness summary; backup configuration status |
| Master TODO | 01_MASTER_TODO.md | Backup and recovery tasks tracked across phases |
| Progress log | 02_PROGRESS_LOG.md | Execution tracking and blocker inventory |

**Report generated:** 2026-10-14  
**Next review:** After restore drill performed and RPO/RTO measured  
**Approval ID tracking:** RA-007 in 23_RELEASE_APPROVAL_REGISTER.md