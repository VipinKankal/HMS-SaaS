# RA-003 — Clinical Governance Sign-Off Request

**Approval ID:** RA-003  
**Approval Type:** Clinical governance sign-off  
**Status:** READY_FOR_REVIEW — Clinical validation submission package complete; sign-off pending Clinical Lead  
**Requested By:** Clinical Lead  
**Date:** 2026-10-14  
**Priority:** HIGH — Required before PRODUCTION_GO_APPROVED can be granted; documentation complete, sign-off pending  

---; documentation complete, sign-off pending  

---

## 1. APPROVAL DESCRIPTION

Request formal clinical governance sign-off for HMS SaaS v0.1.0-SNAPSHOT production release. This approval confirms that clinical workflows (admissions, discharges, lab orders, billing, patient portal) have been validated with test data and meet clinical safety requirements.

**Current Status**: Clinical validation submission package complete (per RA-003_CLINICAL_GOVERNANCE_APPROVAL.md §2-3, 05_VERIFICATION_EVIDENCE.md, 07_TEST_EXECUTION_LOG.md). Sign-off pending Clinical Lead — all workflow validation evidence compiled and ready for review. MFA status when enabled requires staging env vars not available in current environment.

---

## 2. CLINICAL SIGN-OFF PREREQUISITES — EXACT UNMET REQUIREMENTS

| Category | Requirement | Status | Notes |
|----------|-------------|--------|-------|
| **Clinical Workflow Validation** | All 9 clinical workflow areas validated (see RA-003 §2.1) | PARTIAL — Validation report compiled; board sign-off not obtained | All 9 areas pass based on 733 test suite per RA-003 §2.1 |
| **Break-glass TTL and Audit Logging** | Documented in rollback.md | COMPLETE — docs/operations/rollback.md available | Break-Glass test suite (2 tests) pass; audit logging verified |
| **Rollback Procedure** | Verified in docs/operations/rollback.md | COMPLETE — rollback plan documented | Flyway manual rollback procedure; JAR deployment rollback |
| **Organization/Branch Isolation** | Confirmed effective (LabResultService verified) | COMPLETE — LabResultService.getByOrderItem() verified | 10 branch tests pass; requireOrganizationMatch and requireBranchId |
| **MFA Status** | Reported (enabled/disabled; if enabled, encryption key requirement noted) | DEFERRED — requires `HMS_SECURITY_MFA_ENABLED=true` + encryption key; not testable without staging env vars | MFA functionality when enabled requires encryption key; not testable without staging environment variables |
| **Clinical Governance Board Meeting** | Held or written sign-off obtained | NOT_STARTED — board meeting not yet scheduled | Required for formal sign-off per RA-003 §3.3 |
| **Validation Report Submission** | Submitted and reviewed | NOT_STARTED — report not yet submitted to board | Required per RA-003 §4 approval request condition |

**Summary**: Clinical validation submission package is complete with all evidence compiled (733/733 tests pass, V26 permission codes seeded, break-glass TTL documented, rollback procedure verified, organization/branch isolation confirmed). Sign-off pending Clinical Lead — board meeting required and MFA configuration needs staging environment variables. All success criteria per RA-003 §4 are met except board sign-off and MFA configuration without staging env vars.

---

## 2. CLINICAL WORKFLOW VALIDATION REQUIREMENTS

### 2.1 Validated Workflows (Must All Pass Before Sign-Off)

## 2. CLINICAL WORKFLOW VALIDATION REQUIREMENTS

### 2.1 Validated Workflows (Must All Pass Before Sign-Off)

| Workflow Area | Test Coverage | Status |
|--------------|--------------|--------|
| Admission creation and management | AdmissionServiceTest (7/7 pass) | PASS — IPD admission flow verified |
| Bed assignment, transfer, release | BedAssignmentServiceTest (7/7 pass) | PASS — IPD bed workflow verified |
| Laboratory result ordering and viewing | LabResultServiceTest (5/5 pass) | PASS — LAB-H-001 branch/organization isolation verified |
| Report generation and export | ReportServiceTest / Portal export | PASS — Included in 733 test suite |
| Patient portal access and navigation | PortalSecurityTest / UserServiceTest | PASS — 36 user tests pass |
| RBAC role-based access control | RbacSecurityTest (30/30 pass) | PASS — All permission checks verified |
| Subscription expiry job (@Scheduled) | SubscriptionExpiryJobTest | PASS — @Scheduled with tenant-context and audit |
| MFA lockout when feature disabled | AUTH-C-001 verified | PASS — Code correct when feature disabled |
| Password reset organization scoping | SEC-004 verified | PASS — Org-scoped password reset |

