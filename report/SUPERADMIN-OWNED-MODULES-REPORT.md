# Super Admin owned modules

Moved the platform-owned company, plan catalog and feature catalog into `com.hms.roles.superadmin`, including their controllers, DTOs, entities, repositories, mappers, services and existing tests. The existing Super Admin bootstrap runner is now under `roles/superadmin/bootstrap/`. Hospital provisioning remains under `roles/superadmin/hospitals/`.

All other business modules reuse these same classes through updated imports; no copies or new entities were introduced. Endpoint paths, entity names, table/column mappings, JSON fields, validation, authorization and business implementation bodies are unchanged. Subscription lifecycle and entitlement enforcement remain in `modules/subscription/`; hospital records, branches, patient care and billing remain in their owning business modules.

## Moves

| Previous path | Current path |
| --- | --- |
| `backend/src/main/java/com/hms/bootstrap/PlatformBootstrapRunner.java` | `backend/src/main/java/com/hms/roles/superadmin/bootstrap/PlatformBootstrapRunner.java` |
| `backend/src/main/java/com/hms/modules/company/controller/CompanyController.java` | `backend/src/main/java/com/hms/roles/superadmin/company/controller/CompanyController.java` |
| `backend/src/main/java/com/hms/modules/company/dto/request/CompanyRequest.java` | `backend/src/main/java/com/hms/roles/superadmin/company/dto/CompanyRequest.java` |
| `backend/src/main/java/com/hms/modules/company/dto/request/CompanyStatusRequest.java` | `backend/src/main/java/com/hms/roles/superadmin/company/dto/CompanyStatusRequest.java` |
| `backend/src/main/java/com/hms/modules/company/dto/response/CompanyResponse.java` | `backend/src/main/java/com/hms/roles/superadmin/company/dto/CompanyResponse.java` |
| `backend/src/main/java/com/hms/modules/company/entity/Company.java` | `backend/src/main/java/com/hms/roles/superadmin/company/entity/Company.java` |
| `backend/src/main/java/com/hms/modules/company/mapper/CompanyMapper.java` | `backend/src/main/java/com/hms/roles/superadmin/company/mapper/CompanyMapper.java` |
| `backend/src/main/java/com/hms/modules/company/package-info.java` | `backend/src/main/java/com/hms/roles/superadmin/company/package-info.java` |
| `backend/src/main/java/com/hms/modules/company/repository/CompanyRepository.java` | `backend/src/main/java/com/hms/roles/superadmin/company/repository/CompanyRepository.java` |
| `backend/src/main/java/com/hms/modules/company/service/CompanyService.java` | `backend/src/main/java/com/hms/roles/superadmin/company/service/CompanyService.java` |
| `backend/src/main/java/com/hms/modules/subscription/controller/FeatureController.java` | `backend/src/main/java/com/hms/roles/superadmin/features/controller/FeatureController.java` |
| `backend/src/main/java/com/hms/modules/subscription/controller/PlanController.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/controller/PlanController.java` |
| `backend/src/main/java/com/hms/modules/subscription/controller/PlanFeatureController.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/controller/PlanFeatureController.java` |
| `backend/src/main/java/com/hms/modules/subscription/dto/request/FeatureRequest.java` | `backend/src/main/java/com/hms/roles/superadmin/features/dto/FeatureRequest.java` |
| `backend/src/main/java/com/hms/modules/subscription/dto/request/PlanRequest.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/dto/PlanRequest.java` |
| `backend/src/main/java/com/hms/modules/subscription/dto/response/FeatureResponse.java` | `backend/src/main/java/com/hms/roles/superadmin/features/dto/FeatureResponse.java` |
| `backend/src/main/java/com/hms/modules/subscription/dto/response/PlanFeatureResponse.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/dto/PlanFeatureResponse.java` |
| `backend/src/main/java/com/hms/modules/subscription/dto/response/PlanResponse.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/dto/PlanResponse.java` |
| `backend/src/main/java/com/hms/modules/subscription/entity/Feature.java` | `backend/src/main/java/com/hms/roles/superadmin/features/entity/Feature.java` |
| `backend/src/main/java/com/hms/modules/subscription/entity/Plan.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/entity/Plan.java` |
| `backend/src/main/java/com/hms/modules/subscription/entity/PlanFeature.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/entity/PlanFeature.java` |
| `backend/src/main/java/com/hms/modules/subscription/entity/PlanFeatureEntry.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/dto/PlanFeatureEntry.java` |
| `backend/src/main/java/com/hms/modules/subscription/mapper/FeatureMapper.java` | `backend/src/main/java/com/hms/roles/superadmin/features/mapper/FeatureMapper.java` |
| `backend/src/main/java/com/hms/modules/subscription/mapper/PlanFeatureMapper.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/mapper/PlanFeatureMapper.java` |
| `backend/src/main/java/com/hms/modules/subscription/mapper/PlanMapper.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/mapper/PlanMapper.java` |
| `backend/src/main/java/com/hms/modules/subscription/repository/FeatureRepository.java` | `backend/src/main/java/com/hms/roles/superadmin/features/repository/FeatureRepository.java` |
| `backend/src/main/java/com/hms/modules/subscription/repository/PlanFeatureRepository.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/repository/PlanFeatureRepository.java` |
| `backend/src/main/java/com/hms/modules/subscription/repository/PlanRepository.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/repository/PlanRepository.java` |
| `backend/src/main/java/com/hms/modules/subscription/service/FeatureService.java` | `backend/src/main/java/com/hms/roles/superadmin/features/service/FeatureService.java` |
| `backend/src/main/java/com/hms/modules/subscription/service/PlanFeatureService.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/service/PlanFeatureService.java` |
| `backend/src/main/java/com/hms/modules/subscription/service/PlanService.java` | `backend/src/main/java/com/hms/roles/superadmin/plans/service/PlanService.java` |
| `backend/src/test/java/com/hms/modules/company/CompanyControllerWebTest.java` | `backend/src/test/java/com/hms/roles/superadmin/company/CompanyControllerWebTest.java` |
| `backend/src/test/java/com/hms/modules/company/CompanyServiceTest.java` | `backend/src/test/java/com/hms/roles/superadmin/company/CompanyServiceTest.java` |
| `backend/src/test/java/com/hms/modules/subscription/FeatureServiceTest.java` | `backend/src/test/java/com/hms/roles/superadmin/features/FeatureServiceTest.java` |
| `backend/src/test/java/com/hms/modules/subscription/PlanFeatureServiceTest.java` | `backend/src/test/java/com/hms/roles/superadmin/plans/PlanFeatureServiceTest.java` |
| `backend/src/test/java/com/hms/modules/subscription/PlanServiceTest.java` | `backend/src/test/java/com/hms/roles/superadmin/plans/PlanServiceTest.java` |
| `backend/src/test/java/com/hms/modules/subscription/PlatformSecurityTest.java` | `backend/src/test/java/com/hms/roles/superadmin/PlatformSecurityTest.java` |

