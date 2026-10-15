# HMS SaaS — Resume Instructions (Phase 1: LAUNCH-01 to LAUNCH-05)

## Mandatory Resume Protocol

### Phase 0 — Resume and Protect Existing Work
**Before every execution start:**
1. Read `03_EXECUTION_STATE.json` — authoritative checkpoint for resumable execution
2. Read `46_LAUNCH_01_TO_05_TODO.md` — persistent TODO for LAUNCH-01 to LAUNCH-05
3. Read `47_LAUNCH_01_TO_05_PROGRESS.md` — progress tracking for launch tasks
4. Inspect Git status at main branch — worktree contains reorganization changes across all 26 domain packages
5. Identify interrupted work — recheck any partial changes; continue from exactNextAction
6. If `03_EXECUTION_STATE.json` is malformed: preserve original and safely repair JSON syntax; do not destroy task history

**CURRENT STATE SUMMARY (from 03_EXECUTION_STATE.json):**
- Execution phase: PHASE_U_PRODUCTION_READINESS
- Current task: LAUNCH-001 (IN_PROGRESS)
- 733/733 tests passing (0 failures, 0 errors, 0 skipped) — BUILD SUCCESS
- 26/26 Flyway migrations verified (V18-V25 + V26__seed_permission_catalog.sql)
- V26 seeds 84 permission codes via ON CONFLICT (code) DO NOTHING
- LOCAL_CODE_VERIFIED ✓ — backend code verified and ready
- 22/22 Master Findings Register items: 18 RESOLVED, 3 DEFERRED with documented rationale
- Staging: NOT_VERIFIED — no PostgreSQL instance, no HMS_* environment variables set
- Production: LOCAL_CODE_VERIFIED ✓ — code verified; infrastructure and approvals pending
- 7 of 8 release approvals PENDING in 23_RELEASE_APPROVAL_REGISTER.md (RA-001 APPROVED)
- SUB-H-002 (renewal workflow) DEFERRED_PRODUCT_DECISION — pending product business rules

### ACTIVE BLOCKERS (require external infrastructure or human decisions):
1. **Staging infrastructure**: No PostgreSQL instance available; no HMS_* environment variables provisioned
2. **Clinical governance approval**: RA-003 PENDING — submit clinical workflow validation report to governance board
3. **Legal compliance review**: RA-004 PENDING — legal review required for patient data processing and PHI compliance
4. **SUB-H-002 renewal workflow**: DEFERRED_PRODUCT_DECISION — pending product business rules (pricing, grace periods, trial extension, payment gateway integration)

### EXECUTION SURVIVAL GUIDE:
- `THIS FILE` is the authoritative resume point. Always check this file first.
- If `03_EXECUTION_STATE.json` exists: Read it. Read `01_MASTER_TODO.md` and `42_MAIN_11_GCP_CONFIG_MATRIX.md`. Validate current Git state. Identify last safely completed task. Recheck any interrupted partial change. Continue from exactNextAction. Do not recreate completed work.
- If `03_EXECUTION_STATE.json` does NOT exist: Initialize the plan. Preserve existing previous reports. Start from Phase A.
- If session stops mid-task: Leave accurate progress. Leave changes safely inspectable. Record tests still pending. Do not falsely mark completion.
- Never keep the only progress record in conversational memory.

### IMMEDIATE NEXT ACTIONS (in order of priority):
1. Provision staging PostgreSQL database (Version 14+)
2. Set all HMS_* environment variables (especially mandatory: MFA encryption key, PACS credentials, Redis config, rate limiting, document/report secrets)
3. Create application-staging.yml or configure spring.profiles.active=staging
4. Deploy the built artifact (mvn package → hms-saas-0.1.0-SNAPSHOT.jar)
5. Run the validation checklist from 21_STAGING_EXECUTION_PLAN.md
6. Obtain clinical governance sign-off (submit validation report to governance board)
7. Obtain legal compliance sign-off (legal review of data handling, privacy, consent)
8. Await product decision on SUB-H-002 (renewal business rules)
9. Update release approval register (RA-002 through RA-008)
10. Execute staging validation checklist and mark live checks NOT_VERIFIED if infra unavailable
11. Update release gate scorecard and production readiness report with staging evidence

### DO NOT REDO:
- Do not reverify 733/732 tests unless interrupted mid-test run
- Do not overwrite existing work in source code unless a confirmed defect is found
- Do not reset Git or discard user changes (worktree reorganization is valuable user work)
- Do not claim production readiness solely because Maven tests pass — infrastructure and governance remain

### RESOURCES:
- Execution state: reports/production-readiness/03_EXECUTION_STATE.json
- Master TODO: reports/production-readiness/01_MASTER_TODO.md
- Progress log: reports/production-readiness/02_PROGRESS_LOG.md
- Findings register: 04_FINDINGS_REGISTER.md (reconciled with current source)
- Implementation changelog: 06_IMPLEMENTATION_CHANGELOG.md (in progress)
- Test execution log: 07_TEST_EXECUTION_LOG.md (in progress)
- Staging execution plan: 21_STAGING_EXECUTION_PLAN.md
- Production launch checklist: 22_PRODUCTION_LAUNCH_CHECKLIST.md
- Release approval register: 23_RELEASE_APPROVAL_REGISTER.md
- Release gate scorecard: 17_RELEASE_GATE_SCORECARD.md
- Final production readiness report: 19_FINAL_PRODUCTION_READINESS_REPORT.md
- GCP config matrix: 42_MAIN_11_GCP_CONFIG_MATRIX.md
- Launch TODO: 46_LAUNCH_01_TO_05_TODO.md
- Launch progress: 47_LAUNCH_01_TO_05_PROGRESS.md

### IMMEDIATE NEXT ACTION PRIORITY ORDER:
1. **Provision staging PostgreSQL** (Version 14+)
2. **Set all HMS_* environment variables** (especially mandatory: MFA encryption key, PACS credentials, Redis config, rate limiting, document/report secrets)
3. **Create application-staging.yml** or configure spring.profiles.active=staging
4. **Deploy the built artifact** (mvn package → hms-saas-0.1.0-SNAPSHOT.jar)
5. **Run validation checklist** from 21_STAGING_EXECUTION_PLAN.md
6. **Obtain clinical governance sign-off** (submit validation report to governance board)
7. **Obtain legal compliance sign-off** (legal review of data handling, privacy, consent)
8. **Await product decision on SUB-H-002** (renewal business rules)
9. **Update release approval register** (RA-002 through RA-008)
10. **Execute staging validation checklist** and mark live checks NOT_VERIFIED if infra unavailable
11. **Update release gate scorecard** and production readiness report with staging evidence