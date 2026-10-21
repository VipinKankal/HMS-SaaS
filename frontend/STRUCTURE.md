# Frontend structure

Single React/JavaScript Vite application; no workspaces or Electron packages were found.

```text
frontend/
├── public/
├── package.json
├── vite.config.js
├── index.html
└── src/
    ├── api/
    │   ├── appointment.api.js
    │   ├── billing.api.js
    │   ├── branch.api.js
    │   ├── client.js
    │   ├── company.api.js
    │   ├── doctor.api.js
    │   ├── hospitalProvisioning.api.js
    │   ├── invitation.api.js
    │   ├── laboratory.api.js
    │   ├── master.api.js
    │   ├── opd.api.js
    │   ├── organization.api.js
    │   ├── owner.api.js
    │   ├── patient.api.js
    │   ├── plan.api.js
    │   ├── radiology.api.js
    │   ├── receptionist.api.js
    │   ├── staff.api.js
    │   ├── subscription.api.js
    │   └── user.api.js
    ├── app/
    │   └── router.jsx
    ├── auth/
    │   ├── AcceptInvitation.jsx
    │   ├── auth.api.js
    │   ├── ForgotPassword.jsx
    │   ├── guards/
    │   │   └── SuperAdminRoute.jsx
    │   ├── Login.jsx
    │   ├── ResetPassword.jsx
    │   └── session.js
    ├── main.jsx
    ├── roles/
    │   ├── hospital-admin/
    │   │   ├── access/
    │   │   │   ├── AccessControlPage.jsx
    │   │   │   └── RoleManagementPage.jsx
    │   │   ├── audit/
    │   │   │   └── AuditPage.jsx
    │   │   ├── checklist/
    │   │   │   └── ChecklistPage.jsx
    │   │   ├── dashboard/
    │   │   │   └── OverviewPage.jsx
    │   │   ├── departments/
    │   │   │   └── DepartmentsPage.jsx
    │   │   ├── documents/
    │   │   │   └── DocumentsPage.jsx
    │   │   ├── invitations/
    │   │   │   └── InvitationsPage.jsx
    │   │   ├── layouts/
    │   │   │   └── HospitalAdminLayout.jsx
    │   │   ├── onboarding/
    │   │   │   └── OnboardingPage.jsx
    │   │   ├── profile/
    │   │   │   └── ProfileSecurityPage.jsx
    │   │   ├── routes/
    │   │   │   └── HospitalAdminRoute.jsx
    │   │   ├── shifts/
    │   │   │   └── ShiftsPage.jsx
    │   │   └── staff/
    │   │       ├── DirectoryPage.jsx
    │   │       └── StaffProfilePage.jsx
    │   ├── hospital-owner/
    │   │   ├── branches/
    │   │   │   ├── OwnerBranches.jsx
    │   │   │   └── OwnerBranchManagement.jsx
    │   │   ├── dashboard/
    │   │   │   └── OwnerDashboard.jsx
    │   │   ├── layouts/
    │   │   │   └── OwnerLayout.jsx
    │   │   ├── management/
    │   │   │   └── OwnerManagementPages.jsx
    │   │   ├── routes/
    │   │   │   └── OwnerRoute.jsx
    │   │   └── staff/
    │   │       ├── OwnerHospitalAdmins.jsx
    │   │       ├── OwnerStaff.jsx
    │   │       └── OwnerStaffOverview.jsx
    │   ├── receptionist/
    │   │   ├── appointments/
    │   │   │   ├── AppointmentsPage.jsx
    │   │   │   └── SchedulePage.jsx
    │   │   ├── billing/
    │   │   │   └── BillingPage.jsx
    │   │   ├── components/
    │   │   │   └── ReceptionistUi.jsx
    │   │   ├── dashboard/
    │   │   │   └── DashboardPage.jsx
    │   │   ├── ipd/
    │   │   │   └── IpdPage.jsx
    │   │   ├── layouts/
    │   │   │   └── ReceptionistLayout.jsx
    │   │   ├── patients/
    │   │   │   ├── PatientProfilePage.jsx
    │   │   │   ├── PatientsPage.jsx
    │   │   │   └── RegistrationPage.jsx
    │   │   ├── profile/
    │   │   │   └── ProfilePage.jsx
    │   │   ├── queue/
    │   │   │   └── QueuePage.jsx
    │   │   ├── routes/
    │   │   │   └── ReceptionistRoute.jsx
    │   │   ├── tasks/
    │   │   │   └── TasksPage.jsx
    │   │   └── worklist/
    │   │       └── WorklistPage.jsx
    │   ├── staff/
    │   │   └── home/
    │   │       └── StaffHome.jsx
    │   └── super-admin/
    │       ├── alerts/
    │       │   └── Alerts.jsx
    │       ├── analytics/
    │       │   └── Analytics.jsx
    │       ├── auth/
    │       │   └── Login.jsx
    │       ├── backups/
    │       │   └── Backups.jsx
    │       ├── branches/
    │       │   ├── BranchManagementPage.jsx
    │       │   ├── BranchRequests.jsx
    │       │   └── components/
    │       │       ├── BranchActionDialogs.jsx
    │       │       ├── BranchActivityTimeline.jsx
    │       │       ├── BranchCard.jsx
    │       │       ├── BranchDetailsDrawer.jsx
    │       │       ├── BranchFilters.jsx
    │       │       ├── BranchStatusBadge.jsx
    │       │       ├── BranchSummaryCards.jsx
    │       │       └── BranchTabs.jsx
    │       ├── components/
    │       │   ├── Badge.jsx
    │       │   ├── Btn.jsx
    │       │   ├── Empty.jsx
    │       │   ├── Field.jsx
    │       │   ├── Meter.jsx
    │       │   ├── MiniSpark.jsx
    │       │   ├── Modal.jsx
    │       │   ├── PageHead.jsx
    │       │   ├── Panel.jsx
    │       │   ├── Stat.jsx
    │       │   ├── Tabs.jsx
    │       │   └── ui.jsx
    │       ├── config/
    │       │   └── navigation.jsx
    │       ├── context/
    │       │   └── DemoStore.jsx
    │       ├── dashboard/
    │       │   └── Overview.jsx
    │       ├── data/
    │       │   └── demoData.js
    │       ├── hospitals/
    │       │   ├── CreateHospital.jsx
    │       │   ├── HospitalDetails.jsx
    │       │   └── Hospitals.jsx
    │       ├── layouts/
    │       │   ├── Header.jsx
    │       │   ├── Sidebar.jsx
    │       │   └── SuperAdminLayout.jsx
    │       ├── live-data/
    │       │   └── LiveDataPage.jsx
    │       ├── profile/
    │       │   └── Profile.jsx
    │       ├── routes/
    │       │   └── DashboardRouter.jsx
    │       ├── security/
    │       │   └── Security.jsx
    │       ├── settings/
    │       │   └── Settings.jsx
    │       ├── storage/
    │       │   └── Storage.jsx
    │       ├── styles/
    │       │   └── index.css
    │       ├── subscriptions/
    │       │   └── Subscriptions.jsx
    │       ├── SuperAdminFeature.jsx
    │       ├── users-and-invitations/
    │       │   └── UsersAndInvitations.jsx
    │       └── utils/
    │           └── formatters.js
    ├── shared/
    │   ├── components/
    │   │   └── ui.jsx
    │   ├── hooks/
    │   │   ├── useSession.jsx
    │   │   └── useToast.jsx
    │   ├── ui/
    │   │   ├── AccessDenied.jsx
    │   │   ├── Button.jsx
    │   │   ├── Input.jsx
    │   │   ├── NotFound.jsx
    │   │   └── Select.jsx
    │   ├── utils/
    │   │   ├── apiError.js
    │   │   ├── config.js
    │   │   ├── queryClient.js
    │   │   ├── tenantHost.js
    │   │   └── utils.js
    │   └── validation/
    │       └── patient.js
    ├── styles/
    │   └── index.css
    ├── test/
    │   └── setup.js
    └── __tests__/
        ├── auth.test.js
        ├── owner-route.test.jsx
        └── validation.test.js
```

