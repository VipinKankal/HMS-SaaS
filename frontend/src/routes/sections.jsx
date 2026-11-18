import Box from '@mui/material/Box';
import { lazy, Suspense } from 'react';
import { AuthLayout } from 'src/layouts/auth';
import { varAlpha } from 'minimal-shared/utils';
import { Iconify } from 'src/components/iconify';
import { DashboardLayout } from 'src/layouts/dashboard';
import { SuperAdminLayout } from 'src/roles/super-admin';
import { HospitalOwnerLayout } from 'src/roles/hospital-owner';
import RadiologyStudyQc from 'src/roles/radiology/pages/StudyQc';
import { receptionistRoutes } from 'src/roles/receptionist/routes';
import LaboratorySamples from 'src/roles/laboratory/pages/Samples';
import RadiologyRequests from 'src/roles/radiology/pages/Requests';
import LaboratoryWorklist from 'src/roles/laboratory/pages/Worklist';
import RadiologyDashboard from 'src/roles/radiology/pages/Dashboard';
import { Outlet, useParams, useSearchParams } from 'react-router-dom';
import { hospitalAdminRoutes } from 'src/roles/hospital-admin/routes';
import { RadiologyLayout } from 'src/roles/radiology/RadiologyLayout';
import { OwnerSetupPasswordPage } from 'src/pages/owner-setup-password';
import { HospitalLogoutControl } from 'src/components/HospitalLogoutDialog';
import { HospitalRoleGuard } from 'src/components/HospitalRoleGuard';
import { AdminSetupPasswordPage } from 'src/pages/admin-setup-password';
import DoctorDashboard from 'src/roles/doctor/pages/dashboard/Dashboard';
import { LaboratoryLayout } from 'src/roles/laboratory/LaboratoryLayout';
import RadiologyImageUpload from 'src/roles/radiology/pages/ImageUpload';
import DoctorHistory from 'src/roles/doctor/pages/history/PatientHistory';
import DoctorPatients from 'src/roles/doctor/pages/my-patients/MyPatients';
import DoctorTemplates from 'src/roles/doctor/pages/templates/MyTemplates';
import LaboratoryResultEntry from 'src/roles/laboratory/pages/ResultEntry';
import RadiologyNotifications from 'src/roles/radiology/pages/Notifications';
import { ReceptionistLayout } from 'src/roles/receptionist/ReceptionistLayout';
import LaboratoryNotifications from 'src/roles/laboratory/pages/Notifications';
import LaboratoryReportsHistory from 'src/roles/laboratory/pages/ReportsHistory';
import DoctorAppointments from 'src/roles/doctor/pages/appointments/Appointments';
import DoctorLabRadiology from 'src/roles/doctor/pages/lab-radiology/LabRadiology';
import DoctorProfileSettings from 'src/roles/doctor/pages/profile/ProfileSettings';
import { HospitalAdminLayout } from 'src/roles/hospital-admin/HospitalAdminLayout';
import LaboratoryProfileSettings from 'src/roles/laboratory/pages/ProfileSettings';
import RadiologyCompletedStudies from 'src/roles/radiology/pages/CompletedStudies';
import { AddOnPlansPage } from 'src/roles/super-admin/pages/addons/AddOnPlansPage';
import { DoctorPortalProvider } from 'src/roles/doctor/context/DoctorPortalContext';
import { HospitalsPage } from 'src/roles/super-admin/pages/hospitals/HospitalsPage';
import { EmailOutboxPage } from 'src/roles/super-admin/pages/emails/EmailOutboxPage';
import LinearProgress, { linearProgressClasses } from '@mui/material/LinearProgress';
import DoctorConsultations from 'src/roles/doctor/pages/consultations/Consultations';
import { SuperAdminLoginPage } from 'src/roles/super-admin/pages/SuperAdminLoginPage';
import { BranchSetupPage } from 'src/roles/super-admin/pages/branches/BranchSetupPage';
import { HospitalLoginPage } from 'src/roles/hospital-admin/pages/login/HospitalLoginPage';
import { HospitalForgotPasswordPage } from 'src/roles/hospital-admin/pages/login/HospitalForgotPasswordPage';
const StaffPasswordSetupPage = lazy(() => import('src/roles/hospital-admin/pages/staff/StaffPasswordSetupPage'));
const StaffForgotPasswordPage = lazy(() => import('src/roles/hospital-admin/pages/staff/ForgotPasswordPage'));
const StaffResetPasswordPage = lazy(() => import('src/roles/hospital-admin/pages/staff/ResetPasswordPage'));
function InvitationAcceptanceRouter() {
  const [search] = useSearchParams();
  return search.get('type') === 'staff'
    ? <Suspense fallback={renderFallback()}><StaffPasswordSetupPage /></Suspense>
    : <OwnerInvitationAcceptancePage />;
}
import { CreateAddOnPlanPage } from 'src/roles/super-admin/pages/addons/CreateAddOnPlanPage';
import { CreateHospitalPage } from 'src/roles/super-admin/pages/hospitals/CreateHospitalPage';
import { SystemHealthPage } from 'src/roles/super-admin/pages/system-health/SystemHealthPage';
import { BranchOnboardingPage } from 'src/roles/super-admin/pages/branches/BranchOnboardingPage';
import { HospitalUrlPage } from 'src/roles/super-admin/pages/hospitals/hospital-url/HospitalUrlPage';
import { PlanFormPage } from 'src/roles/super-admin/pages/subscription-plans/plan-form/PlanFormPage';
import { MyOrganizationPage } from 'src/roles/hospital-owner/pages/my-organization/MyOrganizationPage';
import { SiteVisitsPage } from 'src/roles/super-admin/pages/branch-requests/site-visits/SiteVisitsPage';
import { AddOnFormPage } from 'src/roles/super-admin/pages/subscription-plans/addon-form/AddOnFormPage';
import { SuperAdminDashboardPage } from 'src/roles/super-admin/pages/dashboard/SuperAdminDashboardPage';
import { SuperAdminForgotPasswordPage } from 'src/roles/super-admin/pages/SuperAdminForgotPasswordPage';
import OnboardingAdminInvitationPage from 'src/roles/hospital-admin/pages/OnboardingAdminInvitationPage';
import { CreateNewBranchPage } from 'src/roles/hospital-owner/pages/create-new-branch/CreateNewBranchPage';
import { MyProfileSecurityPage } from 'src/roles/super-admin/pages/profile-security/MyProfileSecurityPage';
import { BranchDetailsPage } from 'src/roles/super-admin/pages/hospitals/branch-details/BranchDetailsPage';
import { NotificationsCenterPage } from 'src/roles/super-admin/pages/notifications/NotificationsCenterPage';
import { BranchTimelinePage } from 'src/roles/super-admin/pages/branches/branch-timeline/BranchTimelinePage';
import { HospitalTimelinesPage } from 'src/roles/super-admin/pages/hospitals/timelines/HospitalTimelinesPage';
import { OwnerBranchDetailsPage } from 'src/roles/hospital-owner/pages/branch-details/OwnerBranchDetailsPage';
import { UpgradePlanPage } from 'src/roles/super-admin/pages/subscription-plans/upgrade-plan/UpgradePlanPage';
import { HospitalRecordPage } from 'src/roles/super-admin/pages/hospitals/hospital-record/HospitalRecordPage';
import { HospitalOwnerDashboardPage } from 'src/roles/hospital-owner/pages/dashboard/HospitalOwnerDashboardPage';
import { HospitalOwnerWorkspacePage } from 'src/roles/hospital-owner/pages/workspace/HospitalOwnerWorkspacePage';
import { ManageAddOnsPage } from 'src/roles/super-admin/pages/subscription-plans/manage-addons/ManageAddOnsPage';
import { ActivatePlanPage } from 'src/roles/super-admin/pages/subscription-plans/activate-plan/ActivatePlanPage';
import { BranchRequestsPage } from 'src/roles/super-admin/pages/branch-requests/branch-requests/BranchRequestsPage';
import { SiteInspectionPage } from 'src/roles/super-admin/pages/branch-requests/site-inspection/SiteInspectionPage';
import { CreateStandardPlan } from 'src/roles/super-admin/pages/subscription-plans/standard-plans/CreateStandardPlan';
import { DowngradePlanPage } from 'src/roles/super-admin/pages/subscription-plans/downgrade-plan/DowngradePlanPage';
import { OwnerInvitationEmailPreviewPage } from 'src/roles/super-admin/pages/branches/OwnerInvitationEmailPreviewPage';
import { PlanComparisonPage } from 'src/roles/super-admin/pages/subscription-plans/plan-comparison/PlanComparisonPage';
import { HospitalRegistrationSuccessPage } from 'src/roles/super-admin/pages/hospitals/HospitalRegistrationSuccessPage';
import { OwnerInvitationAcceptancePage } from 'src/roles/hospital-owner/pages/invitation/OwnerInvitationAcceptancePage';
import { ApprovedBranchesPage } from 'src/roles/super-admin/pages/branch-requests/approved-branches/ApprovedBranchesPage';
import { HospitalRegistrationEmailPreviewPage } from 'src/roles/super-admin/pages/hospitals/HospitalRegistrationEmailPreviewPage';
import { PlanRecommendationsPage } from 'src/roles/super-admin/pages/branch-requests/plan-recommendations/PlanRecommendationsPage';
import { SubscriptionDetailsPage } from 'src/roles/super-admin/pages/subscription-plans/subscription-details/SubscriptionDetailsPage';
import { BranchRequestDetailsPage } from 'src/roles/super-admin/pages/branch-requests/branch-request-details/BranchRequestDetailsPage';
import { CreateAddOnPlan } from 'src/roles/super-admin/pages/subscription-plans/addon-plans/CreateAdd-onPlan';
import { ExpiredSubscriptionsPage } from 'src/roles/super-admin/pages/subscription-plans/expired-subscriptions/ExpiredSubscriptionsPage';
import { CustomerSubscriptions } from 'src/roles/super-admin/pages/subscription-plans/customer-subscriptions/CustomerSubscriptions';

