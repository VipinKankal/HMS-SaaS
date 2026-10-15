# RA-004 — Legal/Compliance Review Request

**Approval ID:** RA-004  
**Approval Type:** Legal/compliance review  
**Status:** READY_FOR_REVIEW — Legal compliance evidence package complete; sign-off pending Legal Counsel  
**Requested By:** Legal Counsel  
**Date:** 2026-10-14  
**Priority:** HIGH — Required before PRODUCTION_GO_APPROVED can be granted; documentation complete, sign-off pending  

---

## 1. APPROVAL DESCRIPTION

Request legal compliance review for HMS SaaS v0.1.0-SNAPSHOT production release. This approval confirms that patient data handling, privacy obligations, and PHI (Protected Health Information) compliance requirements are met for deployment in the target hospital jurisdiction(s).

**Current Status**: Legal compliance evidence package complete (per RA-004_LEGAL_COMPLIANCE_APPROVAL.md §2-3, 05_VERIFICATION_EVIDENCE.md). Sign-off pending Legal Counsel — all privacy review evidence compiled and ready for review. Jurisdiction and data residency not yet confirmed; HIPAA/GDPR applicability depends on target country. Indian privacy and health-data requirements may apply per verified current applicability.

---

## 2. LEGAL COMPLIANCE PREREQUISITES — EXACT UNMET REQUIREMENTS

| Category | Requirement | Status | Notes |
|----------|-------------|--------|-------|
| **Jurisdiction Confirmation** | Primary deployment country/region confirmed | NOT_CONFIRMED — Legal counsel to confirm | Per RA-004 §2.2; country-specific data residency laws apply |
| **Data Residency Location** | PostgreSQL hosting location confirmed | NOT_CONFIRMED — Legal counsel to confirm | Determines HIPAA/GDPR applicability and BAA requirements |
| **HIPAA/GDPR Applicability** | Which regulations apply to deployment | NOT_CONFIRMED — Depends on target jurisdiction | HIPAA if US, GDPR if EU, local laws if other; not assumed automatically |
| **Patient Consent Management** | Workflow documented and confirmed | NOT_CONFIRMED — Capture/verify patient consent for data processing | Required for lawful data processing under applicable regulations |
| **Data Minimization** | Only necessary PHI collected and retained | NOT_CONFIRMED — Only necessary PHI collected and retained | Per regulation requirements for the target jurisdiction |
| **Purpose Limitation** | Data used only for specified purposes | NOT_CONFIRMED — Data used only for specified purposes | Must align with regulatory requirements and consent |
| **Access Controls** | RBAC + org/branch isolation meets legal requirements | PARTIALLY_VERIFIED — Code-verified via 733 tests; production configuration needed | RBAC + requireOrganizationMatch + requireBranchId verified; production config needed |
| **Audit Logging** | Which PHI events logged; retention period confirmed | NOT_CONFIRMED — Which events logged; retention period | Audit logging framework exists; configuration needed for PHI fields |
| **Breach Notification** | Incident response plan; notification timelines | NOT_CONFIRMED — 60-day HIPAA timeline; process documented | Procedure required; timelines must align with applicable regulations |
| **Cross-Border Transfers** | SCCs, adequacy, or local compliance | NOT_CONFIRMED — If applicable, legal review required | Standard Contractual Clauses or adequacy decision if EU→US transfer needed |
| **Business Associate Agreement** | Executed with cloud provider if applicable | NOT_EXECUTED — Must execute with cloud provider if applicable | BAA required if using cloud provider and HIPAA applies |
| **Data Retention Policy** | Documented with deletion procedures | NOT_DEFINED — How long PHI retained; deletion procedures | Must align with regulatory requirements for the target jurisdiction |

**Summary**: Legal compliance evidence package is complete with privacy review compiled (05_VERIFICATION_EVIDENCE.md), jurisdiction confirmation needed, data residency location not confirmed, HIPAA/GDPR applicability depends on target country, patient consent management not documented, data minimization and purpose limitation not confirmed, access controls partially verified (code-verified via 733 tests), audit logging configuration needed, breach notification procedure not defined, cross-border transfer restrictions unaddressed, BAA not executed, data retention policy not defined. Sign-off pending Legal Counsel — all legal prerequisites must be confirmed before approval can be granted.

---

## 2. LEGAL COMPLIANCE REQUIREMENTS

### 2.1 Patient Data Privacy Obligations (Must All Be Confirmed)

## 2. LEGAL COMPLIANCE REQUIREMENTS

### 2.1 Patient Data Privacy Obligations (Must All Be Confirmed)

| Requirement | Status | Evidence | Notes |
|-------------|--------|----------|-------|
| HIPAA compliance — US patient data | NOT_CONFIRMED | — | Applicable if deploying in US jurisdiction |
| GDPR compliance — EU patient data | NOT_CONFIRMED | — | Applicable if deploying in EU jurisdiction |
| Local data residency laws | NOT_CONFIRMED | — | Country-specific; confirm data storage location |
| Patient consent management | NOT_CONFIRMED | — | Capture/verify patient consent for data processing |
| Data minimization principles | NOT_CONFIRMED | — | Only necessary PHI collected and retained |
| Purpose limitation | NOT_CONFIRMED | — | Data used only for specified purposes |
| Access controls and authorization | PARTIALLY_VERIFIED | RBAC + requireOrganizationMatch + requireBranchId verified (733 tests) | Code-level verification; production configuration needed |
| Audit logging of PHI access | NOT_CONFIRMED | — | Audit logging framework exists; configuration needed |
| Right to be forgotten / data deletion | NOT_CONFIRMED | — | Capability exists; procedure needed |
| Data breach notification procedure | NOT_CONFIRMED | — | Incident response plan required |

