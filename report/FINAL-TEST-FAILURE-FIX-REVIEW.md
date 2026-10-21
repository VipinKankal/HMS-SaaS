# HMS SaaS — CI 39621680654 failure-fix review

Reviewed on 21 October 2026. No commit or push performed.

Baseline: [GitHub Actions run 39621680654](https://github.com/VipinKankal/HMS-SaaS/actions/runs/39621680654), job 119306457094, commit `644342ac3c82f2d68451bb389ee45c3681ad8af3`. The downloaded job log confirms **818 tests, 8 failures, 1 error, 0 skipped**. The older `report/backend-ci/original-job.log` belongs to an earlier container-start failure and was not used as evidence for this run.

## Verification status

**FIXED:** All 8 failures and 1 error from the original CI run pass locally. The four affected test classes pass **24 tests, 0 failures, 0 errors, 0 skipped** within the final full-suite run.

**FIXED:** The final full backend run is **BUILD SUCCESS: 830 tests, 0 failures, 0 errors, 0 skipped**.

**UNVERIFIED:** Exact Linux/Java patch/PostgreSQL 14 CI parity, a fresh GitHub Actions run and the CI-only checks listed below.

| Final test class | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Flow03HospitalOwnerBackendIntegrationTests | 7 | 0 | 0 | 0 |
| HospitalAdminStaffManagementIntegrationTests | 10 | 0 | 0 | 0 |
| PatientServiceTest | 6 | 0 | 0 | 0 |
| OpenApiDocumentationTest | 1 | 0 | 0 | 0 |
| Entire backend | 830 | 0 | 0 | 0 |

Final command, from the repository root, with JAVA_HOME/PATH selecting the available Java 25 installation:

```powershell
./backend/scripts/Test-Postgres.ps1 -LogName final-review-full.log
```

The final command completed successfully. Evidence: [full test log](../backend/target/v49-full.log), [focused V49 log](../backend/target/v49-focused5.log), [OpenAPI negative reproduction](../backend/target/final-review-openapi-repro.log), [missing-summary response](../backend/target/openapi-review-before.json), [verified JSON export](../backend/target/openapi-review-after.json), and [verified YAML export](../backend/target/openapi-review-after.yaml). The disposable database shutdown was confirmed in the PostgreSQL log.

The initial local reproduction ran 22 tests with 2 failures and no errors or skips: the cross-branch onboarding fixture and the OpenAPI inventory comparison. The four original FLOW-03 scenarios, PatientService test, staff status guard test and clinical-caller rejection test already passed in that baseline.

## Original CI failures: cause and specific correction

| CI issue | Cause and correction | Final status |
| --- | --- | --- |
| FLOW-03 `onboardingInvitationIsLockedUntilVerifiedPaymentAndRecipientIsImmutable` | Old request omitted required branch setup fields. Current `branchRequest()` supplies every required field; the test exercises approval, visit completion, invitation locking and saved-recipient replay. | **FIXED** |
| FLOW-03 `failedPaymentKeepsInvitationLocked` | Same request validation failure. Complete fixture now reaches payment failure and retry, and asserts invitation remains locked. | **FIXED** |
| FLOW-03 `duplicateBranchCodeAndAdminEmailAreRejected` | Same request validation failure. Complete fixture now reaches duplicate branch-code rejection and the current separate invitation API's existing-user-email rejection. | **FIXED** |
| FLOW-03 `ownerCannotAccessAnotherHospitalsOnboarding` | Same request validation failure prevented creating the first tenant's record. Complete fixture reaches direct cross-tenant denial and isolated listing assertions. | **FIXED** |
| Staff `crossBranchAndCrossTenantStaffReadsAreDenied` | Owner was used to onboard a doctor, but `StaffOnboardingService` authorizes HOSPITAL_ADMIN/SUPER_ADMIN, not HOSPITAL_OWNER. Provision through a branch-B administrator, then verify branch-A read denial, direct cross-tenant read denial and tenant-scoped directory results. No onboarding role was added. | **FIXED** |
| Staff `loginAccessControlsEnforcePermissionsAndPrivilegedTargetGuards` | Missing suspension remark was validated before the owner/self guard, returning 400 instead of self-management 403. Target scope, privileged-target guard, self guard and applicable role/permission checks now precede the remark and transition checks. | **FIXED** |
| Staff `unauthenticatedAndClinicalCallersCannotAccessTheStaffSurface` | Test expected generic ACCESS_DENIED for onboarding, while the service deliberately returns STAFF_ONBOARDING_FORBIDDEN. Current assertion matches that domain-specific 403; directory access still asserts ACCESS_DENIED. | **FIXED** |
| OpenAPI `documentsEveryRuntimeRouteAndServesUsableSwaggerWithoutDatabaseWrites` | CI bulk-pricing controller lacked `@Operation`. Restoring its summary/description and explicit 201 annotation fixes the missing documentation at its source. Original failure reproduced locally by temporarily removing those annotations, then restoring them in `finally`. Additional inventory defects were investigated and corrected below. | **FIXED** |
| Patient `listScopesToOrganizationWithFilters` (error) | Test stubs `searchWithContactsAndIdentifiers`, but CI implementation calls unstubbed `findAll`, so Mockito returns null. Current implementation uses the existing contact/identifier search for nonblank q and the organization-scoped Specification for blank q. No repository query or mock result is replaced with an empty fallback. | **FIXED** |

## Exact FLOW-03 validation analysis

All four CI HTTP 400 responses have `error.code = VALIDATION_ERROR`, `error.message = Request validation failed` and the same details:

```json
[
  "addressLine1: must not be blank",
  "branchType: must not be blank",
  "city: must not be blank",
  "phone: must not be blank",
  "postalCode: must not be blank",
  "state: must not be blank",
  "visitContactMobile: must not be blank",
  "visitContactName: must not be blank"
]
```

`BranchOnboardingCreateRequest` requires ten fields: those eight plus `branchName` and `planId`. The current fixture supplies all ten with values within their size constraints. `organizationId` and `branchCode` are optional; the trusted tenant comes from authentication. `email` is optional (`@Email`, `@Size`, without `@NotBlank`); adding email alone cannot fix these failures. The current fixture includes a valid example email.

Added a real HTTP regression that removes each of the ten required fields individually and checks the exact validation code and field message. No DTO or API validation constraint was changed.

## StaffAccessService authorization review

`updateAccountStatus` now checks target organization/branch scope, privileged-target restrictions and self-management before suspension-specific role/permission authorization, followed by business validation. ACTIVE still requires USER_UPDATE; non-owner disabling/suspension still requires USER_DISABLE; suspension still requires HOSPITAL_OWNER/HOSPITAL_ADMIN and a remark. Existing credential/transition validation remains unchanged. Controller DTO validation continues to run at the HTTP boundary.

HTTP checks cover authorized missing remark = 400 SUSPENSION_REMARK_REQUIRED; clinical missing remark = 403 ACCESS_DENIED; privileged target with or without remark = 403 TARGET_PRIVILEGED_ROLE_FORBIDDEN; owner self-suspension without remark = 403 SELF_MANAGEMENT_FORBIDDEN; foreign-tenant suspension without remark = 403. Suspension, revoked login and reactivation are exercised through the real service/controller path.

Scope still uses `requireOrganizationMatch` and persisted branch assignments. The separate staff onboarding guard remains HOSPITAL_ADMIN/SUPER_ADMIN plus USER_CREATE. Changing the cross-branch fixture does not grant owners staff onboarding access. Other access methods retain their existing permission and target guards; no new role bypass was added.

## OpenAPI investigation

The exact CI assertion is `operation.path("summary").asText().isNotBlank()`, labelled with method/path. CI fails for POST `/api/v1/owner/pricing/versions/bulk` at original line 108. The source endpoint exists and maps `createBulk` correctly, but the CI version has neither `@Operation` nor its 201 response annotation. Its generated response has operationId `createBulk` and no summary/description. Temporarily restoring this source defect locally reproduces the same blank-summary assertion. Evidence is in `backend/target/final-review-openapi-repro.log` and `backend/target/openapi-review-before.json`. This is a source defect, not an environment-specific failure.

Configuration reviewed: springdoc 3.1.1, OpenAPI 3.0, `/api/v1/**` path filter, and the existing security/error customizer. The customizer configures authentication schemes, response errors and authorization-header handling; it does not manufacture summaries. `OpenApiDocumentationTest` loads the real controller mappings with mocked dependencies and requests `/v3/api-docs` over HTTP. Added an early `target/openapi-review.json` snapshot so a later failed assertion still leaves the generated output available.

After the summary fix, the baseline reaches the unchanged inventory equality assertion and exposes missing mappings. `document-api.cjs` truncated a named path array at the `}` inside `{id}` and excluded an inline `@RestController @RequestMapping` declaration. Fixed quoted-string handling in named arrays and controller detection, then regenerated only the inventory without rewriting controller annotations or API_DOCUMENTATION.md. The resulting inventory contains 639 mapping rows representing 637 unique method/path pairs; the repeated lab order paths have different handler/query-parameter mappings. Its unique method/path set matches captured runtime OpenAPI exactly, with no missing or extra routes. The existing assertion compares sets and remains intact.

The final test additionally checks descriptions, tags, operation-id uniqueness, 400 responses, route/inventory coverage, schema references, security schemes, validation schemas, JSON/YAML, Swagger UI and unauthenticated patient access. Its result is recorded in the final verification section.

## PatientService null-page investigation

The original test was already stubbing contact/identifier search. The CI service instead called `findAll(criteria, pageable)`. This is an invocation mismatch, not evidence that Spring Data returned a null Page from a database query. Spring Data's pageable methods return a Page, including when no rows match. The existing patient search contract includes contacts and permitted identifiers, so the current nonblank-q repository dispatch restores that behavior while preserving tenant/filter arguments; blank-q still uses the organization predicate.

Removed the observed null-to-empty success fallback from PageResponse. `PageResponse.from` now explicitly requires a nonnull repository page. Strengthened the search test to map an actual patient and assert ID, organization, UHID and result count, and added a regression proving an unexpected null repository Page fails instead of returning successful empty results. The repository SQL was inspected and was not changed in this review.

## Complete scoped diff review

The checkout contains substantial existing staged package moves and other edits beyond the three mentioned files. They were not reset or staged again. [Scoped patch against the CI commit](ci-39621680654-review.patch) includes the relevant old/new paths, source changes and inventory, including existing changes; it is not a claim that all included edits were authored in this review.

| File (current path) | Review outcome / change |
| --- | --- |
| `backend/src/test/java/com/hms/modules/onboarding/Flow03HospitalOwnerBackendIntegrationTests.java` | Reviewed complete fixture and four original failing scenarios; added per-required-field HTTP validation regression. Existing approval/payment/invitation/cross-tenant checks retained. |
| `backend/src/main/java/com/hms/modules/staff/service/StaffAccessService.java` | Retained target guards moved ahead of validation; moved remark validation after applicable role and permission checks. No state, credential or permission rule removed. |
| `backend/src/test/java/com/hms/modules/staff/HospitalAdminStaffManagementIntegrationTests.java` | Correct branch-B onboarding actor; direct foreign-tenant read/mutation assertions and authorization-before-remark cases added. Reviewed existing domain error-code correction. |
| `backend/src/main/java/com/hms/common/response/PageResponse.java` | Explicit nonnull source requirement; no successful empty response for a null Page. |
| `backend/src/main/java/com/hms/modules/patient/service/PatientService.java` | Reviewed existing correction from unconditional findAll to search dispatch for q; no additional edit. |
| `backend/src/test/java/com/hms/DatabaseFoundationIntegrationTests.java` | Added V49 patient columns/types/nullability, allowed the intentional estimated-age check and patient organization/branch index, accounted for V49 nullable last name and registration-path default, and included the existing patient-family extension in PK/FK verification. |
| `backend/src/test/java/com/hms/modules/patient/PatientServiceTest.java` | Populated Page/result assertions and explicit null-contract regression. |
| `backend/src/main/java/com/hms/modules/pricing/OwnerPricingController.java` | Reviewed existing bulk-operation summary/description and 201 annotation; temporarily removed for negative reproduction and restored exactly. |
| `backend/src/main/java/com/hms/config/OpenApiConfiguration.java` | Reviewed real springdoc security/error customization; no additional edit. |
| `backend/src/test/java/com/hms/OpenApiDocumentationTest.java` | Existing import moves reviewed; early generated JSON snapshot added. All assertions retained. |
| `backend/tools/document-api.cjs` | Fixed named path-array parsing with quoted braces and inline controller discovery; reviewed existing mapping-path/package-move support. |
| `backend/docs/api-inventory.json` | Regenerated mapping inventory to cover real aliases and registration endpoint. |
| `backend/docs/openapi.json`, `backend/docs/openapi.yaml` | Full OpenAPI assertions passed and exported both formats. Preserved verified exports under target as review evidence, then restored the unchanged tracked snapshots to avoid introducing a broad generated-document diff. |

No tests were disabled, skipped intentionally, or deleted by this review. No permission, tenant-scope, validation, transition or schema assertion was relaxed. Verification helpers and raw diagnostic evidence are under ignored `backend/target/`; they are not production changes.

## Environment and remaining limits

Java 25 is available and was used: OpenJDK `25-loom+1-11`, an early-access Loom build. The project still requires Java 25; pom.xml was not changed. Maven 3.10.0 runs offline against existing dependencies. Local PostgreSQL is 18; CI uses PostgreSQL 14.24 on Linux and Java 25.0.4.1. Exact CI platform/patch parity and a new GitHub Actions run remain UNVERIFIED; no workflow was rerun or pushed.

The sandbox denied PostgreSQL's restricted-token startup and Maven dependency-cache locks. Approved execution outside the sandbox enabled real verification with a new loopback-only disposable `hms_test` database. The test launcher stops that database in `finally`.

The former catalog failure was in the verifier: it described the pre-V49 patients table and omitted V49’s intentional schema extensions. V49 itself was not modified. The verifier now checks all 12 columns, their PostgreSQL types and nullability, `registration_path`’s `NON_ABHA` default, `chk_patient_estimated_age`, `idx_patients_organization_branch`, and the existing patient-family extension keys. This is FIXED.

CI-only Flyway CLI validation, packaging, dependency vulnerability scanning, Checkstyle/PMD/SpotBugs, secrets scanning and SBOM steps were not executed by the local Maven test invocation; they remain UNVERIFIED. Their skipped status in the original CI run is a workflow consequence of its failed tests, not a local test PASS.
