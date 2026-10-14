# HMS SaaS — Rollback Guide

## Overview
This document describes the rollback procedures for the HMS SaaS application. Rollback may be necessary when a deployment introduces critical bugs, data corruption, or configuration errors that cannot be resolved quickly.

## When to Rollback
Rollback is appropriate when any of the following conditions exist:
- Critical bug in production affecting patient-facing workflows
- Database migration introduces data corruption or constraint violations
- Configuration change causes application outage or data loss
- Security vulnerability exploited in production
- Performance degradation that cannot be quickly resolved
- Any condition where the risk of continuing outweighs the risk of rollback

## Rollback Using Flyway

### 1. Check current migration version
```bash
flyway info -url=jdbc:postgresql://<host>:5432/hms_test -user=<user> -password=<password>
```

Example output:
```
Flyway (v9.21.0)

Database: jdbc:postgresql://localhost:5432/hms_test (PostgreSQL 14.24)
Current version: V26
Versions available: V18, V19, V20, V21, V22, V23, V24, V25, V26
```

### 2. Rollback to previous version
```bash
# Step 1: Repair Flyway (if needed, after failed migration)
flyway repair -url=jdbc:postgresql://<host>:5432/hms_test -user=<user> -password=<password>

# Step 2: Baseline at previous version
# Replace V25_version_number with the actual V25 migration version
flyway baseline -url=jdbc:postgresql://<host>:5432/hms_test -user=<user> -password=<password> V25

# Step 3: Migrate to V25 baseline
flyway migrate -url=jdbc:postgresql://<host>:5432/hms_test -user=<user> -password=<password>
```

### 3. Verify rollback
```bash
# Check migration version after rollback
flyway info -url=jdbc:postgresql://<host>:5432/hms_test -user=<user> -password=<password>
```

Expected output after rollback to V25:
```
Current version: V25
Versions available: V18, V19, V20, V21, V22, V23, V24, V25
```

## Manual Rollback Steps

### 1. Stop the application
```bash
# Method A: Ctrl+C in the foreground process journal
# Method B: Kill the Java process
kill -TERM <pid>
# Or: pkill -f "hms-saas"
```

### 2. Deploy previous version JAR
```bash
# Method A: Deploy V25 JAR
java -jar hms-saas-0.1.0-SNAPSHOT-V25.jar

# Method B: Use Maven to build and deploy
mvn clean package -DskipTests -pl .
java -jar target/hms-saas-0.1.0-SNAPSHOT.jar
```

### 3. Verify application startup
- [ ] Application starts successfully (no startup errors)
- [ ] Health endpoint returns healthy: `/actuator/health`
- [ ] Logs show no critical errors
- [ ] Data consistency checks pass

### 4. Validate critical workflows
- [ ] Admission/create workflow functional
- [ ] Lab result view/enter workflow functional
- [ ] Billing/invoice generation functional
- [ ] Subscription expiry job functional
- [ ] RBAC/authorization functional
- [ ] Tenant isolation functional (cross-org access denied)

### 5. Data integrity verification
- [ ] No unexpected data loss compared to V25 baseline
- [ ] Flyway schema history consistent
- [ ] Key foreign keys valid
- [ ] Critical audit entries preserved
- [ ] No duplicate records introduced

## Rollback Using Flyway Commands

### 1. Flyway repair (if migration failed)
```bash
flyway repair -url=jdbc:postgresql://<host>:5432/hms_test -user=<user> -password=<password>
```
This fixes the Flyware metadata table if a migration failed partway through.

### 2. Flyway baseline (set baseline version)
```bash
# Baseline the current database at V25
flyway baseline \
    -url=jdbc:postgresql://<host>:5432/hms_test \
    -user=<user> \
    -password=<password> \
    V25
```
This records the current schema version as V25 without applying new migrations.

### 3. Flyway migrate (migrate to baseline)
```bash
flyway migrate \
    -url=jdbc:postgresql://<host>:5432/hms_test \
    -user=<user> \
    -password=<password>
```
This applies any migrations from the baseline version upward. Since we're baselining at V25 and the current database is at V26, this effectively migrates backward by ignoring V26.

## Application Rollback (JAR Deployment)

### 1. Stop current instance
```bash
# Find the process ID
ps aux | grep java | grep hms-saas

# Terminate the process
kill -15 <pid>   # Graceful shutdown (wait for finish)
# Or: kill -9 <pid>   # Force shutdown (may lose in-flight requests)

# Or using Docker: docker stop hms-saas
```

