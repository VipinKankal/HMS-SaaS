# HMS SaaS Phase 00 Super Admin Contract Matrix

Status: `PARTIAL` — static frontend caller and backend controller pairing is
recorded. DTO-field, permission, persistence and browser proof remain pending.

Reviewed: 2026-11-11

## Matrix

| Screen/workflow | Frontend caller | Backend contract family | UI/API status | Evidence still required |
| --- | --- | --- | --- | --- |
| Hospitals list and delete | `HospitalsPage.jsx` | `/api/v1/organizations` via `OrganizationController` | Paired statically | Delete confirmation payload, 403/409 handling, refresh and persistence |
| Hospital create/edit | `CreateHospitalPage.jsx` | `/api/v1/organizations` via `OrganizationController` | Paired statically | Request DTO fields, idempotency, duplicate handling and reload |
| Hospital details | `HospitalDetailsPage.jsx`, `HospitalRecordPage.jsx` | organizations, branches, owner onboarding management and invitations | Paired statically | Aggregation scope, null response handling and tenant-safe data |
| Branch setup | `BranchSetupPage.jsx`, `BranchOnboardingPage.jsx` | `/api/v1/branches`, `/api/v1/super-admin/onboarding` | Paired statically | Branch authorization, setup state transitions and failed-save behavior |
| Branch request details | `BranchRequestDetailsPage.jsx` | `/api/v1/super-admin/onboarding/{id}` | Paired statically | Action enum, reason/plan payloads, state-machine errors and refresh |
| Site inspection | `SiteInspectionPage.jsx` | `/api/v1/super-admin/onboarding/{id}/complete-visit` | Paired statically | Permission, idempotency and inspection persistence |
| Standard plans | `SubscriptionWorkflow.jsx`, `CreateSubscriptionPlanPage.jsx` | `/api/v1/plans` via `PlanController` | Paired statically | DTO validation, duplicate submit, edit/delete confirmation |
| Add-on plans | `SubscriptionWorkflow.jsx`, `AddOnPlansPage.jsx`, `CreateAddOnPlanPage.jsx` | `/api/v1/add-ons` via `AddOnController` | Paired statically | DTO validation, status transitions and refresh |
| Features | `SubscriptionWorkflow.jsx` | `/api/v1/features` via `FeatureController` | Paired statically | Feature payload and plan entitlement association |
| Customer subscriptions | `SubscriptionWorkflow.jsx`, `SubscriptionPreviewPage.jsx` | `/api/v1/subscriptions` via `SubscriptionController` | Paired statically | Activate/cancel/plan/add-on state transitions and persistence |
| Owner invitations | `HospitalRecordPage.jsx` | `/api/v1/invitations` via `HospitalOwnerInvitationController` | Paired statically | Invitation DTO, conflict handling, resend/revoke behavior |
| Platform notifications | `NotificationsCenterPage.jsx` | `/api/v1/notifications` via `NotificationController` | Paired statically | Authoritative unread count, pagination, read/clear persistence |
| Profile and sessions | `MyProfileSecurityPage.jsx` | `/api/v1/me`, `/api/v1/auth`, `/api/v1/super-admin/profile` | Paired statically | Session scope, logout-all, password errors and reload |
| System health | `SystemHealthPage.jsx` | `/actuator/health`, organizations endpoint | Paired statically | Management endpoint exposure and partial-failure UI |

## Confirmed observations

1. Super Admin pages consistently use the shared `apiFetch` transport except
   the public forgot-password request in
   [SuperAdminForgotPasswordPage.jsx](../../frontend/src/roles/super-admin/pages/SuperAdminForgotPasswordPage.jsx).
2. Backend controller families exist for the core organizations, branches,
   plans, add-ons, features, subscriptions, onboarding, invitations,
   notifications and profile routes.
3. Static pairing does not prove that request DTO field names, response unwrap,
   status codes, authorization annotations or database persistence are correct.
4. Hardcoded or inferred status values must be checked against authoritative
   backend response fields before any cleanup is proposed.

## No confirmed implementation change from this matrix

No frontend or backend source was modified. No API endpoint was invented, no
assertion was weakened, and no database or migration command was run.

## Next evidence collection

- Read the relevant frontend request bodies and backend request DTOs side by
  side for each mutation.
- Check controller security annotations and service scope guards.
- Add or run focused tests only for confirmed mismatches.
- Verify success by API reload/persistence; UI-only mock evidence is not enough.

