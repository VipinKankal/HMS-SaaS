# HMS SaaS — Disaster Recovery Plan

## Overview
This document provides the disaster recovery plan for the HMS SaaS application. All recovery procedures must be tested against disposable PostgreSQL instances with synthetic/test data. Do not perform recovery into a real existing environment without explicit authorization.

## DR Trigger Conditions
A disaster recovery exercise or actual recovery is triggered by any of the following:
- Complete database failure (primary instance unreachable)
- Critical data corruption detected
- Ransomware or security breach affecting database
- Natural disaster affecting primary data center
- Sustained infrastructure failure exceeding RTO

## DR Activation Steps

### 1. Assessment
- [ ] Confirm disaster condition exists
- [ ] Assess impact scope (data loss, user impact, compliance impact)
- [ ] Determine if DR exercise or actual recovery
- [ ] Notify DR Lead and stakeholder contacts

### 2. Infrastructure Provisioning
- [ ] Provision new PostgreSQL instance (disposable, synthetic data preferred)
- [ ] Configure network connectivity
- [ ] Restore from latest backup (see backup-restore.md)
- [ ] Validate database integrity

### 3. Application Recovery
- [ ] Deploy HMS SaaS JAR to new environment
- [ ] Configure HMS_* environment variables for new instance
- [ ] Update DNS/load balancer if applicable
- [ ] Validate health endpoint: `/actuator/health`
- [ ] Validate critical workflows (admission, lab results, billing)

### 4. Data Validation
- [ ] Compare record counts vs pre-disaster baseline
- [ ] Verify key entity integrity (patients, admissions, bills, subscriptions)
- [ ] Check audit trail completeness
- [ ] Confirm foreign key constraints valid
- [ ] Run repository-level integrity checks

### 4. Sign-off
- [ ] DR Lead confirms recovery complete
- [ ] Clinical Lead validates clinical data integrity
- [ ] Legal counsel confirms no compliance violations introduced
- [ ] Product confirms business data intact
- [ ] Formal DR complete declaration

## RPO and RTO Measurement

### 1. Recovery Point Objective (RPO)
- **Target**: ≤ 1 hour data loss maximum
- **Measurement**: `RPO = (Time of failure - Time of last successful backup)`
- **Actual**: Depends on backup schedule (daily full backups) and WAL archiving
- **Record**: Record in DR exercise log

### 2. Recovery Time Objective (RTO)
- **Target**: ≤ 4 hours from disaster declaration to full recovery
- **Measurement**: `RTO = Time of full recovery - Time of disaster declaration`
- **Measurement includes**: Infrastructure provisioning, restore, validation, sign-off
- **Record**: Record in DR exercise log

### 3. RPO/RTO Records (DR Exercise Log)
| Drill Date | Disaster Type | RPO Achieved | RTO Achieved | Notes |
|------------|--------------|-------------|-------------|-------|
| TBD | Full restore | TBD | TBD | First DR drill (RA-007 pending) |

## Failover Procedures

### 1. Database Failover (PostgreSQL Streaming Replication)
If using streaming replication:
1. Promote standby to primary: `pg_ctl promote`
2. Update application configuration to point to new primary
3. Validate connection pooling (HikariCP)
4. Verify health endpoint
5. Failback when primary restored

### 2. Application Failover
The HMS SaaS modular monolith JAR can run on any JVM container:
1. Stop current instance
2. Deploy JAR to alternate environment (Linux server, Docker, etc.)
3. Configure environment variables for new database
4. Start application
5: Validate health and critical workflows

### 3. DNS Failover
If using DNS-based load balancing:
1. Update DNS TTL to short duration (5 minutes)
2. Update A records to point to standby instance
3. Validate resolution
4. Monitor traffic shift
5. Restore original DNS when primary recovered

## DR Exercise Schedule

### 1. Tabletop Exercise (Quarterly)
- Discussion-based, no data recovery
- Validate DR plan steps and responsibilities
- Identify gaps and improvements
- Update contact information
- Duration: 2 hours

### 2. Full DR Drill (Annually)
- Actual restore with synthetic/test data
- Measure RPO and RTO
- Validate all recovery steps
- Test communication chains
- Duration: 4-8 hours (depends on database size)
- **Last DR drill**: Not yet performed (RA-007 PENDING in release approval register)
- **Next DR drill**: To be scheduled after infrastructure provisioning

### 3. Post-DR Exercise Review
- [ ] Document RPO and RTO achieved
- [ ] Identify gaps and improvement items
- [ ] Update DR plan and documentation
- [ ] Update contact list
- [ ] Confirm budget for next drill
- [ ] Record lessons learned

## Contacts and Responsibilities

| Role | Name | Email | Phone | Responsibility |
|------|------|-------|-------|----------------|
| DR Lead | TBD | TBD | TBD | Coordinate DR exercise, validate RPO/RTO, final sign-off |
| Database Admin | TBD | TBD | TBD | Perform database restore, validate data integrity |
| Application Admin | TBD | TBD | TBD | Deploy restored application, verify functionality |
| Clinical Lead | TBD | TBD | TBD | Validate clinical data integrity with restored data |
| Legal Counsel | TBD | TBD | TBD | Confirm no compliance violations introduced by restore |
| DevOps | TBD | TBD | TBD | Coordinate infrastructure, monitor restore process, |
| Product Manager | TBD | TBD | TBD | Validate business data integrity, coordinate product-related recovery |
| Clinical Governance Board Chair | TBD | TBD | TBD | Formal approval for recovery involving patient data |

## Post-DR Exercise Checklist
- [ ] RPO and RTO documented and within targets
- [ ] All critical workflows verified with restored data
- [ ] Audit trail intact and validated
- [ ] Data integrity confirmed (record counts, foreign keys, constraints)
- [ ] DR plan updated with lessons learned
- [ ] Contact information updated
- [ ] Budget approved for next drill
- [ ] DR exercise report filed and distributed
- [ ] Next drill date scheduled

## Compliance and Legal Notes
- All DR exercises must document what data was accessed/restored
- PHI-containing backups must remain encrypted at rest
- Access to restored PHI must be logged and auditable
- Retention of DR exercise records must meet applicable regulations
- Legal counsel must sign off on any recovery involving real patient data
- Do not claim HIPAA/HMIS compliance without formal evidence

## References
- See backup-restore.md for detailed backup and restore procedures
- See rollback.md for rollback procedures
- See 23_RELEASE_APPROVAL_REGISTER.md RA-007 for backup & recovery validation status
- Healthcare data regulations: HIPAA (USA), GDPR (EU), local healthcare data laws
- Disaster recovery standards: NFPA 1600, ISO 22301