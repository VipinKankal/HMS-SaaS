# Multi-Product SaaS Architecture V2

**Status:** Target blueprint / read-only audit baseline  
**Implementation status:** HMS only  
**Architecture style:** Modular monolith  
**Decision:** `SUPER_ADMIN` is a platform-level role and is not an HMS product role.

This document is the approved target boundary for the multi-product platform. It does
not authorize package movement, database changes, Flyway migrations, role seeding,
deployment, GitHub changes, or CI/CD work.

## 1. System boundary

```text
MULTI-PRODUCT SaaS PLATFORM
├── Platform administration
│   └── SUPER_ADMIN portal
├── Shared platform core
│   ├── Identity and authentication
│   ├── Platform authorization
│   ├── Product registry
│   ├── Organization and tenant management
│   ├── Plans, subscriptions, billing and payments
│   ├── Notifications, email, audit and security
│   ├── Platform configuration and integrations
│   └── Support and reporting
└── Product portals
    ├── HMS (current implementation)
    ├── SCHOOL (future)
    ├── POS (future)
    ├── CRM (future)
    └── ERP (future)
```

Each product owns its business workflows, product permissions and product data
boundary. Future products remain inactive until separately designed and approved.

## 2. Role model

### Platform role

| Role | Scope |
| --- | --- |
| `SUPER_ADMIN` | Platform-wide administration across registered products, organizations, tenants, plans, subscriptions, security and configuration |

`SUPER_ADMIN` is not a hospital business user and must not be added to the six-role
HMS product role set.

### HMS product roles

HMS has exactly these approved roles:

| Role | Scope |
| --- | --- |
| `HOSPITAL_OWNER` | Organization and assigned branches |
| `HOSPITAL_ADMIN` | Assigned branch |
| `RECEPTIONIST` | Assigned branch and permitted operations |
| `DOCTOR` | Assigned branch and clinical permissions |
| `LABORATORY_STAFF` | Assigned branch and laboratory permissions |
| `RADIOLOGY_STAFF` | Assigned branch and radiology permissions |

HMS must not introduce `COMPANY_ADMIN`, `ACCOUNTANT`, or any other product role
without a new architecture decision. Staff access requires both role permissions
and an authorized branch context.

## 3. Portal separation

The platform and product portals have separate layouts, navigation and route guards.

- Super Admin navigation contains platform administration only: products,
  organizations, tenants, users, plans, subscriptions, billing, branches, site
  visits, URLs, notifications, email, audit, security, support, reports and settings.
- HMS navigation contains hospital workflows only: hospital/branch, patients,
  appointments, doctors, consultations, admissions, laboratory, radiology,
  pharmacy, billing, inventory and reports.
- A Hospital Owner's patient or clinical navigation must never be added to the
  Super Admin sidebar merely because both portals share a frontend application.

## 4. Backend target layout

The current backend remains a Spring Boot modular monolith. The target logical
boundary is:

```text
backend/src/main/java/com/hms/
├── platform/                 # shared platform capabilities and SUPER_ADMIN APIs
│   ├── identity/
│   ├── authentication/
│   ├── authorization/
│   ├── productregistry/
│   ├── organization/
│   ├── tenant/
│   ├── subscription/
│   ├── plans/
│   ├── billing/
│   ├── notifications/
│   ├── audit/
│   ├── security/
│   ├── integrations/
│   └── settings/
├── products/
│   ├── hms/                  # current product business modules
│   ├── school/               # reserved; inactive
│   ├── pos/                  # reserved; inactive
│   ├── crm/                  # reserved; inactive
│   └── erp/                  # reserved; inactive
├── shared/                   # API contracts, validation, errors and utilities
└── infrastructure/           # persistence, database, storage, jobs and observability
```

This is a target ownership model, not an instruction to move the existing
`com.hms.modules` or `com.hms.roles` packages in place. Existing module boundaries
must be mapped and approved before restructuring.

