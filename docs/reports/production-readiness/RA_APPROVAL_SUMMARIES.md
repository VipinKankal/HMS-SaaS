# HMS SaaS — Release Approval Request Summaries

Concise 2-3 paragraph summaries for each of the 7 pending approvals (RA-002 through RA-008), ready for email/Slack communication to respective approvers.

---

## RA-002 — Staging Deployment

**Approval ID & Type:** RA-002 — Staging deployment  
**To:** DevOps Lead  

**What's Being Requested:** Approve provisioning of staging PostgreSQL infrastructure, configuration of all mandatory `HMS_*` environment variables, and deployment of HMS SaaS v0.1.0-SNAPSHOT to the staging environment per the execution checklist (21_STAGING_EXECUTION_PLAN.md).

**Key Requirements/Critical Items:**
1. PostgreSQL database (v14+) provisioned and accessible
2. All mandatory `HMS_*` env vars set (MFA encryption key, PACS base URL, PACS username/password/auth token, payment webhook secret, document/report access secrets, Redis config, rate limiting config, notification gateway config)
3. Clean `mvn compile` build and `mvn test` (733 tests, 0 failures) must pass on V25 baseline before deployment

**Success Criteria:**
1. Staging PG database reachable; all mandatory `HMS_*` variables configured per checklist
2. `mvn compile` BUILD SUCCESS and `/actuator/health` returns healthy status
3. All 8 release gates pass validation checklist; Flyway 26/26 migrations verified with V26 as latest

**Ask:** Approve staging infrastructure provisioning and HMS SaaS deployment; provision required env vars and execute validation checklist per 21_STAGING_EXECUTION_PLAN.md.

**Contact:** DevOps Lead

---

## RA-003 — Clinical Governance Sign-off

**Approval ID & Type:** RA-003 — Clinical governance sign-off  
**To:** Clinical Lead  

**What's Being Requested:** Grant formal clinical governance sign-off for HMS SaaS v0.1.0-SNAPSHOT production release, confirming that all clinical workflows (admissions, discharges, lab orders, billing, patient portal, RBAC) have been validated with test data and meet clinical safety requirements.

**Key Requirements/Critical Items:**
1. All 9 clinical workflow areas validated (admission creation/management, bed assignment/transfer/release, laboratory result ordering/viewing, report generation/export, patient portal access/navigation, RBAC role-based access control, subscription expiry @Scheduled job, MFA lockout when feature disabled, password reset organization scoping)
2. Break-glass TTL and audit logging documented in docs/operations/rollback.md
3. Rollback procedure verified and organization/branch isolation confirmed effective (LabResultService.getByOrderItem() with requireOrganizationMatch and requireBranchId)

**Success Criteria:**
1. All 9 workflow areas pass (733/733 tests); break-glass TTL/audit logging documented
2. Rollback procedure verified; organization/branch isolation confirmed effective; MFA status reported (enabled/disabled; if enabled, encryption key requirement noted)
3. Clinical governance board meeting held or written sign-off obtained; proceed to RA-004 (legal compliance)

**Ask:** Approve clinical governance sign-off; confirm all clinical workflows validated per test suite; proceed to legal compliance (RA-004).

**Contact:** Clinical Lead

---

## RA-004 — Legal/Compliance Review

**Approval ID & Type:** RA-004 — Legal/compliance review  
**To:** Legal Counsel  

**What's Being Requested:** Grant legal compliance sign-off for HMS SaaS production release, confirming that patient data handling, privacy obligations, and PHI (Protected Health Information) compliance requirements are met for the target hospital jurisdiction(s).

**Key Requirements/Critical Items:**
1. HIPAA/GDPR applicability confirmed for the deployment jurisdiction
2. Data residency location confirmed (PostgreSQL hosting location and backup/dr site locations)
3. Patient consent management workflow documented and breach notification procedure in place with timelines

**Success Criteria:**
1. HIPAA/GDPR applicability confirmed for target jurisdiction; data residency location documented
2. Patient consent management workflow confirmed; breach notification procedure documented with timelines (e.g., 60-day HIPAA timeline)
3. RBAC + organization/branch isolation confirmed effective (code-verified via 733 tests); audit logging configuration confirmed for PHI fields; cross-border data transfer restrictions addressed (SCCs or local compliance)

**Ask:** Approve legal compliance sign-off; confirm data handling, privacy, and PHI compliance for target jurisdiction; proceed to product rules (RA-005).

**Contact:** Legal Counsel

---

## RA-005 — Product Pricing & Renewal Rules (SUB-H-002)

**Approval ID & Type:** RA-005 — Product pricing & renewal rules (SUB-H-002)  
**To:** Product Manager  

**What's Being Requested:** Approve product-defined business rules for the subscription renewal workflow (SUB-H-002), enabling automatic invoice generation, payment gateway integration, and defined transition behavior (activate/pause/resume/cancel endpoints already exist in SubscriptionController).

**Key Requirements/Critical Items:**
1. Renewal pricing model defined (per-tier pricing, discount strategies, price-change effective date policy)
2. Grace period duration and post-expiry behavior defined (duration in days; auto-cancel/suspend/manual review after expiry; reminder schedule)
3. Trial extension rules defined (allowed; max number of extensions; extension duration; prorated billing yes/no) and payment gateway provider selected

