# Super Admin backend organization

Follow-up: company, plan and feature administration layers and the platform bootstrap runner are now also organized under `roles/superadmin/`. See [the complete ownership mapping](SUPERADMIN-OWNED-MODULES-REPORT.md). The hospital-provisioning move and its verification below remain unchanged.

Moved the existing Super Admin hospital-provisioning endpoint and its orchestration into `com.hms.roles.superadmin.hospitals`. No endpoint, DTO field, authorization, idempotency or business-service behavior was changed.

```text
roles/superadmin/hospitals/
├── HospitalProvisioningController.java
├── HospitalProvisioningService.java
└── dto/
    ├── HospitalProvisioningRequest.java
    ├── ProvisioningBranchRequest.java
    └── HospitalProvisioningResponse.java
```

The existing `POST /api/v1/super-admin/hospital-provisioning` endpoint still requires `SUPER_ADMIN` and its original `Idempotency-Key` header. Shared organization, branch, subscription and invitation services, authorization and bootstrap code stay in their owning modules/security/bootstrap packages. No dedicated dashboard endpoint was invented.

## Moves

| Previous path | Current path |
| --- | --- |
| `backend/src/main/java/com/hms/modules/provisioning/controller/HospitalProvisioningController.java` | `backend/src/main/java/com/hms/roles/superadmin/hospitals/HospitalProvisioningController.java` |
| `backend/src/main/java/com/hms/modules/provisioning/service/HospitalProvisioningService.java` | `backend/src/main/java/com/hms/roles/superadmin/hospitals/HospitalProvisioningService.java` |
| `backend/src/main/java/com/hms/modules/provisioning/dto/request/HospitalProvisioningRequest.java` | `backend/src/main/java/com/hms/roles/superadmin/hospitals/dto/HospitalProvisioningRequest.java` |
| `backend/src/main/java/com/hms/modules/provisioning/dto/request/ProvisioningBranchRequest.java` | `backend/src/main/java/com/hms/roles/superadmin/hospitals/dto/ProvisioningBranchRequest.java` |
| `backend/src/main/java/com/hms/modules/provisioning/dto/response/HospitalProvisioningResponse.java` | `backend/src/main/java/com/hms/roles/superadmin/hospitals/dto/HospitalProvisioningResponse.java` |

## Verification

- Compared each moved file after reversing package/import substitutions: implementation bodies unchanged.
- No old provisioning-package references remain in executable source or configuration.
- JDK 25 compilation succeeds from a fresh isolated source/build copy, avoiding stale compiled classes at the old package path.
- **39 tests passed; zero failures, errors or skips**: HmsSaasApplicationTests (22), PlatformSecurityTest (3), OpenApiDocumentationTest (1), RoleServiceTest (8), UserRoleServiceTest (5).
- The context test verifies bean discovery after the package move. OpenAPI runtime mapping/security checks pass with the existing endpoint/inventory.
- Executed from the project root, with `JAVA_HOME=C:/Users/vipin/.jdks/loom-ea-25-loom+1-11` and its `bin` prepended to PATH:

```powershell
mvn -o -f .superadmin-refactor/check/pom.xml -B '-Dtest=HmsSaasApplicationTests,PlatformSecurityTest,RoleServiceTest,UserRoleServiceTest,OpenApiDocumentationTest,IdempotencyServiceTest' test
```

The selector also named `IdempotencyServiceTest`, but no test with that name exists in the current source; no dedicated idempotency test coverage is claimed. The implementation comparison confirms the existing idempotency calls were retained.

- Updated `backend/STRUCTURE.md`, `PROJECT-MAP.md`, and the earlier structure report's follow-up notice. Added `roles/superadmin/README.md` for role-to-module navigation.
- Diff whitespace checks pass. Existing local changes to generated `backend/docs/openapi.json`, `backend/docs/openapi.yaml` and unrelated test data were preserved.
- No browser or database integration rerun was needed for this package-only follow-up; those flows are not claimed as newly verified here. No new endpoints or permissions were added.

The temporary verification copy is removed after completion. Before restarting an application built in the normal backend directory, use a clean build (`mvn clean test` under JDK 25) to avoid retaining compiled classes at the previous package path. No existing running app/build process was stopped for this move.
