# Backend structure

The existing base package remains `com.hms`. The application class continues scanning all child packages; no explicit scan boundaries were added.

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
    │   │   │   ├── company/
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
    │   │   │   ├── provisioning/
    │   │   │   ├── radiology/
    │   │   │   ├── receptionist/
    │   │   │   ├── report/
    │   │   │   ├── saasbilling/
    │   │   │   ├── staff/
    │   │   │   ├── subscription/
    │   │   │   ├── user/
    │   │   ├── roles/
    │   │   │   ├── hospitalowner/   # dashboard and monitoring aggregation
    │   │   │   └── receptionist/    # existing dashboard aggregation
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

Most existing modules keep useful `controller/`, `service/`, `repository/`, `entity/`, and `dto/request|response/` packages within their owning business module. This preserves technical package groups and package-private access while making each feature discoverable from one directory. The small pricing module has its controller, services, entity and repository flat at `modules/pricing/`, with DTOs under `dto/`. Existing small root-level modules such as metering/provisioning retain their files. No empty role dashboard packages were created.

`roles/` contains only existing dashboard/monitoring aggregation classes and their response types. Owner pricing code belongs to pricing; owner subscription code belongs to subscription. Receptionist operational workflows remain one existing business boundary under `modules/receptionist/`; they are not duplicated by role. The existing OwnerDashboardController still exposes its original aggregate organization/subscription/report routes.

JWT classes remain flat in `security/` to avoid an unnecessary extra layer; RBAC and tenant code have distinct subpackages. `common/` retains shared response, validation, exception, persistence and infrastructure code. Bootstrap and scheduled jobs retain their existing boundaries. A historical noncompiled security backup is preserved unchanged.

## Module responsibilities

| Module | Responsibility |
| --- | --- |
| `appointment` | Scheduling and appointment lifecycle |
| `audit` | Audit events and scoped history |
| `auth` | Login, tokens and tenant-host resolution |
| `branch` | Branches and branch settings |
| `breakglass` | Emergency access workflows |
| `clinical` | Consultations, diagnoses, prescriptions and clinical records |
| `company` | Existing company records (no new role introduced) |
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
| `provisioning` | Hospital provisioning |
| `radiology` | Radiology catalog, orders, studies and reports |
| `receptionist` | Reception workflows: admission requests, attendant passes, transfers, advice, worklists, tasks, handover and patient-profile aggregation |
| `report` | Report queries, exports and access tokens |
| `saasbilling` | SaaS invoices and payments; separate from patient billing |
| `staff` | Branch-scoped staff directory, shifts, documents and onboarding checks |
| `subscription` | Plans, features, entitlements, subscription lifecycle and owner subscription APIs |
| `user` | Users, credentials, password reset, MFA and sessions |

## Contracts and scanning

Entity/table/column names, migrations, endpoint mappings, method security and request/response bodies are unchanged. Component, repository and entity discovery remain below `com.hms`. The subscription feature interceptor's package-prefix map follows the moved laboratory, radiology and IPD controllers. Test repository discovery still scans `com.hms`. Folder placement grants no permissions; hospital administrators retain assigned-branch staff scope.
