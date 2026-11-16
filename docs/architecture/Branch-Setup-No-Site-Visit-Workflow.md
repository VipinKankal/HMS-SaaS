# Branch Setup Architecture — Site Visit Required = NO

## Scope

This report records the **requested target flow** for a main or additional branch when Super Admin selects **Site Visit Required = NO**. Site visit scheduling, reports, waiver justification, and waiver confirmation are outside this path.

## Target workflow

```mermaid
flowchart TD
    A[Super Admin completes hospital registration] --> B[Choose Main or Additional Branch]
    B --> C[Enter branch details]
    C --> D[Site Visit Required = NO]
    D --> E[Select subscription plan]
    E --> F[Submit branch registration once]
    F --> G[Registration: SUBMITTED]
    F --> H[Branch setup: SETUP_COMPLETED]
    F --> I[Site visit: NOT_REQUIRED]
    F --> J[Subscription: PENDING]
    F --> K[Queue owner password setup email]
    K --> L[Owner receives email and sets password]
    L --> M[Owner first successful login]
    M --> N[Show Hospital Admin invitation notification]
    N --> O[Owner clicks SHOW]
    O --> P[Hospital Admin invitation form]
    P --> Q[Hospital name prefilled; enter Admin name and email]
    Q --> R[Submit invitation]
    R --> S[Admin email QUEUED then SENT]
    S --> T[Admin opens link and sets password]
    T --> U[Admin first successful login]
    U --> V[Branch operational status: ACTIVE]
    U --> W[Subscription status: ACTIVE]
```

The branch registration submission must be idempotent. The UI must show separate states for registration, branch setup, visit, subscription, owner invitation, and admin invitation; a single “status” must not stand in for all of them.

## Component and data flow

| Stage | UI / API | Persisted outcome |
|---|---|---|
| Registration | `BranchOnboardingPage` → `POST /api/v1/super-admin/branch-registrations` → `BranchRegistrationService` | Organization-linked branch, onboarding record, pending subscription, owner invitation. |
| Branch list | `BranchSetupPage` → branches and onboarding management APIs | Shows submitted request separately from branch setup completion. |
| Owner account | Owner invitation email → token acceptance → owner login | Owner account enabled for its organization. |
| Admin invitation | Owner dashboard notification → Hospital Admins form → owner invitation API | Branch-pinned invitation, email queue/delivery status. |
| Admin activation | Admin invitation acceptance → first successful login | Branch and subscription become active. |

## Required state transitions

| Event | Registration | Branch setup | Site visit | Subscription | Invitation |
|---|---|---|---|---|---|
| One-time branch submit | SUBMITTED | SETUP_COMPLETED | NOT_REQUIRED | PENDING | Owner email QUEUED |
| Owner accepts and logs in | SUBMITTED | SETUP_COMPLETED | NOT_REQUIRED | PENDING | Admin invitation action visible |
| Owner submits admin invitation | SUBMITTED | SETUP_COMPLETED | NOT_REQUIRED | PENDING | Admin email QUEUED → SENT |
| Admin first successful login | SUBMITTED | SETUP_COMPLETED | NOT_REQUIRED | ACTIVE | Admin account active; branch ACTIVE |

`QUEUED` means the email job was accepted. `SENT` should be based on provider acceptance; neither state proves recipient delivery.

## Implementation progress (2026-11-15)

- NO-visit submission now persists `SUBMITTED`, `SETUP_COMPLETED`, `NOT_REQUIRED`, and a `PENDING` subscription configured for first Admin login activation.
- Owner login creates the branch's Admin invitation notification. Opening it goes to the matching Admin form.
- Owner Admin invitation is sent through the branch onboarding endpoint, so its ID and status stay linked to onboarding.
- Approval remains required for visit-required and owner-originated requests.
- The Owner-entered Admin name is now persisted on the onboarding record with the email invitation.
- The PostgreSQL-backed journey test covers NO-visit submission, Owner notification, Admin invitation, account acceptance, and first Admin login activating branch and subscription.
- External email provider delivery is outside this automated journey; the test verifies the invitation event handoff.

## Original implementation differences (before changes)

1. `BranchRegistrationService` persists the branch as `SETUP_PENDING` and onboarding as `PENDING_APPROVAL`. The Branch Setup list currently interprets the latter as **Submitted — Awaiting Approval**. This differs from target `SETUP_COMPLETED` immediately after a successful one-time submission.
2. `BranchOnboarding.isInvitationUnlocked()` requires Super Admin approval and review evidence. The target flow shows the Admin invitation after Owner first login. The authorization rule must be deliberately changed if approval is no longer required for this NO-visit path; hiding the rule only in the UI would cause the API to reject the invitation.
3. `BranchSetupCompletionService` currently cannot transition a branch to `SETUP_COMPLETED`: its invitation-delivery validation step is always pending. A verified completion contract is needed before the target state can be persisted.
4. The Owner Admin form collects Admin name, but `useHospitalOwnerAdmins` sends only email, role, organization, and branch to the generic invitation API. The target requires deciding where the entered Admin name is persisted and then wiring it through the API.
5. The owner dashboard currently links to Hospital Admin Invitations. A notification with a **SHOW** action tied to the newly submitted branch is a separate target requirement.
6. The first Admin login invokes the subscription activation service. The target's branch `ACTIVE` and subscription `ACTIVE` outcomes must be verified together against the persisted login/activation path.

## Source references

- Registration form: `../../frontend/src/roles/super-admin/pages/branches/BranchOnboardingPage.jsx`
- Registration backend: `../../backend/src/main/java/com/hms/roles/superadmin/hospitals/BranchRegistrationService.java`
- Branch list: `../../frontend/src/roles/super-admin/pages/branches/BranchSetupPage.jsx`
- Invitation eligibility: `../../backend/src/main/java/com/hms/modules/onboarding/entity/BranchOnboarding.java`
- Completion gate: `../../backend/src/main/java/com/hms/modules/branch/service/BranchSetupCompletionService.java`
- Owner invitation form and hook: `../../frontend/src/roles/hospital-owner/pages/hospital-admins/HospitalAdminsPage.jsx`, `../../frontend/src/roles/hospital-owner/hooks/useHospitalOwnerAdmins.js`
- First Admin login: `../../backend/src/main/java/com/hms/modules/auth/service/AuthService.java`
