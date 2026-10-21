# HMS SaaS — Safe Git Change Isolation Plan

**Repository:** `D:\HMS-SaaS`  
**Branch:** `main`  
**Review mode:** read-only; no index or working-tree mutation performed

## Current repository identity

- Branch: `main`
- HEAD: `644342ac3c82f2d68451bb389ee45c3681ad8af3`
- Upstream: `origin/main` (status reports the branch is aligned)
- Current status: 5,879 entries, including a large staged package migration, generated verification data, frontend changes, reports, and untracked files.

## Intended fix paths

The proposed CI-fix set identified in the prior review is:

```text
backend/src/main/java/com/hms/modules/staff/service/StaffAccessService.java
backend/src/main/java/com/hms/common/response/PageResponse.java
backend/src/main/java/com/hms/modules/pricing/OwnerPricingController.java
backend/tools/document-api.cjs
backend/docs/api-inventory.json
backend/src/test/java/com/hms/DatabaseFoundationIntegrationTests.java
backend/src/test/java/com/hms/modules/onboarding/Flow03HospitalOwnerBackendIntegrationTests.java
backend/src/test/java/com/hms/modules/patient/PatientServiceTest.java
backend/src/test/java/com/hms/modules/staff/HospitalAdminStaffManagementIntegrationTests.java
backend/src/test/java/com/hms/OpenApiDocumentationTest.java
```

The first five tracked paths have ordinary unstaged diffs against HEAD. The other five `com.hms.modules...` paths are currently untracked in this worktree and do not exist at those paths in HEAD. They therefore cannot be represented by a normal ten-file `git diff HEAD` without also deciding how the pending package migration is to be committed.

## HEAD, index, and worktree assessment

- `git diff HEAD` shows the combined result of index plus worktree, including broad package moves/deletions and generated artifacts.
- `git diff --cached` contains thousands of staged additions, including `.verification-current`, reports, frontend files, V48/V49 migrations, and the new `com.hms.security`/`com.hms.modules` tree.
- `git diff` contains unstaged modifications and deletions, including the old package tree and unrelated frontend/docs/job changes.
- Several candidate fix files are `??` rather than tracked modifications. This is evidence that the passing Java build used a pending package migration as part of its source tree.

## Dependency assessment

### Security package migration

`StaffAccessService.java` imports `com.hms.security.AuthorizationService` and `com.hms.modules.*` types. Those packages are not present at the same paths in HEAD; they are part of the staged/new package migration. The service fix cannot compile independently at HEAD unless the required migration files are included or the service is mapped back to the old package layout. The old `com.hms.common.security/*` tree is simultaneously shown as deleted in the worktree, so those deletions must not be staged as an accidental side effect.

The same dependency applies to the staff integration test and the Flow 03/patient tests, which import `com.hms.modules.*` and `com.hms.security.*` classes. RBAC and tenant-isolation behavior must be reviewed together with the migration; isolating only the service file would produce an incomplete or misleading commit.

### V48/V49 migrations

`V48__patient_family_relationships.sql` and `V49__patient_registration_profile_fields.sql` are staged additions and absent from HEAD. `DatabaseFoundationIntegrationTests.java` contains explicit V49 catalog assertions and therefore depends on V49 being available in the commit or in the receiving branch. The production V49 SQL was not edited in the working tree. The migration dependency is real, not incidental.

### OpenAPI and generated documentation

`OpenApiDocumentationTest.java`, `document-api.cjs`, and `api-inventory.json` are related, but the inventory has a large generated-looking diff. The controller/configuration sources used by the test also sit in the pending package migration. Regenerate and review the output in an isolated checkout before including it; do not commit a generated snapshot merely because the local test passed.

## Accidental deletions, generated files, and secrets

- The status contains approximately 1,230 unstaged deletions, including old backend/frontend package trees. They are not safe to stage as part of the CI fix.
- `.verification-current`, `.m2-codex-verify`, PostgreSQL test-data files, Playwright output, and many report files are generated or verification artifacts and should be excluded.
- No secret-bearing file was intentionally identified in the ten-file candidate set. Before staging, run a tracked/untracked secret scan (for example `git grep` for private-key markers and review environment/config files) in the isolated checkout.

## Proposed safe isolation commands (after explicit approval)

Do not run these commands yet. They are the planned, reversible sequence:

1. Preserve the current state without changing it: export `git status --porcelain=v1`, `git diff`, and `git diff --cached` to review artifacts outside the repository, and record hashes of candidate files.
2. Create a fresh worktree from HEAD in a sibling directory, leaving this worktree untouched: `git worktree add <isolated-path> main`.
3. Apply only an explicitly reviewed patch for the intended files. For untracked module files, copy/apply them only after the package-migration dependency list is approved; do not use a blanket `git add .`.
4. Add paths explicitly with `git add -- <path>...`, inspect `git diff --cached --check`, `git diff --cached --name-status`, and `git diff --cached --stat`.
5. Run the focused tests, then the complete 830-test suite and migration validation in the isolated worktree.
6. Keep the original worktree as the recovery copy until the isolated result is accepted.

## Verification after isolation

- Confirm `git status --short` contains only intended paths.
- Confirm no `V*.sql` migration is modified after application; validate Flyway on a fresh non-destructive test database.
- Run Java 25 focused tests for Flow 03, staff access, patient service, OpenAPI, and database foundation.
- Run the complete backend suite: 830 tests, zero failures/errors/skips.
- Inspect generated `/v3/api-docs` and the exact OpenAPI assertion.
- Re-run security/tenant isolation tests and review the staged diff for authorization ordering and self-management restrictions.

## Rollback/recovery plan

The current worktree and index must remain untouched until approval. If an approved isolated worktree is wrong, discard only that disposable worktree and recreate it from the recorded HEAD; the original worktree remains the recovery source. Do not reset, clean, delete, or stash the original state as part of isolation.

## Remaining risks

1. The ten-file list is not independently buildable from HEAD because five paths are new package-migration paths.
2. V48/V49 are staged additions and are required by the database foundation assertions.
3. The staged package migration may contain security-sensitive changes beyond the CI fixes.
4. Generated artifacts and reports substantially obscure the intended patch boundary.

## Final decision

**BLOCKED.** The repository is not ready for safe isolation until the owner decides whether the package migration and V48/V49 migrations are part of the same release. Once that dependency boundary is approved, the explicit-path worktree procedure above is ready to execute. No Git changes were made during this review.