## Finding and placing code

- Role pages and feature components: `src/roles/<role>/<module>/`. Preserve route URLs in `src/app/router.jsx`; folder names do not determine permissions. Role-specific layouts, guards, context and navigation remain beside their roles.
- Cross-role API wrappers: `src/api/<module>.api.js`. The existing shared request client and refresh client remain together in `src/api/client.js`, with the original interceptors. Do not duplicate wrappers for a role.
- Login/password/invitation pages and session storage: `src/auth/`; authentication API: `src/auth/auth.api.js`. Role guards remain in each role's `routes/`; the platform guard is `src/auth/guards/`.
- Shared hooks: `src/shared/hooks/`; shared request/config/query utilities: `src/shared/utils/`; shared validation: `src/shared/validation/`. Existing TanStack Query hooks stay inline with their pages.
- Reusable primitives: `src/shared/ui/`; shared business UI: `src/shared/components/`. No unused placeholder shared layout directory was created.
- Entry point: `src/main.jsx`; global styles: `src/styles/index.css`. Platform-specific styles remain in `roles/super-admin/styles/`.
- Tests retain the established `src/__tests__/` and `src/test/` convention; browser tests stay in `e2e/`.

## Preserved boundaries

`OwnerManagementPages.jsx` remains one existing composed module under `roles/hospital-owner/management/`; it exports subscription, pricing, monitoring, reports, organization, alert and profile pages. Splitting its implementation would add rewrites to a structural change. The existing doctor dashboard URL still renders `roles/staff/home/StaffHome.jsx`; there was no dedicated doctor frontend to move. Historical platform filenames such as `DemoStore.jsx` remain unchanged; its existing real API calls are preserved. Vite's API proxy, environment configuration, Tailwind's recursive src glob and dependency lockfile are unchanged.
