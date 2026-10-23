# Production backend structure report

## Final placement model

`com.hms` is organized by business ownership first and technical layer second:

```text
com.hms/
├── config/       infrastructure configuration
├── common/       shared technical support
├── security/     authentication, RBAC and tenant scope
├── jobs/task/    scheduled cross-module jobs
├── modules/      reusable business capabilities
└── roles/        role-only aggregation and platform-only features
```

`modules/<feature>/` uses the folders that the feature needs: `controller/`, `service/`, `entity/`, `repository/`, `mapper/`, `dto/request/`, `dto/response/`, `policy/` and `provider/`. No empty technical folders were added.

`roles/` contains only existing role-specific aggregation. Super Admin owns platform company, plan, feature and provisioning code. Hospital Owner, Hospital Admin and Receptionist own their dashboard/monitoring aggregation only. Shared domain data stays in its module.

## Flat-class cleanup

The following production classes moved from a module root into its layer package. Class names, public APIs, endpoint paths, JSON contracts, entities/tables and migrations did not change.

| Business module | Old root files | New package |
| --- | --- | --- |
| `patient` | `PatientRequest`, `PatientResponse` | `dto.request`, `dto.response` |
| `patientbilling` | `PatientAdjustmentRepository`, `PatientChargeRepository` | `repository` |
| `patientbilling` | `PatientBillItemMapper` | `mapper` |
| `patientbilling` | `PatientBillItemResponse`, `PatientDiscountResponse`, `PatientTaxRecordResponse` | `dto.response` |
| `patientbilling` | `PatientBillStatusTransitionPolicy`, `PatientRefundStatusTransitionPolicy` | `policy` |
| `pricing` | `OwnerPricingController` | `controller` |
| `pricing` | `OwnerPricingService`, `OwnerPricingImpactService` | `service` |
| `pricing` | `ServicePriceVersion`, `ServicePriceVersionRepository` | `entity`, `repository` |
| `radiology` | `RadiologyScheduleRequest` | `dto.request` |
| `ipd`, `laboratory`, `opd`, `radiology`, `saasbilling`, `subscription` | existing status-transition policies | each module's `policy` |
| `report` | ten report providers and `ReportRegistry` | `provider` |

All Java imports and package declarations were updated with the moves.

## Role layout

```text
roles/
├── superadmin/    bootstrap, company, features, hospitals, plans
├── hospitalowner/ dashboard, monitoring
├── hospitaladmin/ dashboard
└── receptionist/  dashboard
```

Each existing role dashboard uses `controller/`, `service/` and `dto/`. Entity, Repository and Mapper classes are not duplicated into role packages.

## Verification

- Clean Java 25 compilation of 1,040 production files and 152 test files: passed after the 37-class cleanup.
- Affected-package regression selection: 36 tests passed with zero failures, errors or skips (`PatientBillServiceTest`, patient-billing policy tests, `OwnerPricingServiceTest`, radiology policy tests and `ReportQueryServiceTest`).
- Role refactor checks already passed: `HospitalAdminStaffManagementIntegrationTests` ran 10 tests with zero failures/errors/skips; `OwnerMonitoringServiceTest` ran 3 tests with zero failures/errors/skips.
- Additional affected-module unit tests should be run after any concurrent working-tree changes; no database schema or migration was changed by this cleanup.

See [backend architecture rules](../backend/ARCHITECTURE.md), [backend tree](../backend/STRUCTURE.md) and [feature lookup map](../PROJECT-MAP.md).