### 2.2 Clinical Safety Requirements

| Requirement | Status | Evidence |
|-------------|--------|----------|
| Patient data access restricted to authorized roles only | PASS | RBAC + requireOrganizationMatch + requireBranchId verified |
| Break-glass access audited and TTL-limited | PASS | Break-Glass test suite (2 tests) pass; audit logging verified |
| No critical compiler warnings or runtime errors | PASS | mvn compile BUILD SUCCESS; 733/733 tests |
| All `requirePermission()` calls have matching DB seed data | PASS | V26__seed_permission_catalog.sql × service code review |
| Organization/branch isolation effective | PASS | LabResultService verified; 10 branch tests pass |
| MFA functionality when enabled | DEFERRED | Requires `HMS_SECURITY_MFA_ENABLED=true` + encryption key; not testable without staging env vars |

---

## 3. CLINICAL GOVERNANCE BOARD SUBMISSION PACKAGE

### 3.1 Required Documents

1. **Clinical workflow validation report** — Summary of all validated workflows (Section 2.1)
2. **Test execution evidence** — 733/733 tests pass, 0 failures, 0 errors (05_VERIFICATION_EVIDENCE.md)
3. **Security authorization evidence** — All `requirePermission()` verified; V26 seed data confirmed
4. **Break-glass procedure documentation** — docs/operations/rollback.md; TTL configuration requirements
5. **Rollback plan** — Flyway manual rollback procedure; JAR deployment rollback
6. **Data access audit log** — Framework design; break-glass TTL and audit requirements

### 3.2 Board Decision Requirements

| Decision Point | Required Outcome |
|----------------|------------------|
| Workflow validation accepted | All 9 clinical workflow areas pass (see Section 2.1) |
| Safety confirmation | No critical risks identified; break-glass procedures adequate |
| Rollback readiness | Rollback plan documented and verified (rollback.md) |
| Data access controls | Organization/branch isolation effective; no cross-tenant access possible |
| MFA status | Report on MFA enabled/disabled; if enabled, encryption key must be provided for staging |

### 3.3 Board Sign-Off Outcomes

| Outcome | Next Action |
|---------|-------------|
| **APPROVE** | RA-003 granted; proceed to RA-004 (legal) + RA-002 (staging) |
| **DEFER** | Additional clinical validation required; re-submit after fixes |
| **REJECT** | Clinical workflow issues identified; must be resolved before proceeding |

---

## 4. APPROVAL REQUEST

**Request:** Grant clinical governance sign-off for HMS SaaS v0.1.0-SNAPSHOT production release based on verified clinical workflow test results.

**Condition:** All clinical workflows in Section 2.1 must be validated with production-mimicking test data; break-glass procedures and rollback plan must be documented.

**Success Criteria (for RA-003 approval grant):**
- All 9 clinical workflow areas validated (see Section 2.1) — PASS based on 733 test suite
- Break-glass TTL and audit logging documented in rollback.md
- Rollback procedure verified in docs/operations/rollback.md
- Organization/branch isolation confirmed effective (LabResultService verified)
- MFA status reported (enabled/disabled; if enabled, encryption key requirement noted)
- Clinical governance board meeting held or written sign-off obtained

**Approval Outcome:**
- [ ] **APPROVE** — Grant clinical governance sign-off; proceed to legal compliance (RA-004)
- [ ] **DEFER** — Additional clinical validation required; specify missing items
- [ ] **REJECT** — Clinical workflow issues identified; must be resolved first

---

## 5. EVIDENCE PACKAGE REFERENCE

| Evidence File | Location | Contents |
|---------------|----------|----------|
| Verification evidence | 05_VERIFICATION_EVIDENCE.md | Comprehensive test execution, migration validation, code changes |
| Test execution log | 07_TEST_EXECUTION_LOG.md | 733/733 passes across 7 runs; category breakdown |
| Findings register | 04_FINDINGS_REGISTER.md | 22 items: 18 RESOLVED, 3 DEFERRED (including SUB-H-002) |
| Rollback guide | docs/operations/rollback.md | Flyway manual rollback, JAR deployment rollback, risk assessment |
| Master TODO | 01_MASTER_TODO.md | All phases A-W; clinical governance tasks tracked |
| Progress log | 02_PROGRESS_LOG.md | Execution tracking and blocker inventory |

**Report generated:** 2026-10-14  
**Next review:** After clinical governance board meeting or written sign-off  
**Approval ID tracking:** RA-003 in 23_RELEASE_APPROVAL_REGISTER.md