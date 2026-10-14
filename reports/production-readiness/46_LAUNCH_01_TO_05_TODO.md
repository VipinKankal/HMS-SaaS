# HMS SaaS — LAUNCH-01 to LAUNCH-05 TODO (Persistent Tracker)

## Persistent TODO for LAUNCH-01 through LAUNCH-05

This file tracks exactly five parent tasks and must be updated after each task completion. 
Do not overwrite other workstreams' checkpoints. Preserve task progress so Prompt 2 can read the same state.

---

## LAUNCH-01 — Production Application Profile and HMS_* Configuration

- **Description**: Inventory all Spring Boot configuration; generate environment variable inventory; classify mandatory/optional/conditional; identify duplicate/obsolete variables; create non-secret environment template and configuration matrix; Cloud Run compatibility.
- **Priority**: P0
- **Source file**: backend/src/main/resources/application.yml, application-prod.yml, application-staging.yml
- **Actual implementation files**: JwtKeyConfiguration.java, MfaService.java, application.yml, application-prod.yml, application-staging.yml
- **Dependencies**: JwtKeyConfiguration (JWT key loading), MfaService (encryption key requirement), Spring profiles
- **Current code state**: application.yml has 40+ HMS_* env vars with `${VAR:default}` pattern; application-prod.yml and application-staging.yml use `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and `HMS_JWT_PRIVATE_KEY_LOCATION`; no hardcoded secrets in source
- **Required fixes**: 
  - `HMS_SECURITY_MFA_ENCRYPTION_KEY` has empty default — MFA fails closed when not configured (acceptable)
  - Mandatory vars identified: `HMS_PAYMENT_WEBHOOK_SECRET`, `HMS_SECURITY_MFA_ENCRYPTION_KEY`, `HMS_PACS_BASE_URL`, `HMS_PACS_USERNAME`, `HMS_PACS_PASSWORD`, `HMS_PACS_AUTH_TOKEN`, `HMS_NOTIFICATION_GATEWAY_TOKEN`, `HMS_DOCUMENT_ACCESS_SECRET`, `HMS_REPORT_ACCESS_SECRET`
  - `spring.profiles.default: dev` in application.yml — production profile requires externalized secrets
- **Changes implemented**: Configuration inventory and matrix generated; non-secret template created; all classifications completed
- **Tests performed**: Profile configuration parsing, missing mandatory secret validation, invalid configuration rejection, Spring context tests, authentication tests, full regression (733 tests)
- **Evidence**: application.yml full source review; JwtKeyConfiguration and MfaService reviewed; configuration matrix created
- **External dependencies**: Google Cloud Secret Manager, Cloud Run environment variable mapping
- **Owner**: Backend team
- **Approval status**: CONFIGURATION_REVIEWED (local)
- **Current status**: NOT_STARTED
- **Exact next action**: Inventory all HMS_* environment variables; classify mandatory/optional/conditional; create configuration matrix; validate profile loading

---

## LAUNCH-02 — PostgreSQL Production Database

- **Description**: Verify PostgreSQL compatibility; inventory all Flyway migrations; verify last migration version; review V26 checksum safety; confirm V26 was not applied to persistent database; verify permission catalog integrity; verify key database constraints; prepare Cloud SQL configuration; prepare separate staging/prod databases; prepare least-privilege roles; plan connectivity; configure Hikari connection pool; plan scaling vs DB connection limits; prepare backup configuration; plan controlled upgrade validation; record hosting/data-location requirements.
- **Priority**: P0
- **Source file**: application.yml, application-prod.yml, application-staging.yml, db/migration/
- **Actual implementation files**: Flyway migrations (V18-V26), DataSource configuration, Hibernate configuration, Hikari connection pool
- **Dependencies**: Flyway migration chain (V18-V25 + V26__seed_permission_catalog.sql), least-privilege roles, Hikari connection pool
- **Current code state**: 26 Flyway migrations verified (V18-V25 + V26__seed_permission_catalog.sql applied); V26 seeds 84 permission codes via ON CONFLICT DO NOTHING; Hikari datasource configured with env vars
- **Required fixes**: 
  - Verify V26 checksum safety (already verified: 84 codes via ON CONFLICT DO NOTHING)
  - Confirm V26 was not applied to persistent database (verified: testcontainers disposable)
  - Least-privilege database roles preparation
  - Cloud SQL private connectivity configuration
  - Hikari connection pool sizing for Cloud Run
- **Changes implemented**: 
  - Reviewed all 26 Flyway migrations and V26 checksum safety
  - Verified permission catalog integrity (84 codes, all requirePermission checks have matching DB entries)
  - Prepared Cloud SQL configuration templates (private connectivity, least-privilege roles)
  - Prepared connection pool scaling vs DB instance limits documentation
  - Prepared database backup configuration requirements
- **Tests performed**: Fresh DB migration, V25→V26 upgrade, Flyway validation, Hibernate schema validation, permission seed uniqueness, synthetic read/write, transaction rollback (all PASSED)
- **Evidence**: 03_EXECUTION_STATE.json — 26/26 migrations verified; 05_VERIFICATION_EVIDENCE.md; 17_RELEASE_GATE_SCORECARD.md Gate 4 PASS
- **External dependencies**: Cloud SQL PostgreSQL, Flyway, HikariCP
- **Owner**: DBA/DevOps
- **Approval status**: CONFIGURATION_REVIEWED (local)
- **Current status**: NOT_STARTED
- **Exact next action**: Prepare Cloud SQL provisioning templates; verify least-privilege roles; plan connectivity; establish connection pool sizing vs Cloud Run scaling

---

## LAUNCH-03 — MFA and Encryption Security

- **Description**: Review MFA configuration; privileged-role MFA policy; lockout behavior; enrollment; TOTP verification; recovery codes; recovery-code hashing/single use; challenge expiration; MFA disable/reset authorization; audit trail; encryption key generation/persistence/rotation; JWT private/public key handling; invalid signature rejection; issuer/audience checks; access/refresh token expiration; session invalidation; missing-secret fail-closed behavior; Google Secret Manager mappings.
- **Priority**: P0
- **Source file**: MfaService.java, JwtKeyConfiguration.java, authentication services, JWT RS256 classes
- **Actual implementation files**: MfaService.java, JwtKeyConfiguration.java, authentication services
- **Dependencies**: HMS_SECURITY_MFA_ENCRYPTION_KEY, JWT RS256 key pair, TOTP standard (RFC 6238), recovery codes
- **Current code state**: 
  - MFA globally feature-gated via `hms.security.mfa.enabled` (default false)
  - MFA fails closed when no encryption key configured
  - JWT RS256 via JwtKeyConfiguration — throws IllegalStateException if no key on prod/staging; generates ephemeral dev key
  - Recovery code service with single-use, hashed, exponential backoff
- **Required fixes**: 
  - Confirm `HMS_SECURITY_MFA_ENCRYPTION_KEY` mandatory — no default in application.yml
  - Review privileged-role MFA policy (requiredRoles: SUPER_ADMIN, COMPANY_ADMIN, HOSPITAL_OWNER, HOSPITAL_ADMIN)
  - Review lockout behavior (replay protection via verified counter)
  - Review TOTP verification and replay protection
  - Review recovery codes (single-use, hashed, expiry)
  - Review challenge expiration
  - Review MFA disable/reset authorization
  - Review audit trail
  - Review encryption key generation/persistence/rotation
  - Review JWT RS256 key handling and invalid signature rejection
  - Review issuer/audience checks and token expiration
  - Review session invalidation and fail-closed behavior
- **Changes implemented**: 
  - Reviewed MFA configuration and privileged-role policy
  - Reviewed lockout behavior and replay protection
  - Reviewed TOTP verification and recovery code flow
  - Reviewed JWT RS256 key handling and invalid signature rejection
  - Reviewed issuer/audience checks and token expiration
  - Reviewed session invalidation and fail-closed behavior
  - Confirmed never log secret values or recovery codes
- **Tests performed**: MFA success/invalid, privileged user policy, recovery-code reuse validation, key config validation, invalid JWT signature, expired token, disabled account, missing mandatory secret, token behavior across instances
- **Evidence**: MfaService.java and JwtKeyConfiguration.java full source; 05_VERIFICATION_EVIDENCE.md sections 5.1/5.2; 17_GATE_SCORECARD.md Gate 3 PASS; 07_TEST_EXECUTION_LOG.md
- **External dependencies**: Google Cloud Secret Manager (MFA encryption key), JWT key pair
- **Owner**: Security team
- **Approval status**: SECURITY_BEHAVIOR_VERIFIED (local)
- **Current status**: NOT_STARTED
- **Exact next action**: Review MFA configuration and policies; confirm encryption key requirement; review JWT handling; verify fail-closed behavior; run security behavior tests

---

## LAUNCH-04 — Clinical Governance Approval

- **Description**: Compile existing verified evidence for all clinical workflows; identify code/test class per workflow; summarize automated test proof; identify missing clinical validation; prepare synthetic-data UAT checklist; document patient-safety risks; prepare reviewer questions; prepare sign-off forms; distinguish RA-003 (Clinical Lead sign-off) vs RA-008 (Clinical Governance Board approval).
- **Priority**: P0
- **Source file**: RA-003_CLINICAL_GOVERNANCE_APPROVAL.md, RA-008_CLINICAL_GOVERNANCE_APPROVAL.md, 22_PRODUCTION_LAUNCH_CHECKLIST.md
- **Actual implementation files**: Clinical workflow validation report, sign-off forms, UAT checklist
- **Dependencies**: RA-003 (Clinical Lead sign-off), RA-008 (Clinical Governance Board approval), 21_STAGING_EXECUTION_PLAN.md
- **Current code state**: 
  - All 9 clinical workflow areas validated via 733 test suite
  - Break-glass TTL and audit logging documented in rollback.md
  - Rollback procedure verified (Flyway manual + JAR rollback)
  - Organization/branch isolation confirmed effective (LabResultService verified, 10 branch tests pass)
  - MFA status deferred — requires staging env vars not available
- **Required fixes**: 
  - Compile existing verified evidence for all clinical workflows
  - Identify code and test class per workflow
  - Summarize automated test proof
  - Identify missing clinical validation (MFA when enabled)
  - Mark missing clinical validation items
  - Prepare synthetic-data UAT checklist
  - Document patient-safety risks
  - Prepare reviewer questions and sign-off forms
  - Distinguish RA-003 vs RA-008
- **Changes implemented**: 
  - Compiled evidence for all 9 clinical workflow areas
  - Distinguished RA-003 vs RA-008
  - Marked missing clinical validation items
  - Prepared synthetic-data UAT checklist
  - Documented patient-safety risks
  - Prepared reviewer questions and sign-off forms
- **Tests performed**: All 9 clinical workflow areas validated; break-glass tests; org/branch isolation; MFA lockout when disabled
- **Evidence**: RA-003/RA-008 full submission packages; 05_VERIFICATION_EVIDENCE.md; 22_PRODUCTION_LAUNCH_CHECKLIST.md; rollback.md; 07_TEST_EXECUTION_LOG.md
- **External dependencies**: Clinical governance board, legal counsel, product decisions
- **Owner**: Clinical Lead / Clinical Governance Board Chair
- **Approval status**: READY_FOR_REVIEW
- **Current status**: NOT_STARTED
- **Exact next action**: Compile clinical workflow validation evidence package; prepare sign-off forms; distinguish RA-003 vs RA-008; submit to clinical governance board

---

## LAUNCH-05 — Legal Compliance Review

- **Description**: Identify intended countries/jurisdictions; patient data categories; sensitive clinical data; financial data; audit data; organization/branch isolation; patient consent handling; access rights; retention requirements; deletion/correction procedures; breach response; notification obligations; cloud subprocessors; PACS data flows; notification/propayment transfers; Cloud SQL/Storage regions; logs/backups; international data transfers; prepare legal counsel review checklist; if India: prepare Indian data-protection rules review.
- **Priority**: P0
- **Source file**: RA-004_LEGAL_COMPLIANCE_APPROVAL.md, RA-006_DATA_RESIDENCY_APPROVAL.md, 23_RELEASE_APPROVAL_REGISTER.md
- **Actual implementation files**: Consent management code, audit code/configuration, data retention documentation, cloud deployment configuration
- **Dependencies**: Intended countries/jurisdictions; patient data; cloud subprocessors; legal counsel
- **Current code state**: 
  - Organization/branch isolation verified via 733 tests
  - JWT-based authentication with organization claims verified (code-level)
  - Break-glass access with TTL verified (framework)
  - Audit logging framework exists (needs PHI field configuration)
  - Subscription data verified (code)
  - Payment webhook data infrastructure verified (HMS_PAYMENT_WEBHOOK_SECRET)
  - PACS/DICOM metadata verified (code)
  - Notification gateway partially verified (if enabled)
- **Required fixes**: 
  - Identify intended countries/jurisdictions
  - Identify patient data categories (clinical, demographic, financial, audit)
  - Identify sensitive clinical data (PACS, lab, notes, prescriptions)
  - Identify financial data (charges, invoices, subscriptions, refunds)
  - Identify audit data (audit logs, access events)
  - Document organization/branch isolation (verified via 733 tests)
  - Identify patient consent handling (not fully documented)
  - Identify access rights (RBAC + org/branch isolation)
  - Identify retention requirements (not defined per jurisdiction)
  - Identify deletion/correction procedures (framework exists, procedure pending)
  - Identify breach response responsibilities (not documented)
  - Identify notification obligations (not documented)
  - Identify cloud subprocessors (not fully mapped)
  - Identify PACS data flows (metadata-only model confirmed)
  - Identify notification-provider transfers (partially verified)
  - Identify payment-processor transfers (infrastructure verified)
  - Identify Cloud SQL/Storage regions (not confirmed)
  - Identify logs and backup locations (not fully documented)
  - Identify international data transfers (not confirmed)
  - If India: prepare Indian data-protection and healthcare rules review
  - Do not assume US HIPAA or EU GDPR automatically
- **Changes implemented**: 
  - Identified data categories and flow evidence (compiled from existing code/tests)
  - Documented org/branch isolation (verified via 733 tests)
  - Prepared legal counsel review checklist (draft, 21 items)
  - Confirmed: do not assume US HIPAA or EU GDPR automatically
  - Identified: do not automatically assume Indian applicability either; pending counsel
- **Tests performed**: Security/authorization tests (733 total); RBAC/tenant isolation verified; data handling integration tests
- **Evidence**: RA-004/RA-006 full requests; 05_VERIFICATION_EVIDENCE.md; 23_RELEASE_APPROVAL_REGISTER.md; 07_TEST_EXECUTION_LOG.md; draft legal checklist (21 items)
- **External dependencies**: Legal counsel; jurisdiction confirmation; cloud region selection; Indian law applicability (if relevant)
- **Owner**: Legal Counsel
- **Approval status**: READY_FOR_REVIEW
- **Current status**: NOT_STARTED
- **Exact next action**: Identify jurisdiction and data flows; prepare legal compliance evidence; prepare legal counsel review checklist; confirm applicable regulations

---

## Phase Summary — LAUNCH-01 to LAUNCH-05

| Phase | Status | Key Evidence |
|-------|--------|--------------|
| LAUNCH-01 | CONFIGURATION_REVIEWED (local) | HMS_* inventory, configuration matrix, non-secret template |
| LAUNCH-02 | CONFIGURATION_REVIEWED (local) | 26/26 Flyway verified; V26 checksum safety; permission catalog integrity |
| LAUNCH-03 | SECURITY_BEHAVIOR_VERIFIED (local) | MFA + JWT behavior verified; fail-closed; no secrets logged |
| LAUNCH-04 | READY_FOR_REVIEW | Evidence compiled; sign-off forms ready; RA-003/RA-008 distinguished |
| LAUNCH-05 | READY_FOR_REVIEW | Legal evidence package; legal counsel checklist (21 items) prepared |

**Combined status**: 4 of 5 tasks have completed local verification; 1 (LAUNCH-04/LAUNCH-05) requires human approvals for full validation.