### 2. Deploy previous JAR
```bash
# If JARs are stored with version tags
java -jar hms-saas-0.1.0-SNAPSHOT-V25.jar

# Or deploy the previously released version
java -jar /path/to/previous/version/hms-saas-0.1.0-SNAPSHOT.jar
```

### 3. Verify post-rollback state
- [ ] Application starts without errors
- [ ] `/actuator/health` returns `healthy`
- [ ] `/actuator/health` includes detailed information if configured
- [ ] No Java errors in startup log
- [ ] Database migration version at V25 (verify with Flyway info)

### 4. Post-rollback validation checklist
- [ ] Application starts successfully
- [ ] Health endpoint healthy
- [ ] Critical patient-facing workflows functional (admission, lab results, billing)
- [ ] RBAC/authorization working (test with different user roles)
- [ ] Tenant isolation working (cross-organization access denied)
- [ ] No data corruption detected (compare key entity counts vs expected)
- [ ] Audit trail intact
- [ ] No new error logs since rollback
- [ ] Stakeholder notification completed (clinical lead, legal, product)

## Rollback Risks and Mitigation

### 1. Data loss risk
- **Risk**: Rolling back may lose V26 data (new permission seeds, new columns, new records)
- **Mitigation**: Export V26 data before rollback; document what data will be lost; plan V26 re-application

### 2. Incomplete rollback risk
- **Risk**: Partial rollback leaving schema/mixed versions
- **Mitigation**: Use Flyway commands (baseline + migrate) rather than manual steps; verify Flyway info after rollback

### 3. Audit trail gap risk
- **Risk**: Rollback may create inconsistencies in audit trail
- **Mitigation**: Document rollback in audit entries; preserve V26 audit data if possible

### 3. Stakeholder communication risk
- **Risk**: Rollback without proper notification causes confusion
- **Mitigation**: Notify all stakeholders (clinical lead, legal, product, DevOps) before, during, and after rollback

## Post-Rollback Checklist

### 1. Immediate (within 1 hour)
- [ ] Application running at previous version
- [ ] Health endpoint healthy
- [ ] Critical workflows functional
- [ ] Stakeholders notified

### 2. Short-term (within 24 hours)
- [ ] Data integrity verified (key entity counts, foreign keys)
- [ ] Root cause analysis documented
- [ ] Rollback necessity documented in incident report
- [ ] Plan for re-applying fixed V26 migration created

### 3. Long-term (within 1 week)
- [ ] Root cause resolved and verified
- [ ] Fixed V26 migration re-applied to staging/test first
- [ ] All 8 release gates verified in staging
- [ ] Incident report filed and distributed
- [ ] Post-incident review meeting conducted

## Rollback Risk Assessment

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|------------|
| Data loss (V26 features) | Medium | High | Export V26 data before rollback; document losses; plan re-application |
| Schema inconsistency | Low | Medium | Use Flyway commands only; verify Flyway info after |
| Audit trail gap | Low | Medium | Document rollback; preserve V26 audit entries |
| Stakeholder confusion | Medium | Medium | Notify all parties before/ during/ after rollback |
| Extended downtime | Low | High | Have JAR files ready; automate deployment; communicate timeline |
| Regulatory non-compliance | Low | High | Ensure rollback doesn't violate HIPAA/GDPR data retention rules |

## Rollback Decision Tree

```mermaid
flowchart TD
    A[Issue detected in production] --> B{Is issue critical?}
    B -->|No| C[Monitor / attempt fix]
    B -->|Yes| D{Can fix be deployed quickly?}
    D -->|Yes (≤ 1 hour)| E[Deploy fix directly]
    D -->|No (> 1 hour)| F{Rollback reduces risk?}
    F -->|Yes| G[Execute rollback per procedures]
    F -->|No| H[Escalate to leadership / halt operations]
    G --> G1[Flyway rollback: baseline V25 + migrate]
    G --> G2[JAR rollback: deploy V25 previous version]
    G --> G1 & G2[Validate all 8 release gates]
    G --> H1[Post-incident review]
    G --> H2[Document lessons learned]
    G --> I[Re-apply corrected V26 migration]
```

## References
- See backup-restore.md for backup and restore procedures
- See disaster-recovery.md for full disaster recovery plan
- See 21_STAGING_EXECUTION_PLAN.md for staging rollback preparation
- See 23_RELEASE_APPROVAL_REGISTER.md RA-007 for backup & recovery validation status
- Flyway documentation: https://flywaydb.org/
- PostgreSQL documentation: https://www.postgresql.org/docs/