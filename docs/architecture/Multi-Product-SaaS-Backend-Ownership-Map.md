# Multi-Product SaaS V2 — Backend Ownership Map

This document records the approved ownership boundary for the current modular monolith. It is an architecture map only; package movement is intentionally deferred until separate approval.

## Package ownership

| Current package | Canonical owner | Scope |
| --- | --- | --- |
| `modules/auth`, `modules/user`, `modules/staff` | Shared platform foundation + HMS adapter | Identity/authentication is shared; staff onboarding and HMS roles remain HMS product workflows. |
| `modules/organization`, `modules/branch`, `modules/onboarding`, `modules/invitation`, `modules/hospitalurl`, `modules/owneraccount`, `modules/adminsetup` | Platform Core | Organization, tenant, branch provisioning and owner setup. |
| `modules/approval`, `modules/subscription`, `modules/saasbilling`, `modules/pricing` | Platform Core | Approval, plans, subscriptions, billing and product-independent commercial rules. |
| `modules/audit`, `modules/email`, `modules/notification`, `modules/timeline`, `modules/metering` | Shared platform foundation | Cross-cutting platform services and operational records. |
| `modules/patient`, `modules/appointment`, `modules/doctor`, `modules/clinical`, `modules/opd`, `modules/ipd`, `modules/ipdpackage` | HMS Product | Hospital clinical and care-delivery workflows. |
| `modules/laboratory`, `modules/radiology`, `modules/pharmacy`* | HMS Product | HMS diagnostic and medication workflows. |
| `modules/patientbilling`, `modules/report`, `modules/document`, `modules/dicom`, `modules/receptionist` | HMS Product | HMS billing, reporting, records, imaging integration and front-desk workflows. |
| `roles/superadmin` | Platform Portal / Platform Core | Super Admin-only platform operations. |
| `roles/*` other than `superadmin` | HMS Product adapters | Existing role-specific HMS behavior; only the six approved HMS roles are active. |
| `security/tenant`, `security/rbac` | Shared platform foundation | Server-side tenant, scope, role and permission enforcement. |
| `common`, `config`, `jobs` | Infrastructure / shared | Common contracts, configuration and background execution. |
| `modules/breakglass` | Security exception boundary | Explicitly audited emergency access; never a normal product role. |

\* `pharmacy` is listed as a target HMS boundary if present in the active codebase; it is not a future product.

## Ownership rules

1. Platform Core may manage products, organizations, tenants, branches, plans, subscriptions, billing, identity and security, but does not own HMS patient or clinical workflows.
2. HMS owns hospital business data and workflows. Its active roles are exactly `HOSPITAL_OWNER`, `HOSPITAL_ADMIN`, `RECEPTIONIST`, `DOCTOR`, `LABORATORY_STAFF` and `RADIOLOGY_STAFF`.
3. `SUPER_ADMIN` is platform-only and cannot be assigned to an organization or branch.
4. Shared services must receive product and tenant context from the caller; they must not infer cross-product access from a role string alone.
5. SCHOOL, POS, CRM and ERP have no active backend modules, roles, seed data or workflows in this phase.
6. This map does not authorize package movement or database changes.

## Canonical platform capabilities

| Capability | Canonical owner | Product access |
| --- | --- | --- |
| Identity and authentication | `platform/auth` | Shared entry point; product scope is validated server-side. |
| Platform authorization and RBAC | `security/rbac` | Shared enforcement; platform policies are separate from HMS policies. |
| Tenant and organization management | `modules/organization` | Platform only. |
| Branch provisioning and URL mapping | `modules/branch`, `modules/hospitalurl` | Platform administration; HMS consumes assigned scope. |
| Product registry and availability | Platform Core boundary | Platform only; future products remain inactive. |
| Plans, subscriptions and billing | `modules/subscription`, `modules/saasbilling`, `modules/pricing` | Platform-owned commercial state. |
| Notifications and email delivery | `modules/notification`, `modules/email` | Shared service with tenant/product context. |
| Audit, security events and access logs | `modules/audit`, `security` | Shared capture; platform security owns review and retention policy. |
| Platform configuration and integrations | `config`, `modules/*` integration boundaries | Platform-owned configuration; secrets remain environment-managed. |
| Background jobs and metering | `jobs`, `modules/metering` | Shared infrastructure with tenant/product context. |

## Canonical HMS business ownership

| HMS capability | Canonical owner | Primary scope |
| --- | --- | --- |
| Hospital and branch business profile | HMS adapter over organization/branch | Authorized organization and branch context. |
| Patient registration and demographics | `modules/patient` | Organization + branch. |
| Reception and appointments | `modules/receptionist`, `modules/appointment` | Assigned branch and permitted operations. |
| Doctors and consultations | `modules/doctor`, `modules/clinical`, `modules/opd` | Assigned branch + clinical permissions. |
| Admissions, inpatient care and discharge | `modules/ipd`, `modules/ipdpackage` | Authorized hospital branch. |
| Laboratory workflows | `modules/laboratory` | Assigned branch + laboratory permissions. |
| Radiology and imaging | `modules/radiology`, `modules/dicom` | Assigned branch + radiology permissions. |
| Pharmacy and stock | `modules/pharmacy` | Assigned branch + pharmacy permissions. |
| HMS billing and patient charges | `modules/patientbilling` | Authorized organization/branch; commercial platform billing remains separate. |
| HMS reports and records | `modules/report`, `modules/document` | Data scope inherited from the underlying HMS workflow. |

HMS modules must not create platform roles, alter subscription state, or bypass tenant and branch authorization. Platform modules must not embed HMS clinical rules.

## Product context model

The request context carries a server-resolved `productCode` in addition to identity, organization and branch scope.

| Field | Required meaning |
| --- | --- |
| `productCode` | Canonical product boundary: `HMS` is active; `SCHOOL`, `POS`, `CRM` and `ERP` are registered future values only. |
| `organizationId` | Tenant organization resolved from the authenticated identity and request host. |
| `branchId` | Optional platform scope; required for branch-scoped HMS operations. |
| `userId` | Authenticated platform or product identity. |
| `roles` / permissions | Server-resolved assignments; never trusted from a client-supplied value. |

Resolution rules:

1. Platform requests resolve to platform scope and do not silently become HMS requests.
2. Tenant-host requests resolve the organization and active product from server configuration and host mapping.
3. `productCode` must match the endpoint's declared boundary; mismatch is denied by default.
4. A future product code is rejected as inactive until its product activation, roles and workflows are separately approved.
5. Product context is cleared after every request and is never reused across threads.

## Product Registry boundary

Product Registry is a Platform Core capability. It describes products; it does not own their business data or workflows.

| Product code | Registry state | Current implementation |
| --- | --- | --- |
| `HMS` | `ACTIVE` | Hospital, branch and HMS workflows. |
| `SCHOOL` | `REGISTERED_INACTIVE` | No roles, seed data or endpoints activated. |
| `POS` | `REGISTERED_INACTIVE` | No roles, seed data or endpoints activated. |
| `CRM` | `REGISTERED_INACTIVE` | No roles, seed data or endpoints activated. |
| `ERP` | `REGISTERED_INACTIVE` | No roles, seed data or endpoints activated. |

Registry responsibilities are product identity, display metadata, availability state and platform-level feature linkage. Product modules own their own roles, permissions, data model and workflows. Activating a future product requires a separate approved design, migrations, authorization contract and test plan; registration alone never grants access.
