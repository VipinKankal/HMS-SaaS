# HMS SaaS — Backup and Restore Drill Procedure

## Purpose
Perform a backup and restore drill using disposable PostgreSQL with synthetic/test data.
Do not restore into a real existing environment without explicit authorization (RA-007).

## Scope
- Database: PostgreSQL `hms_test` (Testcontainers disposable instance)
- Data: Synthetic/test records only (no real patient data)
- Documents: Synthetic file uploads (base64-encoded test content)
- Recovery Point Objective (RPO): ≤1 hour (daily backup schedule)
- Recovery Time Objective (RTO): ≤4 hours (full database restore)

## Drill Prerequisites

### 1. Infrastructure
- Testcontainers-managed PostgreSQL v14+ instance (fresh, disposable)
- pg_dump and pg_restore installed (PostgreSQL client tools)
- Sufficient disk space for backup (typically 2-5x database size)
- Java application artifact (`hms-saas-0.1.0-SNAPSHOT.jar`) available

### 2. Test Data Preparation
- Seed synthetic data via Flyway V26 (84 permission codes, organization/branch setup)
- Create test records across domains (admissions, lab results, documents, reports, subscriptions)
- Record baseline record counts per table before drill

### 3. Backup Procedure

#### 3.1 Full Database Backup (pg_dump custom format)
```bash
pg_dump -h <host> -U <user> -d hms_test \
    --no-owner --no-acl -Fc -Fc \
    -v -f /path/to/backups/hms_test_$(date +%Y%m%d_%H%M%S).backup
```

#### 3.2 Schema-Only Backup
```bash
pg_dump -s -h <host> -U <user> -d hms_test \
    --no-owner --no-acl -v \
    -o /path/to/backups/hms_test_schema_$(date +%Y%m%d).sql
```

#### 3.3 Data-Only Backup
```bash
pg_dump -a -h <host> -U <user> -d hms_test \
    --no-owner --no-acl -v \
    -o /path/to/backups/hms_test_data_$(date +%Y%m%d).sql
```

#### 3.4 Backup Integrity Validation
After backup creation, verify:
```bash
pg_restore -h <host> -U <user> -d hms_test --no-owner --no-acl -v \
    /path/to/backups/hms_test.backup --list
```
Verify:
- All expected tables present
- Foreign key constraints valid
- Critical data intact (organizations, branches, admin users)
- Flyway consistent (`flyway info`)

### 4. Restore Procedure

#### 4.1 Prerequisites
- Disposable PostgreSQL instance (newly provisioned, not overwriting existing data)
- Latest backup file available
- PostgreSQL version compatible with backup format
- Sufficient disk space for restore

#### 4.2 Restore from Custom Format Backup
```bash
pg_restore -h <host> -U <user> -d <new_db_name> \
    --no-owner --no-acl -v /path/to/backup/hms_test.backup
```

#### 4.3 Restore Schema + Data (separate)
```bash
psql -h <host> -U <user> -d <new_db_name> -f <path>/hms_test_schema.sql
psql -h <host> -U <user> -d <new_db_name> -f <path>/hms_test_data.sql
```

#### 4.4 Point-in-Time Recovery (PITR)
```bash
# Requires WAL archiving configuration (postgresql.conf):
# wal_level = minimal (or replica)
# archive_mode = on
# archive_command = 'cp %p /path/to/wal_archive/%f'
# backup_d = /path/to/backups

pg_restore -T "2023-10-14T20:00:00Z" -h <host> -U <user> -d <db_name> \
    --no-owner --no-acl -v /path/to/backup/hms_test.backup
```

### 5. Post-Restore Validation

After restore, verify:
- [ ] Database starts successfully
- [ ] All expected tables and columns present
- [ ] Key foreign key constraints valid
- [ ] Critical data intact (organizations, branches, admin users)
- [ ] Flyway migrations consistent (`flyway info`)
- [ ] Application Spring context starts successfully
- [ ] Health endpoint `/actuator/health` returns healthy
- [ ] Record measured recovery duration (RTO)

### 5. Data Integrity Verification
- [ ] Compare record counts vs pre-drill baseline
- [ ] Verify key entity integrity (patients, admissions, bills, subscriptions)
- [ ] Check audit trail completeness
- [ ] Confirm foreign key constraints valid
- [ ] Run repository-level integrity checks

### 5. Recovery Time Measurement
Record:
- RTO = Time from restore start to health endpoint returning healthy
- RPO = Time since last successful backup at point of "failure" (synthetic)

### 6. Document and Object Storage Backup
- Document files stored in configured provider (local disk for test)
- Backup using `rsync` or cloud provider native capabilities
- Versioning enabled for document bucket (if S3/minIO)
- Lifecycle policy: transition to Glacier after 365 days, expire after 2555 days

### 7. Rollback Considerations
Flyway repair/baseline is NOT a substitute for database rollback.
Do not execute `Flyway clean` on a real existing environment.
Flyway repair/baseline can only reset to baseline version; cannot rollback to previous migration.

## Drill Schedule

### Tabletop Exercise (Quarterly)
- Discussion-based, no data recovery
- Validate drill steps and responsibilities
- Identify gaps and improvements
- Duration: 2 hours

### Full DR Drill (Annually)
- Actual restore with synthetic/test data
- Measure RPO and RTO
- Test all recovery steps
- Duration: 4-8 hours (depends on database size)
- **Last DR drill**: Not yet performed (RA-007 PENDING in release approval register)
- **Next DR drill**: To be scheduled after infrastructure provisioning

## Failure Escalation

If backup or restore drill fails:
1. **Record the failure** with exit codes and error details
2. **Notify DevOps** and infrastructure team
2. **Esale to leadership** if critical data loss risk
3. **Retry** after fixes; do not claim success based on incomplete drill
4. **Update documentation** with lessons learned

## RA-007 Approval Evidence Checklist

| Item | Status | Evidence |
|------|--------|----------|
| Backup policy documented | ☐ | docs/operations/backup-restore.md |
| Restore procedure documented | ☐ | docs/operations/rollback.md / docs/operations/disaster-recovery.md |
| Drill script prepared | ☐ | backup_scripts/backup_hms_test.bat, restore_hms_test.bat |
| RPO/RTO documented | ☐ | ≤1 hour RPO, ≤4 hour RTO (targets) |
| Retention policy documented | ☐ | 30 days full, 90 schema, 1-year off-site |
| Encryption requirements documented | ☐ | AES-256 or GPG for backups at rest |
| IAM access requirements documented | ☐ | Only backup administrators and DR team |
| Integrity validation procedure | ☐ | pg_restore --list verification |
| Failure escalation documented | ☐ | DevOps + leadership notification |
| Restill drill schedule | ☐ | Quarterly tabletop + annually full drill |
| RA-007 approval obtained | ☐ | Pending — DRAFT in release approval register |

## Evidence Recording

| Metric | Value | Owner | Date |
|--------|-------|-------|------|
| RPO achieved | TBD | DevOps | DR drill date |
| RTO achieved | TBD | DevOps | DR drill date |
| Record count after restore | TBD | DevOps | DR drill date |
| Exit codes (pg_dump, pg_restore) | TBD | DevOps | DR drill date |
| Flyway consistency (post-restore) | Pass/Fail | DevOps | DR drill date |
| Application startup (post-restore) | Pass/Fail | DevOps | DR drill date |

---

**Last updated**: 2026-10-14
**Next DR drill**: To be scheduled after infrastructure provisioning
**RA-007 status**: DRAFT in release approval register