**Success Criteria:**
1. Pricing model, grace period, and trial extension rules all documented and approved by product management
2. Payment gateway provider and integration mode selected (Stripe, PayPal, Mollie, or other); automatic invoice generation rules defined (trigger on renewal, delivery method PDF/email/portal, tax calculation requirements)
3. Retry logic for failed payments defined (retry count, interval between retries); subscription pause duration limits defined; renewal reminder schedule defined; cancellation policy defined (refund eligibility, cooling-off period, final billing)

**Ask:** Approve product pricing & renewal rules; SUB-H-002 transitions from DEFERRED to IN_PROGRESS; enable automatic invoice generation and payment gateway integration planning; proceed to RA-006 (data residency).

**Contact:** Product Manager

---

## RA-006 — Data Residency & Sovereignty

**Approval ID & Type:** RA-006 — Data residency & sovereignty  
**To:** Infrastructure/Legal  

**What's Being Requested:** Confirm data residency and sovereignty compliance for HMS SaaS v0.1.0-SNAPSHOT production deployment, identifying patient data storage location, applicable laws (HIPAA/GDPR/local data residency laws), and cross-border transfer restrictions.

**Key Requirements/Critical Items:**
1. Primary PostgreSQL database location confirmed per jurisdiction (physical host location or cloud region)
2. Applicable laws identified (HIPAA if US, GDPR if EU, local data residency laws for other jurisdictions)
3. Cross-border data transfer restrictions addressed (Standard Contractual Clauses, adequacy decision, or local compliance requirements)

**Success Criteria:**
1. Primary PostgreSQL database location confirmed; audit log storage location confirmed and compliant per jurisdiction
2. Laws identified (HIPAA, GDPR, or local); cross-border transfer restrictions addressed with appropriate mechanism (SCCs if EU→US, adequacy decision, or local compliance)
3. BAA (Business Associate Agreement) executed with cloud provider if applicable; data retention policies documented per jurisdiction (how long PHI retained; deletion procedures)

**Ask:** Approve data residency & sovereignty confirmation; confirm PostgreSQL hosting location and applicable laws; proceed to RA-007 (backup & recovery validation).

**Contact:** Infrastructure/Legal

---

## RA-007 — Backup & Recovery Validation

**Approval ID & Type:** RA-007 — Backup & recovery validation  
**To:** DevOps  

**What's Being Requested:** Perform and validate a backup and restore drill for HMS SaaS v0.1.0-SNAPSHOT, confirming that database backups can be restored within defined RPO/RTO and that data integrity is maintained after restore.

**Key Requirements/Critical Items:**
1. PostgreSQL `pg_dump` backup created and verified (checksum comparison; `pg_dump --check`)
2. `pg_restore` performed to a test database successfully
3. Critical data tables validated (patient records, subscriptions, admissions, lab results) — count and integrity check
4. RPO/RTO metrics measured (RPO: time interval between backups; RTO: time from restore start to application healthy)
5. Rollback to V25 baseline verified if restore fails; drill report compiled and attached to RA-007

**Success Criteria:**
1. `pg_dump` backup created and verified (no corruption); `pg_restore` successful on test database
2. RPO measured (e.g., daily at midnight) and RTO measured (<30 min or defined SLA); metrics documented
3. Data integrity confirmed (no data loss after restore); all expected records present; rollback to V25 baseline verified if restore fails; drill report compiled and attached to RA-007

**Ask:** Perform and validate backup & restore drill; complete drill, document RPO/RTO, and proceed to RA-008 (clinical governance formal approval).

**Contact:** DevOps

---

## RA-008 — Clinical Governance Formal Approval

**Approval ID & Type:** RA-008 — Clinical governance approval  
**To:** Clinical Governance Board Chair  

**What's Being Requested:** Convene the clinical governance board and grant formal approval for HMS SaaS v0.1.0-SNAPSHOT production release, confirming that the board has reviewed the clinical workflow validation report and all preceding approvals (RA-001 through RA-007) are complete.

**Key Requirements/Critical Items:**
1. Clinical governance board meeting convened with quorum and formal minutes documented
2. Clinical workflow validation report submitted and reviewed (RA-003 sign-off already obtained)
3. All board decision criteria met (clinical safety confirmed, data access controls effective [RBAC + org/branch isolation], rollback readiness verified, regulatory compliance addressed [RA-004, RA-006], product business rules defined [RA-005], backup/restore validated [RA-007])
4. Board chair signature obtained on the approval document

**Success Criteria:**
1. Board meeting convened with quorum; formal approval recorded in board minutes
2. Clinical workflow validation report submitted and RA-003 sign-off obtained
3. All preceding approvals RA-001 through RA-007 complete; board chair signature on approval document
4. PRODUCTION_GO_APPROVED can now be granted; proceed to production deployment

**Ask:** Convene clinical governance board and grant formal approval; all preceding approvals must be complete; proceed to PRODUCTION_GO_APPROVED and production deployment.

**Contact:** Clinical Governance Board Chair

---

## Approval Path Sequence

```
175:RA-001 (APPROVED) → RA-002 (DRAFT → pending) → RA-003 (DRAFT → pending) → RA-004 (DRAFT → pending) →
176:RA-005 (DRAFT → pending) → RA-006 (DRAFT → pending) → RA-007 (DRAFT → pending) → RA-008 (DRAFT → pending) →
177:PRODUCTION_GO_APPROVED
```

Only RA-001 is currently APPROVED. All other approvals are DRAFT and require sign-off before production deployment can proceed.

**Report generated:** 2026-10-14  
**Next action:** Circulate these summaries to respective approvers; collect signatures/approvals; execute staging validation checklist once all approvals obtained.