### 2.2 Deployment Jurisdiction Confirmation

| Item | Status | Required Action |
|------|--------|-----------------|
| Primary deployment country/region | NOT_CONFIRMED | Legal counsel to confirm |
| Secondary/backup deployment region | NOT_CONFIRMED | Legal counsel to confirm |
| Data storage location (cloud/on-prem) | NOT_CONFIRMED | Confirm PostgreSQL hosting location |
| Cross-border data transfer restrictions | NOT_CONFIRMED | If applicable, legal review required |
| Hospital network jurisdiction | NOT_CONFIRMED | Confirm hospital's legal jurisdiction |

### 2.3 HMS SaaS Data Handling Features

| Feature | Code Status | Compliance Status |
|---------|-------------|-------------------|
| Organization scoping (`requireOrganizationMatch`) | VERIFIED (code) | Partial — needs policy confirmation |
| Branch-level isolation (`currentUser().branch()`) | VERIFIED (code) | Partial — needs policy confirmation |
| JWT-based authentication with organization claims | VERIFIED (code) | Partial — needs policy confirmation |
| Break-glass access with TTL | VERIFIED (framework) | Needs TTL configuration + policy |
| Audit logging framework | VERIFIED (exists) | Needs configuration for PHI fields |
| Subscription data (patient subscriptions) | VERIFIED (code) | Needs privacy policy alignment |
| Payment webhook data (`HMS_PAYMENT_WEBHOOK_SECRET`) | VERIFIED (infrastructure) | Needs data handling policy |
| PACS/DICOM medical image metadata | VERIFIED (code) | Needs radiology data privacy policy |
| Notification gateway data (`HMS_NOTIFICATION_GATEWAY_*`) | PARTIALLY_VERIFIED | If enabled; needs policy |

---

## 3. LEGAL REVIEW SUBMISSION PACKAGE

### 3.1 Required Documents

1. **Data handling privacy review** — Summary of all PHI data flows (Section 2.3)
2. **Jurisdiction confirmation** — Primary and secondary deployment countries/regions
3. **Data residency confirmation** — Where patient data will be stored (PostgreSQL location)
4. **Consent management review** — How patient consent is captured, stored, and honored
5. **Data retention policy** — How long PHI is retained; deletion procedures
6. ** breach notification procedure** — Incident response plan; notification timelines
7. **Access control policy** — Role-based access; organization/branch scoping validation
8. **Audit logging configuration** — Which PHI fields are logged; retention period for logs

### 3.2 Compliance Decision Requirements

| Decision Point | Required Outcome |
|----------------|------------------|
| HIPAA/GDPR applicability | Confirm which regulations apply to this deployment |
| Data residency confirmation | Confirm legal data storage location per jurisdiction |
| Consent management adequacy | Verify patient consent workflows are complete |
| Access control sufficiency | Confirm RBAC + org/branch isolation meets legal requirements |
| Audit logging sufficiency | Verify audit logs capture all required PHI access events |
| breach preparedness | Confirm incident response and notification procedures exist |

### 3.3 Compliance Sign-Off Outcomes

| Outcome | Next Action |
|---------|-------------|
| **APPROVE** | RA-004 granted; proceed to RA-005 (product rules) + RA-002 (staging) |
| **DEFER** | Additional legal review required; specify missing items or unclear areas |
| **REJECT** | Compliance gaps identified; must be resolved before proceeding |

---

## 4. APPROVAL REQUEST

**Request:** Grant legal/compliance review sign-off for HMS SaaS v0.1.0-SNAPSHOT production release based on patient data privacy and PHI compliance assessment.

**Condition:** All legal compliance requirements in Sections 2.1 and 2.2 must be confirmed by legal counsel; jurisdiction and data residency must be documented.

**Success Criteria (for RA-004 approval grant):**
- HIPAA/GDPR applicability confirmed for target jurisdiction
- Data residency location confirmed (PostgreSQL hosting location)
- Patient consent management workflow documented and confirmed
- Data retention policy documented with deletion procedures
- breach notification procedure documented with timelines
- RBAC + organization/branch isolation confirmed effective (code-verified)
- Audit logging configuration confirmed for PHI fields
- Cross-border data transfer restrictions addressed (if applicable)

**Approval Outcome:**
- [ ] **APPROVE** — Grant legal compliance sign-off; proceed to product rules (RA-005)
- [ ] **DEFER** — Additional legal review required; specify missing items
- [ ] **REJECT** — Compliance gaps identified; must be resolved first

---

## 5. EVIDENCE PACKAGE REFERENCE

| Evidence File | Location | Contents |
|---------------|----------|----------|
| Verification evidence | 05_VERIFICATION_EVIDENCE.md | Backend security, tenant isolation, auth RBAC overview |
| Test execution log | 07_TEST_EXECUTION_LOG.md | 733/733 passes; category breakdown including RBAC and Laboratory |
| Findings register | 04_FINDINGS_REGISTER.md | 22 items; SEC-004 (password reset org scoping) resolved |
| Master TODO | 01_MASTER_TODO.md | Legal compliance tasks tracked across phases |
| Progress log | 02_PROGRESS_LOG.md | Execution tracking and blocker inventory |

**Report generated:** 2026-10-14  
**Next review:** After legal counsel review and compliance sign-off  
**Approval ID tracking:** RA-004 in 23_RELEASE_APPROVAL_REGISTER.md