## 5. Frontend target layout

```text
frontend/src/
├── app/                      # router, providers, layouts and guards
├── platform/                 # auth, session, tenant, product and permissions
├── portals/
│   ├── super-admin/          # independent platform portal
│   └── products/
│       ├── hms/              # six HMS role experiences and workflows
│       ├── school/           # reserved; inactive
│       ├── pos/              # reserved; inactive
│       ├── crm/              # reserved; inactive
│       └── erp/              # reserved; inactive
├── shared/                   # controlled reusable UI and API helpers
└── theme/
```

Shared components are reusable only when they do not leak product navigation,
permissions or tenant data. Sensitive requests require product and tenant context.

## 6. Data and authorization rules

1. Platform records and product records have explicit ownership.
2. Cross-tenant and cross-product access is denied by default.
3. `SUPER_ADMIN` resolves to platform scope; HMS roles resolve to authorized
   organization and branch scope.
4. JWT claims are inputs, not the complete authorization decision. The backend
   validates identity, product, organization, branch, role and permissions.
5. Organization-level and branch-level access policies remain distinct.
6. PostgreSQL, Flyway history and existing schemas are preserved until a separately
   approved migration plan exists.
7. Future product data boundaries may later use shared tables, schemas or separate
   databases; the choice follows ownership, isolation and audit requirements.

## 7. Current implementation mapping

The read-only audit found the following existing foundations:

- Spring Boot modular monolith in `backend/`.
- React/Vite application in `frontend/`.
- Existing separate Super Admin role area and HMS role/workflow areas.
- Hostname-aware tenant routing for hospital portals.
- PostgreSQL with Flyway-managed migrations and `ddl-auto: none`.
- Existing HMS role references for all six approved product roles.

The audit did not authorize a claim that every target package already exists. The
current repository still needs a module-by-module comparison before restructuring.

## 8. Delivery gates

1. Read-only repository, database and dependency audit.
2. Architecture acceptance and module ownership mapping.
3. Backend boundary work, only after approval.
4. Frontend portal boundary work, only after approval.
5. Database and tenant-isolation verification without rewriting history.
6. Security, regression and integration tests.
7. Documentation and architecture acceptance.
8. GitHub and CI/CD work later.
9. Deployment only after separate approval.

## 9. Non-goals for this version

- No active SCHOOL, POS, CRM or ERP workflows.
- No future-product roles or seed data.
- No microservices split.
- No database reset or migration rewrite.
- No deployment or production infrastructure change.

## 10. Detailed repository architecture

The following expanded layout is the target organization for the modular
monolith. It documents ownership and boundaries; it does not authorize moving
existing packages without the approval gates above.

### Backend

```text
backend/
├── src/main/java/com/hms/
│   ├── HmsSaasApplication.java
│   ├── platform/
│   │   ├── dashboard/                 ├── identity/
│   │   ├── authentication/            ├── authorization/
│   │   ├── users/                     ├── roles/
│   │   ├── permissions/               ├── productregistry/
│   │   ├── productmanagement/         ├── organization/
│   │   ├── tenant/                    ├── subscription/
│   │   ├── plans/                     ├── billing/
│   │   ├── payments/                  ├── notifications/
│   │   ├── email/                     ├── audit/
│   │   ├── security/                  ├── urlmanagement/
│   │   ├── integrations/              ├── support/
│   │   ├── reporting/                 └── settings/
│   ├── products/
│   │   ├── hms/
│   │   │   ├── hospital/              ├── branch/
│   │   │   ├── branchrequest/         ├── sitevisit/
│   │   │   ├── patient/               ├── appointment/
│   │   │   ├── doctor/                ├── consultation/
│   │   │   ├── admission/             ├── discharge/
│   │   │   ├── laboratory/            ├── radiology/
│   │   │   ├── pharmacy/              ├── billing/
│   │   │   ├── inventory/             └── reporting/
│   │   ├── school/  # Future          ├── pos/  # Future
│   │   ├── crm/     # Future           └── erp/  # Future
│   ├── shared/
│   │   ├── api/                       ├── dto/
│   │   ├── response/                  ├── exception/
│   │   ├── validation/                ├── mapper/
│   │   ├── enums/                     └── utilities/
│   └── infrastructure/
│       ├── persistence/               ├── database/
│       ├── storage/                   ├── messaging/
│       ├── scheduler/                 ├── observability/
│       └── configuration/
├── src/main/resources/
│   ├── application.yml                ├── application-local.yml
│   ├── application-test.yml           ├── application-prod.yml
│   ├── db/migration/                  ├── templates/
│   └── static/
├── src/test/java/com/hms/
│   ├── platform/                      ├── products/hms/
│   ├── shared/                        └── integration/
├── Dockerfile
├── pom.xml
└── README.md
```

