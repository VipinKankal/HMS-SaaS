# HMS SaaS — Backup and Restore Guide

## Overview
This document describes the backup and restore procedures for the HMS SaaS application. All procedures must be performed against disposable PostgreSQL instances with synthetic/test data first. Do not restore into a real existing environment without explicit authorization.

## Database Backup Procedure

### 1. Using pg_dump (recommended)
```bash
# Full database backup
pg_dump -h <host> -U <user> -d hms_test --format=custom -Fc -v \
    -f /path/to/backup/hms_test_$(date +%Y%m%d_%H%M%S).backup

# Custom options for HMS SaaS
pg_dump -h localhost -U sa -d hms_test \
    --no-owner --no-acl \
    -Fc -f /path/to/backup/hms_test_backup.backup
```

### 2. Using PostgreSQL shell commands
```bash
# Full backup
pg_dump -Fc hms_test > /path/to/backup/hms_test_$(date +%Y%m%d).sql

# Schema-only backup (no data)
pg_dump -s hms_test > /path/to/backup/hms_test_schema_$(date +%Y%m%d).sql

# Data-only backup (no schema)
pg_dump -a hms_test > /path/to/backup/hms_test_data_$(date +%Y%m%d).sql
```

### 3. Automated backup script
```bash
#!/bin/bash
# HMS SaaS Backup Script
# Usage: ./backup_hms.sh <backup_dir>

set -e

BACKUP_DIR="${1:-/path/to/backups}"
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
BACKUP_NAME="hms_test_${TIMESTAMP}"

# Create backup directory
mkdir -p "${BACKUP_DIR}/${TIMESTAMP}"

# Perform logical backup
pg_dump -h localhost -U sa -d hms_test \
    --no-owner --no-acl \
    -Fc "${BACKUP_DIR}/${TIMESTAMP}/hms_test_${TIMESTAMP}.backup"

# Also save schema separately for reference
pg_dump -s -h localhost -U sa -d hms_test --no-owner --no-acl \
    "${BACKUP_DIR}/${TIMESTAMP}/hms_test_schema_${TIMESTAMP}.sql"

echo "Backup completed: ${BACKUP_DIR}/${TIMESTAMP}"
 retention=${RETENTION_DAYS:-30}

# Clean old backups (keep last $retention days)
find "${BACKUP_DIR}" -maxdepth 1 -type d -mtime +${retention} -exec rm -rf {} \;
```

### 4. Backup schedule
- **Full database backup**: Daily at 02:00 UTC
- **Schema backup**: Weekly on Sunday at 03:00 UTC
- **WAL (Write-Ahead Log) archiving**: Continuous, retained per policy

### 5. Backup encryption
- Backups at rest must be encrypted using AES-256 or GPG encryption
- Example: `gpg --symmetric --cipher-algo AES256 hms_test_20231014.backup`
- Encryption keys must be stored separately from backup media
- Key access restricted to authorized personnel only

### 6. Backup access restriction
- Backup directories must have OS-level access restrictions (owner=root, permissions=750)
- Encryption keys separate from backup media
- Access logged and monitored
- Minimum principle: only backup administrators and disaster recovery team

### 7. Backup retention
- **Full backups**: 30 days minimum
- **Schema backups**: 90 days minimum
- **WAL archives**: Per jurisdiction requirements (HIPAA: 6 years minimum, GDPR: as required)
- **Off-site rotation**: Monthly full backups retained for 1 year, then archived

## Restore Procedure

### 1. Prerequisites
- Disposable PostgreSQL instance (newly provisioned, not overwriting existing data)
- Latest backup file available
- PostgreSQL version compatible with backup format
- Sufficient disk space for restore

### 2. Restore from custom format backup
```bash
# Restore full database
pg_restore -h localhost -U sa -d hms_test --no-owner --no-acl -v /path/to/backup/hms_test.backup

# Or using psql with SQL dump
psql -h localhost -U sa -d hms_test -f /path/to/backup/hms_test_schema.sql
psql -h localhost -U sa -d hms_test -f /path/to/backup/hms_test_data.sql
```

### 3. Restore validation
After restore, verify:
- [ ] Database starts successfully
- [ ] All expected tables and columns present
- [ ] Key foreign key constraints valid
- [ ] Critical data intact (organizations, branches, admin users)
- [ ] Flyway migrations consistent (run `flyway info`)
- [ ] Application Spring context starts successfully
- [ ] Health endpoint `/actuator/health` returns healthy

### 4. Point-in-time recovery (PITR)
```bash
# Setup PITR
postgresql.conf settings:
  wal_level = minimal (or replica)
  archive_mode = on
  archive_command = 'cp %p /path/to/wal_archive/%f'
  backup_d = /path/to/backups

# Restore to point-in-time
pg_restore -T "2023-10-14T20:00:00Z" -h localhost -U sa -d hms_test --no-owner --no-acl -v /path/to/backup/hms_test.backup
```

## Document and Object Storage Backup

