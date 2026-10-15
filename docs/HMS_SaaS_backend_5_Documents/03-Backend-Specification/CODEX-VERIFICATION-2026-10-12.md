# Independent verification and implementation record

This record supersedes historical completion percentages, without removing implementation ownership or earlier evidence. Branch: `codex/backend-completion-20261012`. OpenCode changes are available as uncommitted working-tree files; there is no distinct OpenCode commit to certify. The initial import and all existing changes were preserved.

## Current evidence

- Fresh isolated PostgreSQL 18: `backend/target/codex-completion-full3.log`: **622 tests, zero failures, errors or skips**. Flyway V1–V17, including V9 clinical-note history, execute against a fresh database. This replaces the historical 394/4 claim for that source revision.
- `codex-clinical-appointment.log`: 20 passing tests, including real concurrent first-slot appointment booking, holiday/timezone validation, clinical immutability and portal credential tests.
- `codex-rbac-doctor-wiring.log`: 45 passing tests, including application-context wiring, RBAC escalation denial and doctor scope tests.
- `codex-completion-full4.log`: 622 passing tests including tenant administration/catalog changes. `codex-completion-full5.log`: 626 tests, zero failures/errors/skips, including holiday isolation and OPD reference validation. Later RBAC, global-catalog and notification fixes have a separate subsequent verification run.
- Docker's Linux engine pipe is unavailable. PostgreSQL is available through the isolated test script. No real Redis, external PACS, notification gateway, payment gateway or object-storage service has been verified.
- Fresh migration success does **not** establish populated-database upgrade compatibility.

## Codex corrective implementation (original ownership retained)

| Stable requirement | Corrections implemented | Remaining acceptance work |
| --- | --- | --- |
| C-04, I-05, I-07 | Scope company/platform, organization, branch and settings access; guard appointment/visit catalogs; restrict hospital holiday queries and writes; restrict global gender/blood-group/diagnosis catalog mutations to SUPER_ADMIN | Audit remaining catalogs, all permission/feature gates and management lifecycle behavior |
| I-04 | Require RBAC permissions; reject reserved-role and foreign-tenant escalation; prevent granting permissions the caller lacks when editing roles | Existing-role broader grants and inactive assignment are now guarded; target branch membership and concurrent role editing remain to review |
| I-06 | Restrict plan/subscription administration; validate organization/plan company consistency; server-derived pricing; lock subscription status mutation | Complete feature enforcement across all entitled modules |
| D-01 | Scope doctor/profile/schedule/fee/leave/block access; validate intervals, dates and fees; soft-delete audited children; interpret availability in branch timezone | Department/type relationship validation; profile update/status audit; availability holidays and complete lifecycle integration |
| AP-01, C-11 | Lock booking namespace; validate patient/doctor/department/type, schedule/leave/block/holiday; scoped reads and locked mutations; controlled transitions and audit | Full module acceptance review and doctor branch membership coverage |
| OPD-01 | Scope lists/resources/queue; derive tenant and numbering; serialize appointment check-in; validate references on create/update; audit lifecycle | Full lifecycle integration, doctor branch membership and appointment/visit consistency review |
| CL-01, CL-03, CL-04 | Derive patient/doctor; protect completed consultations/prescriptions; preserve original consultation on amendment; diagnosis master snapshots; audit changes | Full integration acceptance; diagnosis mutation locking; PDF generation workflow |
| DOC-01 | Validate patient organization before storage; branch-scoped reads; lock version increments; deny archived downloads | Finalized clinical/billing PDF generation, production object-storage adapter and portal-owned download workflow |
| P-02 | Persist failed login attempts; lock credentials; separate opaque portal bearer from staff JWT; patient/org scoping and finalized-only clinical reads; seven additional resource categories | Provisioning and owned document delivery; bounded legacy list endpoints; comprehensive sensitive-read audit |
| N-01 | Stop falsely marking external delivery successful through logging; HTTPS authenticated gateway adapter | Queue now joins the business transaction and dispatches after commit; atomic claim enforces schedule/backoff. Abandoned SENDING recovery and live gateway acceptance remain |
| REP-01, C-14 | Branch scope exports; neutralize CSV formulas; reject corrupt filters; lock competing export/expiry claims; worker audit context fallback | Complete company context and prescribed reminder/PDF/PACS/webhook retry jobs |
| C-15, C-16 | Atomic Redis Lua rate-limit window with TTL recovery; distrust arbitrary forwarded-IP headers; stricter portal authentication and report limits | Real Redis and TLS/deployment verification; complete cache/temporary-state coverage |
| TEST-01 | New tenant/security, actual HTTP portal, PostgreSQL login persistence and appointment concurrency regression tests | Populated upgrade tests; external integrations; every module's full acceptance matrix |

`Failed` in the master register means a known requirement-level acceptance defect remains, even when available regression tests pass. `Pending` means independent acceptance review is incomplete or an external verification environment is missing. `Done` implementation with pending verification is provisional, not certified completeness. Every row in the 43-row register retains an explicit implementation and verification status.

## Requirement accounting at this checkpoint

The register groups specification clauses into 43 stable requirements; these are **not** 43 individually enumerated acceptance criteria. Its percentages cannot prove every clause in the specification is covered.

- OpenCode: 37 assigned; 21 reported implementations retain Done, 16 are Partial after review; 8 verification Passed, 16 Pending, 13 Failed. Original ownership remains OpenCode for corrective work.
- Codex: 6 unique requirements assigned; 3 Done, 3 Partial; 0 requirement-wide Passed, 5 Pending, 1 Failed. Corrective subtasks and verification-only rows are excluded from unique requirement counts.
- Overall: 43 unique registered requirements; 24 Done implementation (provisional), 19 Partial/Pending; 8 verified, 21 verification Pending, 14 Failed. Implementation 55.81%; verification 18.60%.
- External verification blocks affect PACS-01, N-01, DOC-01, PB-01, C-15, C-16 and TEST-01. These overlap partial/pending rows and must not be added to the denominator.

There is still safe actionable implementation work. This checkpoint does not claim that backend completion has been achieved.