function HospitalRecordRoute() {
  const { hospitalId } = useParams();

  return <HospitalRecordPage hospitalId={hospitalId} />;
}

const DashboardPage = lazy(() => import('src/pages/dashboard'));
const BlogPage = lazy(() => import('src/pages/blog'));
const UserPage = lazy(() => import('src/pages/user'));
const ProductsPage = lazy(() => import('src/pages/products'));
const Page404 = lazy(() => import('src/pages/page-not-found'));
const SubscriptionsPage = lazy(() =>
  import('src/roles/hospital-owner/pages/subscriptions/SubscriptionsPage').then((module) => ({
    default: module.SubscriptionsPage,
  }))
);
const HospitalAdminsPage = lazy(() =>
  import('src/roles/hospital-owner/pages/hospital-admins/HospitalAdminsPage').then((module) => ({
    default: module.HospitalAdminsPage,
  }))
);
const renderFallback = () => (
  <Box
    sx={{
      display: 'flex',
      flex: '1 1 auto',
      alignItems: 'center',
      justifyContent: 'center',
    }}
  >
    <LinearProgress
      sx={{
        width: 1,
        maxWidth: 320,
        bgcolor: (theme) => varAlpha(theme.vars.palette.text.primaryChannel, 0.16),
        [`& .${linearProgressClasses.bar}`]: { bgcolor: 'text.primary' },
      }}
    />
  </Box>
);
const doctorNavData = [
  { title: 'Dashboard', path: '/doctor/dashboard', icon: <Iconify icon="solar:widget-5-bold-duotone" /> },
  { title: 'Appointments', path: '/doctor/appointments', icon: <Iconify icon="solar:calendar-bold-duotone" /> },
  { title: 'My Patients', path: '/doctor/patients', icon: <Iconify icon="solar:users-group-rounded-bold-duotone" /> },
  { title: 'Clinical Consultations', path: '/doctor/consultations', icon: <Iconify icon="solar:stethoscope-bold-duotone" /> },
  { title: 'Lab & Radiology', path: '/doctor/lab-radiology', icon: <Iconify icon="solar:test-tube-bold-duotone" /> },
  { title: 'My Templates', path: '/doctor/templates', icon: <Iconify icon="solar:document-text-bold-duotone" /> },
  { title: 'Patient History', path: '/doctor/history', icon: <Iconify icon="solar:clipboard-list-bold-duotone" /> },
  { title: 'Profile & Settings', path: '/doctor/profile', icon: <Iconify icon="solar:settings-bold-duotone" /> },
];
const ownerPortalPages = [
  [
    'branches',
    lazy(() =>
      import('src/roles/hospital-owner/pages/branches/BranchesPage').then((m) => ({
        default: m.BranchesPage,
      }))
    ),
  ],
  [
    'doctor-fees',
    lazy(() =>
      import('src/roles/hospital-owner/pages/doctor-fees/DoctorFeesPage').then((m) => ({
        default: m.DoctorFeesPage,
      }))
    ),
  ],
  [
    'laboratory-pricing',
    lazy(() =>
      import('src/roles/hospital-owner/pages/laboratory-pricing/LaboratoryPricingPage').then(
        (m) => ({ default: m.LaboratoryPricingPage })
      )
    ),
  ],
  [
    'radiology-pricing',
    lazy(() =>
      import('src/roles/hospital-owner/pages/radiology-pricing/RadiologyPricingPage').then((m) => ({
        default: m.RadiologyPricingPage,
      }))
    ),
  ],
  [
    'bed-ipd-pricing',
    lazy(() =>
      import('src/roles/hospital-owner/pages/bed-ipd-pricing/BedIpdPricingPage').then((m) => ({
        default: m.BedIpdPricingPage,
      }))
    ),
  ],
  [
    'package-pricing',
    lazy(() =>
      import('src/roles/hospital-owner/pages/package-pricing/PackagePricingPage').then((m) => ({
        default: m.PackagePricingPage,
      }))
    ),
  ],
  [
    'reports',
    lazy(() =>
      import('src/roles/hospital-owner/pages/reports/ReportsPage').then((m) => ({
        default: m.ReportsPage,
      }))
    ),
  ],
  [
    'alerts',
    lazy(() =>
      import('src/roles/hospital-owner/pages/notifications/NotificationsPage').then((m) => ({
        default: m.NotificationsPage,
      }))
    ),
  ],
  [
    'operations',
    lazy(() => import('src/roles/hospital-owner/pages/operations/OperationsMonitoringPage').then((m) => ({ default: m.OperationsMonitoringPage }))),
  ],
  [
    'doctor-monitoring',
    lazy(() => import('src/roles/hospital-owner/pages/doctor-monitoring/DoctorMonitoringPage').then((m) => ({ default: m.DoctorMonitoringPage }))),
  ],
  ['staff-overview', lazy(() => import('src/roles/hospital-owner/pages/staff-overview/StaffOverviewPage').then((m) => ({ default: m.StaffOverviewPage })))],
  ['profile-security', lazy(() => import('src/roles/hospital-owner/pages/profile-security/OwnerProfileSecurityPage').then((m) => ({ default: m.OwnerProfileSecurityPage })))],
];
const routesSection = [
  {
    path: 'receptionist',
    element: <ReceptionistLayout />,
    children: receptionistRoutes,
  },
  {
    path: 'laboratory',
    element: <LaboratoryLayout />,
    children: [
      { index: true, element: <LaboratoryWorklist /> },
      { path: 'worklist', element: <LaboratoryWorklist /> },
      { path: 'samples', element: <LaboratorySamples /> },
      { path: 'result-entry', element: <LaboratoryResultEntry /> },
      { path: 'reports-history', element: <LaboratoryReportsHistory /> },
      { path: 'notifications', element: <LaboratoryNotifications /> },
      { path: 'profile-settings', element: <LaboratoryProfileSettings /> },
    ],
  },
  {
    path: 'radiology',
    element: <RadiologyLayout />,
    children: [
      { index: true, element: <RadiologyDashboard /> },
      { path: 'dashboard', element: <RadiologyDashboard /> },
      { path: 'requests', element: <RadiologyRequests /> },
      { path: 'image-upload', element: <RadiologyImageUpload /> },
      { path: 'study-qc', element: <RadiologyStudyQc /> },
      { path: 'completed-studies', element: <RadiologyCompletedStudies /> },
      { path: 'notifications', element: <RadiologyNotifications /> },
    ],
  },
  { path: 'hospital-admin', element: <HospitalAdminLayout />, children: hospitalAdminRoutes },
  { path: 'staff/password-setup', element: <AuthLayout><Suspense fallback={renderFallback()}><StaffPasswordSetupPage /></Suspense></AuthLayout> },
  { path: 'staff/forgot-password', element: <AuthLayout><Suspense fallback={renderFallback()}><StaffForgotPasswordPage /></Suspense></AuthLayout> },
  { path: 'staff/reset-password', element: <AuthLayout><Suspense fallback={renderFallback()}><StaffResetPasswordPage /></Suspense></AuthLayout> },
  ...ownerPortalPages.map(([path, Page]) => ({
    path: 'hospital-owner/' + path,
    element: (
      <HospitalOwnerLayout>
        <Suspense fallback={renderFallback()}>
          <Page />
        </Suspense>
      </HospitalOwnerLayout>
    ),
  })),
  {
    path: 'hospital/login',
    element: (
      <AuthLayout>
        <HospitalLoginPage />
      </AuthLayout>
    ),
  },
  {
    path: 'login',
    element: (
      <AuthLayout>
        <HospitalLoginPage />
      </AuthLayout>
    ),
  },
  {
    path: 'forgot-password',
    element: (
      <AuthLayout>
        <HospitalForgotPasswordPage />
      </AuthLayout>
    ),
  },
  {
    path: 'hospital-owner/subscriptions',
    element: (
      <HospitalOwnerLayout>
        <Suspense fallback={renderFallback()}>
          <SubscriptionsPage />
        </Suspense>
      </HospitalOwnerLayout>
    ),
  },
  {
    path: 'hospital-owner/admins',
    element: (
      <HospitalOwnerLayout>
        <Suspense fallback={renderFallback()}>
          <HospitalAdminsPage />
        </Suspense>
      </HospitalOwnerLayout>
    ),
  },
  {
    path: 'hospital-owner/create-branch',
    element: (
      <HospitalOwnerLayout>
        <CreateNewBranchPage />
      </HospitalOwnerLayout>
    ),
  },
  {
    path: 'hospital-owner/organization/branches/:branchId',
    element: (
      <HospitalOwnerLayout>
        <OwnerBranchDetailsPage />
      </HospitalOwnerLayout>
    ),
  },
  {
    path: 'hospital-owner/organization',
    element: (
      <HospitalOwnerLayout>
        <MyOrganizationPage />
      </HospitalOwnerLayout>
    ),
  },
  {
    path: 'hospital-owner',
    element: (
      <HospitalOwnerLayout>
        <HospitalOwnerDashboardPage />
      </HospitalOwnerLayout>
    ),
  },
  {
    path: 'hospital-owner/:module',
    element: (
      <HospitalOwnerLayout>
        <HospitalOwnerWorkspacePage />
      </HospitalOwnerLayout>
    ),
  },
  {
    path: 'demo-owner-setup',
    element: <OwnerInvitationAcceptancePage />,
  },
  {
    path: 'accept-invitation',
    element: <InvitationAcceptanceRouter />,
  },
  {
    path: 'demo-admin-setup',
    element: <OnboardingAdminInvitationPage />,
  },
  {
    path: 'owner/setup-password',
    element: (
      <AuthLayout>
        <OwnerSetupPasswordPage />
      </AuthLayout>
    ),
  },
  {
    path: 'admin/setup-password',
    element: (
      <AuthLayout>
        <AdminSetupPasswordPage />
      </AuthLayout>
    ),
  },
  {
    path: 'super-admin/login',
    element: (
      <AuthLayout>
        <SuperAdminLoginPage />
      </AuthLayout>
    ),
  },
  {
    path: 'super-admin/forgot-password',
    element: (
      <AuthLayout>
        <SuperAdminForgotPasswordPage />
      </AuthLayout>
    ),
  },
  {
    path: 'super-admin',
    element: (
      <SuperAdminLayout>
        <SuperAdminDashboardPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/hospitals',
    element: (
      <SuperAdminLayout>
        <HospitalsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/hospitals/create',
    element: (
      <SuperAdminLayout>
        <CreateHospitalPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/hospitals/:hospitalId/registration-success',
    element: <HospitalRegistrationSuccessPage />,
  },
  {
    path: 'super-admin/hospitals/:hospitalId/registration-email',
    element: <HospitalRegistrationEmailPreviewPage />,
  },
  {
    path: 'super-admin/hospitals/:hospitalId/owner-invitation-email',
    element: <OwnerInvitationEmailPreviewPage />,
  },
  {
    path: 'super-admin/hospitals/:hospitalId/edit',
    element: (
      <SuperAdminLayout>
        <CreateHospitalPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/hospitals/:hospitalId/url',
    element: (
      <SuperAdminLayout>
        <HospitalUrlPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/hospitals/:hospitalId/timelines',
    element: (
      <SuperAdminLayout>
        <HospitalTimelinesPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/branches/:branchId/timeline',
    element: (
      <SuperAdminLayout>
        <BranchTimelinePage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/emails',
    element: (
      <SuperAdminLayout>
        <EmailOutboxPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/hospitals/:hospitalId/branches/:branchId',
    element: (
      <SuperAdminLayout>
        <BranchDetailsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/hospitals/:hospitalId',
    element: (
      <SuperAdminLayout>
        <HospitalRecordRoute />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/branch-setup',
    element: (
      <SuperAdminLayout>
        <BranchSetupPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/branch-setup/:branchId',
    element: (
      <SuperAdminLayout>
        <BranchOnboardingPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/branch-setup/register',
    element: (
      <SuperAdminLayout>
        <BranchOnboardingPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans',
    element: (
      <SuperAdminLayout>
        <CustomerSubscriptions />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/standard',
    element: (
      <SuperAdminLayout>
        <CreateStandardPlan />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/create',
    element: (
      <SuperAdminLayout>
        <PlanFormPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/standard/create',
    element: (
      <SuperAdminLayout>
        <PlanFormPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/standard/edit/:planId',
    element: (
      <SuperAdminLayout>
        <PlanFormPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/add-on-plans',
    element: (
      <SuperAdminLayout>
        <AddOnPlansPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/add-on-plans/create',
    element: (
      <SuperAdminLayout>
        <CreateAddOnPlanPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/add-ons',
    element: (
      <SuperAdminLayout>
        <CreateAddOnPlan />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/add-ons/create',
    element: (
      <SuperAdminLayout>
        <AddOnFormPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/add-ons/edit/:planId',
    element: (
      <SuperAdminLayout>
        <AddOnFormPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/customer-subscriptions',
    element: (
      <SuperAdminLayout>
        <CustomerSubscriptions />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/expired',
    element: (
      <SuperAdminLayout>
        <ExpiredSubscriptionsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/customers/:subscriptionId',
    element: (
      <SuperAdminLayout>
        <SubscriptionDetailsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/customers/:subscriptionId/upgrade',
    element: (
      <SuperAdminLayout>
        <UpgradePlanPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/customers/:subscriptionId/downgrade',
    element: (
      <SuperAdminLayout>
        <DowngradePlanPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/customers/:subscriptionId/addons',
    element: (
      <SuperAdminLayout>
        <ManageAddOnsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/expired/:subscriptionId/activate',
    element: (
      <SuperAdminLayout>
        <ActivatePlanPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plans/compare',
    element: (
      <SuperAdminLayout>
        <PlanComparisonPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/branch-requests',
    element: (
      <SuperAdminLayout>
        <BranchRequestsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/notifications',
    element: (
      <SuperAdminLayout>
        <NotificationsCenterPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/system-health',
    element: (
      <SuperAdminLayout>
        <SystemHealthPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/profile-security',
    element: (
      <SuperAdminLayout>
        <MyProfileSecurityPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/branch-requests/:requestId',
    element: (
      <SuperAdminLayout>
        <BranchRequestDetailsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/site-visits',
    element: (
      <SuperAdminLayout>
        <SiteVisitsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/site-visits/:visitId/inspection',
    element: (
      <SuperAdminLayout>
        <SiteInspectionPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/plan-recommendations',
    element: (
      <SuperAdminLayout>
        <PlanRecommendationsPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'super-admin/approved-branches',
    element: (
      <SuperAdminLayout>
        <ApprovedBranchesPage />
      </SuperAdminLayout>
    ),
  },
  {
    path: 'doctor',
    element: (
      <HospitalRoleGuard role="DOCTOR"><DoctorPortalProvider>
        <DashboardLayout navData={doctorNavData} hideWorkspaces accountControl={<HospitalLogoutControl role="DOCTOR" />}>
          <Suspense fallback={renderFallback()}>
            <Outlet />
          </Suspense>
        </DashboardLayout>
      </DoctorPortalProvider></HospitalRoleGuard>
    ),
    children: [
      { index: true, element: <DoctorDashboard /> },
      { path: 'dashboard', element: <DoctorDashboard /> },
      { path: 'appointments', element: <DoctorAppointments /> },
      { path: 'patients', element: <DoctorPatients /> },
      { path: 'consultations', element: <DoctorConsultations /> },
      { path: 'lab-radiology', element: <DoctorLabRadiology /> },
      { path: 'templates', element: <DoctorTemplates /> },
      { path: 'history', element: <DoctorHistory /> },
      { path: 'profile', element: <DoctorProfileSettings /> },
    ],
  },
  {
    element: (
      <DashboardLayout>
        <Suspense fallback={renderFallback()}>
          <Outlet />
        </Suspense>
      </DashboardLayout>
    ),
    children: [
      { index: true, element: <DashboardPage /> },
      { path: 'user', element: <UserPage /> },
      { path: 'products', element: <ProductsPage /> },
      { path: 'blog', element: <BlogPage /> },
    ],
  },
  {
    path: '404',
    element: <Page404 />,
  },
  { path: '*', element: <Page404 /> },
];
export { Page404, BlogPage, UserPage, ProductsPage, DashboardPage, routesSection };
