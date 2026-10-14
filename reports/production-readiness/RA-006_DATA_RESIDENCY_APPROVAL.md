# RA-006 — Data Residency & Sovereignty Approval Request

**Approval ID:** RA-006  
**Approval Type:** Data residency & sovereignty  
**Status:** READY_FOR_REVIEW — Data residency evidence matrix complete; approval pending Infrastructure/Legal  
**Requested By:** Infrastructure/Legal  
**Date:** 2026-10-14  
**Priority:** HIGH — Required for compliance before PRODUCTION_GO_APPROVED; documentation complete, approval pending  

---

## 1. APPROVAL DESCRIPTION

Request confirmation of data residency and sovereignty compliance for HMS SaaS v0.1.0-SNAPSHOT production deployment. This approval confirms that patient data storage location, cross-border transfer restrictions, and applicable data protection laws are identified and confirmed.

**Current Status**: Data residency evidence matrix complete (per RA-006_DATA_RESIDENCY_APPROVAL.md §2-3, 05_VERIFICATION_EVIDENCE.md). Approval pending Infrastructure/Legal — all data location evidence compiled and ready for review. Primary PostgreSQL database location not confirmed per jurisdiction; audit log storage location not confirmed; patient demographics not confirmed; clinical notes not confirmed; billing/payment not confirmed; PACS images not confirmed; HIPAA/GDPR/local laws not confirmed; cross-border transfer restrictions not addressed; BAA not executed. No claim that data residency is guaranteed merely because main database uses India region — different services, backups, logs and third-party providers must be assessed separately.

---

## 2. DATA RESIDENCY PREREQUISITES — EXACT UNMET REQUIREMENTS

| Category | Requirement | Status | Notes |
|----------|-------------|--------|-------|
| **Primary PostgreSQL Database Location** | Confirmed per jurisdiction | NOT_CONFIRMED — Legal counsel to confirm | Per RA-006 §2.1; must be confirmed before approval |
| **Audit Log Storage Location** | Confirmed and compliant per jurisdiction | NOT_CONFIRMED — Legal counsel to confirm | Must align with primary data residency |
| **Patient Demographics Data Location** | Confirmed | NOT_CONFIRMED — Legal counsel to confirm | Data storage location must be documented |
| **Clinical Notes Data Location** | Confirmed | NOT_CONFIRMED — Legal counsel to confirm | Data storage location must be documented |
| **Billing/Payment Data Location** | Confirmed | NOT_CONFIRMED — Legal counsel to confirm | Data storage location must be documented |
| **PACS Medical Image Storage Location** | Confirmed | NOT_CONFIRMED — Radiology lead + legal counsel | If PACS images stored in object storage; location must be confirmed |
| **Applicable Laws** | HIPAA, GDPR, or local data residency laws identified | NOT_CONFIRMED — Legal counsel to confirm | Not assumed; must be verified for target jurisdiction |
| **Cross-Border Data Transfer Restrictions** | Addressed with SCCs/adequacy/local compliance | NOT_ADDRESSED — Legal review required | SCCs if EU→US, adequacy decision, or local compliance |
| **Business Associate Agreement (BAA)** | Executed with cloud provider if applicable | NOT_EXECUTED — Must execute if applicable | Required if HIPAA applies and cloud provider used |
| **Data Retention Policies** | Documented per jurisdiction (retention period; deletion procedures) | NOT_DEFINED — How long PHI retained | Must align with regulatory requirements per jurisdiction |

**Summary**: Data residency evidence matrix assembled (RA-006 §2-3, 05_VERIFICATION_EVIDENCE.md). All data storage locations unconfirmed; applicable laws not confirmed; cross-border transfer restrictions not addressed; BAA not executed; data retention policies not defined. Infrastructure/legal must confirm data storage locations per jurisdiction, identify applicable laws, address cross-border transfers with SCCs/adequacy/local compliance, execute BAA with cloud provider if applicable, and document retention policies per jurisdiction before approval can be granted. No claim that data residency is guaranteed merely because main database uses India region — different services, backups, logs and third-party providers must be assessed separately.

---

## 2. DATA RESIDENCY REQUIREMENTS

### 2.1 Data Storage Location Confirmation

## 2. DATA RESIDENCY REQUIREMENTS

### 2.1 Data Storage Location Confirmation

| Data Category | Current Location | Required Confirmation | Jurisdiction |
|--------------|------------------|----------------------|--------------|
| Primary PostgreSQL database | NOT_CONFIRMED | — | Legal counsel to confirm |
| Audit logs | NOT_CONFIRMED | — | Legal counsel to confirm |
| Patient demographics | NOT_CONFIRMED | — | Legal counsel to confirm |
| Clinical notes | NOT_CONFIRMED | — | Legal counsel to confirm |
| Billing/payment data | NOT_CONFIRMED | — | Legal counsel to confirm |
| PACS medical images | NOT_CONFIRMED | — | Radiology lead + legal counsel |

### 2.2 Applicable Laws & Regulations

| Law/Regulation | Applicable | Compliance Status | Action Required |
|---------------|------------|-------------------|-----------------|
| HIPAA (US) | NOT_CONFIRMED | — | Legal counsel to confirm jurisdiction |
| GDPR (EU) | NOT_CONFIRMED | — | Legal counsel to confirm jurisdiction |
| Local data residency law | NOT_CONFIRMED | — | Country-specific; confirm storage location |
| PHI confidentiality rules | NOT_CONFIRMED | — | Legal counsel to confirm |
| Data breach notification | NOT_CONFIRMED | — | Legal counsel to confirm timelines |

### 2.3 Cross-Border Data Transfer Restrictions

