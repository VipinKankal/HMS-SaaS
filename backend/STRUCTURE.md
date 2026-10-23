# Backend structure

The existing base package remains `com.hms`. The application class continues scanning all child packages; no explicit scan boundaries were added.

The production placement rules and role/module ownership guide are in [ARCHITECTURE.md](ARCHITECTURE.md).

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/hms/
    │   │   ├── HmsSaasApplication.java
    │   │   ├── modules/
    │   │   │   ├── appointment/
    │   │   │   ├── audit/
    │   │   │   ├── auth/
    │   │   │   ├── branch/
    │   │   │   ├── breakglass/
    │   │   │   ├── clinical/
    │   │   │   ├── dicom/
    │   │   │   ├── doctor/
    │   │   │   ├── document/
    │   │   │   ├── invitation/
    │   │   │   ├── ipd/
    │   │   │   ├── laboratory/
    │   │   │   ├── master/
    │   │   │   ├── metering/
    │   │   │   ├── notification/
    │   │   │   ├── onboarding/
    │   │   │   ├── opd/
    │   │   │   ├── organization/
    │   │   │   ├── patient/
    │   │   │   ├── patientbilling/
    │   │   │   ├── patientportal/
    │   │   │   ├── pricing/
    │   │   │   ├── radiology/
    │   │   │   ├── receptionist/
    │   │   │   ├── report/
    │   │   │   ├── saasbilling/
    │   │   │   ├── staff/
    │   │   │   ├── subscription/
    │   │   │   ├── user/
    │   │   ├── roles/
    │   │   │   ├── superadmin/
    │   │   │   │   ├── bootstrap/
    │   │   │   │   ├── company/      # controller, dto, entity, mapper, repository, service
    │   │   │   │   ├── features/     # controller, dto, entity, mapper, repository, service
    │   │   │   │   ├── hospitals/    # existing hospital provisioning orchestration
    │   │   │   │   └── plans/        # controller, dto, entity, mapper, repository, service
    │   │   │   ├── hospitalowner/
    │   │   │   │   ├── dashboard/   # controller/, service/ and dto/
    │   │   │   │   └── monitoring/  # controller/, service/ and dto/
    │   │   │   ├── hospitaladmin/
    │   │   │   │   └── dashboard/   # controller/, service/ and dto/
    │   │   │   └── receptionist/
    │   │   │       └── dashboard/   # controller/, service/ and dto/
    │   │   ├── security/           # JWT and shared authorization
    │   │   │   ├── rbac/
    │   │   │   └── tenant/
    │   │   ├── common/             # exceptions, responses, persistence, infrastructure
    │   │   ├── config/
    │   │   ├── bootstrap/
    │   │   └── jobs/
    │   └── resources/             # existing application profiles and db/migration
    └── test/java/com/hms/
        ├── modules/               # tests follow moved business packages
        ├── security/              # shared security, rbac and tenant tests
        ├── config/
        ├── common/
        ├── testing/               # disposable DB helpers and repository mocks
        └── ...                    # existing root/flow integration tests
```

## Finding code

Most existing modules keep useful `controller/`, `service/`, `repository/`, `entity/`, `mapper/`, `policy/`, `provider/` and `dto/request|response/` packages within their owning business module. This preserves technical package groups and package-private access while making each feature discoverable from one directory. Pricing, patient billing, report providers and state-transition policies now follow these same layer folders. Existing small root-level modules such as metering retain their files. No empty role dashboard packages were created.

`roles/` contains role-specific dashboard/monitoring aggregation and the requested Super Admin-owned company, plan/feature catalog, platform bootstrap and hospital-provisioning code. Their controllers, services, DTOs, entities, repositories and mappers are grouped by feature under `roles/superadmin/`. `roles/superadmin/hospitals/` keeps HospitalProvisioningController and HospitalProvisioningService flat, with their three request/response records in `dto/`. Hospital Owner dashboard and monitoring, Hospital Admin dashboard, and Receptionist dashboard each use `controller/`, `service/` and `dto/` subdirectories. They have no role-owned Entity, Repository or Mapper classes; their services aggregate shared business modules. Shared organization, branch, subscription lifecycle and invitation services remain in their business modules. Owner pricing code belongs to pricing; owner subscription code belongs to subscription. Receptionist operational workflows remain one existing business boundary under `modules/receptionist/`; they are not duplicated by role. The existing OwnerDashboardController still exposes its original aggregate organization/subscription/report routes.

JWT classes remain flat in `security/` to avoid an unnecessary extra layer; RBAC and tenant code have distinct subpackages. `common/` retains shared response, validation, exception, persistence and infrastructure code. Shared bootstrap infrastructure and scheduled jobs retain their existing boundaries; the platform-specific PlatformBootstrapRunner is in `roles/superadmin/bootstrap/`. A historical noncompiled security backup is preserved unchanged.

## Module responsibilities

| Module | Responsibility |
| --- | --- |
| `appointment` | Scheduling and appointment lifecycle |
| `audit` | Audit events and scoped history |
| `auth` | Login, tokens and tenant-host resolution |
| `branch` | Branches and branch settings |
| `breakglass` | Emergency access workflows |
| `clinical` | Consultations, diagnoses, prescriptions and clinical records |
| `dicom` | PACS and DICOM integration |
| `doctor` | Doctor profiles, fees and schedules |
| `document` | Document metadata, storage access and access tokens |
| `invitation` | Staff and owner invitation workflows |
| `ipd` | Admissions, wards, rooms, beds and discharges |
| `laboratory` | Laboratory ordering, results and catalog |
| `master` | Shared business catalogs and reference data |
| `metering` | Usage measurement |
| `notification` | Notifications, templates and delivery providers |
| `onboarding` | Existing hospital onboarding workflows |
| `opd` | Outpatient visits and numbering |
| `organization` | Hospitals, organization settings and holidays |
| `patient` | Patients, identifiers and existing family relationships |
| `patientbilling` | Patient charges, bills, payments and refunds |
| `patientportal` | Patient-facing portal and authentication |
| `pricing` | Service price versions and owner pricing catalog/impact APIs |
| `radiology` | Radiology catalog, orders, studies and reports |
| `receptionist` | Reception workflows: admission requests, attendant passes, transfers, advice, worklists, tasks, handover and patient-profile aggregation |
| `report` | Report queries, exports and access tokens |
| `saasbilling` | SaaS invoices and payments; separate from patient billing |
| `staff` | Branch-scoped staff directory, shifts, documents and onboarding checks |
| `subscription` | Entitlements, subscription lifecycle and owner subscription APIs; platform-owned plan/feature catalog lives in `roles/superadmin/` |
| `user` | Users, credentials, password reset, MFA and sessions |

## Contracts and scanning

Entity/table/column names, migrations, endpoint mappings, method security and request/response bodies are unchanged. Component, repository and entity discovery remain below `com.hms`. The subscription feature interceptor's package-prefix map follows the moved laboratory, radiology and IPD controllers. Test repository discovery still scans `com.hms`. Folder placement grants no permissions; hospital administrators retain assigned-branch staff scope.

## Super Admin owned code

Company administration, plans and plan-feature assignments, feature catalog, platform bootstrap and hospital provisioning are grouped under `roles/superadmin/`. Company/plan/feature classes retain their `controller/`, `dto/`, `entity/`, `mapper/`, `repository/` and `service/` groups. Existing tests follow the owning role/module packages. See [the role navigation guide](src/main/java/com/hms/roles/superadmin/README.md) and [move mapping](../report/SUPERADMIN-OWNED-MODULES-REPORT.md). Shared business modules reference the same moved catalog entities/repositories; no duplicate catalog is created.