## Verification

- 37 files moved; 53 Java files updated, including consumers and tests.
- Normalized source comparison found no implementation-body changes.
- **Full backend regression: 830 tests passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS.** The completed run took 5 minutes 9 seconds.
- Compilation and the full suite ran from a separate source/build copy against a newly initialized PostgreSQL database, avoiding interference with normal working-tree builds. No existing database or production data was used.
- Database schema validation and discovery of all 126 JPA repositories passed, including the moved company/plan/feature repositories and their relationships. Context, OpenAPI, tenant/branch isolation, subscription lifecycle and platform-role regression cases passed.
- Source comparison checked all 1,191 Java source/test files after reversing the expected package/import changes: no implementation-body changes. The same entity/table/column names, endpoint paths, HTTP methods and JSON contracts remain.
- No obsolete company, plan/feature class or platform-bootstrap package references remain in executable source/configuration. Existing tests now follow their Super Admin modules.

### Commands and environment

JDK 25 was selected with `JAVA_HOME=C:/Users/vipin/.jdks/loom-ea-25-loom+1-11` and its `bin` prepended to PATH. The successful durable launcher invoked:

```powershell
./.superadmin-owned/check/scripts/Test-Postgres.ps1 -Port 55489 -LogName superadmin-owned-final.log
```

The existing helper initializes a fresh loopback-only PostgreSQL cluster, creates `hms_test`, and runs the following from the isolated backend copy:

```powershell
mvn -o '-Dhms.test.jdbc-url=jdbc:postgresql://127.0.0.1:55489/hms_test' '-Dtest=*' test
```

The helper shuts the disposable database down in `finally`; the launcher recorded exit code 0. Source copies, database data and temporary launcher/audit scripts are removed after verification.

An initial generated package-path formatting error was caught by compilation and corrected before tests. A subsequent run was interrupted without a final result during the earlier continuation; its partial results are not reported as a completed pass. The successful final run above exercises the entire suite with no skipped checks. The interrupted cluster was separately checked with `pg_ctl status` and confirmed not running before cleanup.

### Review and limitations

- Updated the Super Admin navigation README, backend structure guide, project map and earlier reports' follow-up links.
- Whitespace checks pass. Existing local generated OpenAPI changes and unrelated test data were preserved. No dependencies, lockfiles, POM settings, Flyway migrations or `.env` files were changed.
- The frontend was not edited or retested for these backend package moves; no new authenticated browser-flow verification is claimed here.
- The normal backend build output was not cleaned while other development work may be active. Before restarting it, use JDK 25 and a clean build (`mvn clean test`) to remove stale classes at the previous package locations.