### 1. Document storage backup
- Document files stored in configured provider (local disk, S3, minIO)
- Backup using cloud provider native capabilities or `rsync`
- Example S3 backup: `aws s3 sync s3://hms-documents/ /path/to/local/backup/hms-documents/`
- Versioning enabled for document bucket
- Lifecycle policy: transition to Glacier after 365 days, expire after 2555 days

### 2. Report storage backup
- Report exports stored in configured location
- Backup using same approach as document storage
- Retention: 30 days active, 90 days archived

### 3. Object storage consistency check
```bash
# Verify S3 bucket versioning
aws s3api get-bucket-versioning --bucket hms-documents

# Verify object integrity (MD5/Etag check)
aws s3api head-object --bucket hms-documents --key <document-key>
```

## Disaster Recovery Considerations

### 1. Recovery Time Objective (RTO)
- **Target**: 4 hours maximum for full database restore
- **Actual**: Depends on database size, network bandwidth, PostgreSQL performance
- **Measurement**: Time from restore start to health endpoint returning healthy

### 2. Recovery Point Objective (RPO)
- **Target**: Maximum 1 hour data loss (daily backup schedule)
- **Actual**: Depends on backup frequency and WAL archiving configuration
- **Measurement**: Time between last successful backup and point of failure

### 3. Failover considerations
- **Database failover**: Use PostgreSQL streaming replication with hot standby
- **Application failover**: Modular monolith JAR can run on any JVM container
- **DNS failover**: Configure DNS TTL and backup endpoints
- **DNS**: Update records to point to standby instance

### 4. Disaster recovery contacts and responsibilities
| Role | Name | Contact | Responsibility |
|------|------|---------|----------------|
| DR Lead | TBD | TBD | Coordinate DR exercise, validate RPO/RTO |
| Database Admin | TBD | TBD | Perform database restore, validate data integrity |
| Application Admin | TBD | TBD | Deploy restored application, verify functionality |
| Clinical Lead | TBD | TBD | Validate clinical workflows with restored data |
| Legal Counsel | TBD | TBD | Confirm data integrity for compliance purposes |
| DevOps | TBD | TBD | Coordinate infrastructure, monitor restore process |

### 4. DR exercise schedule
- **Tabletop exercise**: Quarterly (no data recovery, discussion-based)
- **Full DR drill**: Annually (actual restore with synthetic data, measure RPO/RTO)
- **Last DR drill**: Not yet performed (RA-007 PENDING in release approval register)
- **Next DR drill**: To be scheduled after infrastructure provisioning

## Rollback Procedure

### 1. When to rollback
- Critical bug deployed to production
- Migration introduces data corruption
- Configuration change causes outage
- Security vulnerability exploitation

### 2. Rollback using Flyway
```bash
# Check current migration version
flyway info -url=jdbc:postgresql://<host>:5432/hms_test -user=<user> -password=<password>

# Rollback to previous version
flyway repair
flyway baseline <V25_version_number>
flyway migrate
```

### 3. Manual rollback steps
1. Stop the application (Ctrl+C or kill the Java process)
2. Migrate to previous Flyway version:
   ```
   flyway -url=jdbc:postgresql://<host>:5432/hms_test -user=<user> -password=<password>
   baseline V25_version_number
   flyway migrate
   ```
3. Verify database schema at V25 baseline
4. Restart application with V25 baseline
5. Validate all critical workflows functioning
6. Conduct post-incident review

### 4. Application rollback (JAR deployment)
1. Stop current Java process: `kill -TERM <pid>` or `Ctrl+C`
2. Deploy previous JAR version: `java -jar hms-saas-0.1.0-SNAPSHOT-V25.jar`
3. Verify application startup and health endpoints
4. Validate critical patient-facing workflows
5. Conduct post-incident review

### 5. Rollback validation
- [ ] Application starts successfully at V25 baseline
- [ ] Health endpoint returns healthy status
- [ ] Critical workflows (admission, lab results, billing) functional
- [ ] No data loss verified (compare V25 vs V26 schema)
- [ ] Audit trail intact for rollback period

## Operational Guidelines

### 1. Backup verification
- **Monthly**: Restore test to disposable environment; validate data integrity
- **Quarterly**: Verify encryption; check access logs; confirm retention policy
- **Annually**: Full DR drill with RPO/RTO measurement; update documentation

### 2. What NOT to do
- Do not execute `Flyway clean` on a real existing environment
- Do not restore backups into a production environment without authorization
- Do not keep encryption keys with backup media
- Do not skip backup verification steps
- Do not claim backups work based solely on written documentation

### 3. Compliance requirements
- Backups containing PHI must be encrypted at rest
- Access to backups must be logged and auditable
- Retention periods must meet applicable regulations (HIPAA: 6 years minimum for PHI)
- Backup media must be physically secured if offline
- Dispose of backups securely when retention period expires

### 4. References
- See 23_RELEASE_APPROVAL_REGISTER.md RA-007 for backup & recovery validation status
- See disaster-recovery.md for full disaster recovery plan
- See rollback.md for rollback procedures
- Healthcare data regulations: HIPAA (USA), GDPR (EU), local healthcare data laws