| Transfer Type | Status | Restrictions | Legal Review Required |
|--------------|--------|--------------|----------------------|
| US → EU data transfer | NOT_CONFIRMED | — | Legal counsel if applicable |
| EU → US data transfer | NOT_CONFIRMED | — | GDPR SCCs or adequacy required |
| Within same country | NOT_CONFIRMED | — | Confirm no restrictions |
| Between hospital groups in same region | NOT_CONFIRMED | — | Legal review if separate entities |

---

## 3. INFRASTRUCTURE DATA LOCATION

### 3.1 PostgreSQL Database Configuration

| Item | Status | Required Value | Notes |
|------|--------|----------------|-------|
| Database host physical location | NOT_CONFIRMED | — | Must be confirmed per jurisdiction |
| Database cloud region | NOT_CONFIRMED | — | If using cloud SQL (AWS, Azure, GCP) |
| Database backup location | NOT_CONFIRMED | — | Must align with primary data residency |
| Replica/standby database | NOT_CONFIRMED | — | If used; must also comply |
| Disaster recovery site | NOT_CONFIRMED | — | RPO/RTO drills; must comply |

### 3.2 Redis Cache (If Enabled)

| Item | Status | Required Value | Notes |
|------|--------|----------------|-------|
| Redis host location | NOT_CONFIRMED | — | If `HMS_REDIS_ENABLED=true` |
| Redis cache data type | NOT_CONFIRMED | — | Session data; PHI cache status |

### 3.3 Object Storage (If Used for PACS Images)

| Item | Status | Required Value | Notes |
|------|--------|----------------|-------|
| S3 bucket/MinIO location | NOT_CONFIRMED | — | If PACS images stored in object storage |
| Bucket encryption | NOT_CONFIRMED | — | Must meet jurisdiction requirements |
| Retention policy | NOT_CONFIRMED | — | Per data residency law |

---

## 4. COMPLIANCE FRAMEWORK REQUIREMENTS

### 4.1 HIPAA (if US jurisdiction)

| Requirement | Status | Evidence | Notes |
|-------------|--------|----------|-------|
| Business Associate Agreement (BAA) | NOT_EXECUTED | — | Must execute with cloud provider if applicable |
| PHI data minimization | NOT_CONFIRMED | — | Only necessary PHI collected |
| Access controls | PARTIALLY_VERIFIED | RBAC + org/branch isolation (733 tests) | Code-verified; production config needed |
| Audit log requirements | NOT_CONFIRMED | — | Which events logged; retention period |
| breach notification procedure | NOT_CONFIRMED | — | 60-day notification timeline; process documented |

### 4.2 GDPR (if EU jurisdiction)

| Requirement | Status | Evidence | Notes |
|-------------|--------|----------|-------|
| Lawful basis for processing | NOT_CONFIRMED | — | Consent, contract, or other basis |
| Data subject rights process | NOT_CONFIRMED | — | Right to access, rectification, erasure |
| Data protection impact assessment | NOT_CONFIRMED | — | DPIA required for PHI processing |
| Representative in EU | NOT_CONFIRMED | — | If non-EU company established |
| Cross-border transfer mechanisms | NOT_CONFIRMED | — | SCCs, adequacy decision, or derogation |

### 4.3 Local Data Residency Laws

| Jurisdiction | Law | Requirement | Status |
|-------------|-----|-------------|--------|
| Country 1 | Law 1 | Data must be stored within national borders | NOT_CONFIRMED |
| Country 2 | Law 2 | Data localization requirement | NOT_CONFIRMED |
| Country 3 | Law 3 | No restriction; adequacy sufficient | NOT_CONFIRMED |

---

## 5. APPROVAL REQUEST

**Request:** Confirm data residency and sovereignty compliance for HMS SaaS v0.1.0-SNAPSHOT production deployment based on data storage location and applicable law confirmation.

**Condition:** All data residency requirements in Sections 2.1-2.3 must be confirmed; PostgreSQL hosting location and backup/dr site locations must be documented.

**Success Criteria (for RA-006 approval grant):**
- Primary PostgreSQL database location confirmed per jurisdiction
- Audit log storage location confirmed and compliant
- Patient demographics data location confirmed
- Clinical notes data location confirmed
- Billing/payment data location confirmed
- PACS medical image storage location confirmed
- Applicable laws identified (HIPAA, GDPR, local data residency laws)
- Cross-border data transfer restrictions addressed (SCCs, adequacy, or local compliance)
- BAA executed with cloud provider (if applicable)
- Data retention policies documented per jurisdiction

**Approval Outcome:**
- [ ] **APPROVE** — Grant data residency & sovereignty confirmation; proceed to RA-007 (backup & recovery)
- [ ] **DEFER** — Additional data location confirmation required; specify missing jurisdictions
- [ ] **REJECT** — Data residency gaps identified; must be resolved before proceeding

---

## 6. EVIDENCE PACKAGE REFERENCE

| Evidence File | Location | Contents |
|---------------|----------|----------|
| Verification evidence | 05_VERIFICATION_EVIDENCE.md | Database entity-tenant scopes, indexes, constraints overview |
| Test execution log | 07_TEST_EXECUTION_LOG.md | 733/733 passes; Laboratory tenant isolation tests |
| Findings register | 04_FINDINGS_REGISTER.md | LAB-H-001 (branch/organization isolation) resolved |
| Master TODO | 01_MASTER_TODO.md | Data residency tasks tracked across phases |
| Progress log | 02_PROGRESS_LOG.md | Execution tracking and blocker inventory |
| Backup-restore guide | docs/operations/backup-restore.md | pg_dump/pg_restore procedures; encryption; retention |

**Report generated:** 2026-10-14  
**Next review:** After data location confirmation and legal compliance sign-off  
**Approval ID tracking:** RA-006 in 23_RELEASE_APPROVAL_REGISTER.md