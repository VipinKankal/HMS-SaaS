# Super Admin backend

Super Admin-owned backend code, including DTOs, entities, repositories, mappers, services, controllers and bootstrap, is grouped here by feature:

```text
superadmin/
├── bootstrap/PlatformBootstrapRunner.java
├── company/
│   ├── controller/
│   ├── dto/
│   ├── entity/Company.java
│   ├── mapper/
│   ├── repository/
│   └── service/
├── features/
│   ├── controller/
│   ├── dto/
│   ├── entity/Feature.java
│   ├── mapper/
│   ├── repository/
│   └── service/
├── hospitals/
│   ├── HospitalProvisioningController.java
│   ├── HospitalProvisioningService.java
│   └── dto/
└── plans/
    ├── controller/
    ├── dto/
    ├── entity/Plan.java, PlanFeature.java
    ├── mapper/
    ├── repository/
    └── service/
```

`hospitals/` contains the existing Super Admin hospital setup orchestration:

- `HospitalProvisioningController.java`: `POST /api/v1/super-admin/hospital-provisioning`.
- `HospitalProvisioningService.java`: coordinates organization, branches, subscriptions and owner invitation, using the existing Super Admin authorization and idempotency checks.
- `dto/`: the existing provisioning request, branch request and response records.

Shared feature code stays in its owning business module:

| Feature | Location relative to `com/hms/` |
| --- | --- |
| Hospital records and directory | `modules/organization/` |
| Branch records and settings | `modules/branch/` |
| Subscription lifecycle and entitlements | `modules/subscription/` |
| Owner invitations | `modules/invitation/` |
| Shared user/account responses and session data | `modules/user/` and `modules/auth/` |
| Super Admin access checks | `security/PlatformAccessService.java` |
| Initial Super Admin role/account provisioning | `roles/superadmin/bootstrap/PlatformBootstrapRunner.java` |

The frontend overview still combines the existing feature APIs; this move adds no dashboard endpoint. Folder placement does not grant permissions.

`Company`, `Plan`, `PlanFeature` and `Feature` are the existing entities with unchanged database mappings. Other modules import these same classes; they do not maintain separate copies. The request record `PlanFeatureEntry` is under `plans/dto/`, not an entity. Existing company, plan, feature and platform-security tests follow the matching `src/test/java/com/hms/roles/superadmin/` packages.