### Frontend

```text
frontend/
├── public/
├── src/
│   ├── app/
│   │   ├── router/                    ├── providers/
│   │   ├── layouts/                   ├── guards/
│   │   ├── configuration/             └── bootstrap/
│   ├── platform/
│   │   ├── authentication/            ├── authorization/
│   │   ├── identity/                  ├── tenant/
│   │   ├── product-registry/          ├── api/
│   │   ├── session/                   └── permissions/
│   ├── portals/
│   │   ├── super-admin/               # platform portal
│   │   │   ├── dashboard/             ├── products/
│   │   │   ├── organizations/         ├── tenants/
│   │   │   ├── users/                 ├── roles/
│   │   │   ├── subscriptions/         ├── plans/
│   │   │   ├── payments/              ├── branches/
│   │   │   ├── site-visits/           ├── urls/
│   │   │   ├── notifications/         ├── emails/
│   │   │   ├── audit/                 ├── security/
│   │   │   ├── support/               ├── reports/
│   │   │   └── settings/
│   │   └── products/
│   │       ├── hms/
│   │       │   ├── hospital-owner/     ├── hospital-admin/
│   │       │   ├── receptionist/      ├── doctor/
│   │       │   ├── laboratory/         ├── radiology/
│   │       │   ├── hospital/           ├── branch/
│   │       │   ├── patients/           ├── appointments/
│   │       │   ├── consultations/      ├── admissions/
│   │       │   ├── pharmacy/           ├── billing/
│   │       │   └── inventory/
│   │       ├── school/  # Future       ├── pos/  # Future
│   │       ├── crm/     # Future       └── erp/  # Future
│   ├── shared/
│   │   ├── components/                ├── forms/
│   │   ├── tables/                    ├── dialogs/
│   │   ├── feedback/                  ├── hooks/
│   │   ├── services/                  ├── utilities/
│   │   ├── constants/                 └── validators/
│   ├── theme/                         ├── assets/
│   ├── styles/                        ├── App.jsx
│   └── main.jsx
├── tests/
├── package.json
├── vite.config.js
└── README.md
```

## 11. Request authorization flow

```text
LOGIN
  |
Authentication
  |
JWT Validation
  |
Identity Lookup
  |
Scope Resolution
  +---------------------+
  |                     |
PLATFORM SCOPE       PRODUCT SCOPE
  |                     |
SUPER_ADMIN          HMS PRODUCT
                        |
                  Role Validation
                        |
                Permission Validation
                        |
                  Tenant Validation
                        |
                Organization / Branch
                        |
                    API Access
```

Platform requests resolve to platform scope. HMS requests must pass product,
role, permission, tenant, organization and branch validation before API access.

## 12. Runtime deployment architecture

```text
Users
  |
HTTPS / Domain
  |
Load Balancer
  |
AWS ECS Fargate
  |
Spring Boot Application
  |
AWS RDS PostgreSQL
  |
Storage / Email / Background Jobs
  |
Monitoring / Backup
```

This is a target runtime topology only; deployment and production infrastructure
remain separate approval gates.

