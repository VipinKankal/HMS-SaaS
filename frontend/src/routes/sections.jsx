import Box from '@mui/material/Box';
import { lazy, Suspense } from 'react';
import { varAlpha } from 'minimal-shared/utils';
import { Outlet, useParams, useSearchParams } from 'react-router-dom';
import LinearProgress, { linearProgressClasses } from '@mui/material/LinearProgress';

import { Iconify } from '../components/iconify';
import { receptionistRoutes } from '../roles/receptionist/routes';
import { HospitalRoleGuard } from '../components/HospitalRoleGuard';
import { hospitalAdminRoutes } from '../roles/hospital-admin/routes';
<<<<<<< HEAD
import { hospitalOwnerRoutes } from '../roles/hospital-owner/routes';
 
function lazyNamed(load, exportName) {
  return lazy(() => load().then((module) => ({ default: module[exportName] })));
}

const AuthLayout = lazyNamed(() => import('../layouts/auth'), 'AuthLayout');
const DashboardLayout = lazyNamed(() => import('../layouts/dashboard'), 'DashboardLayout');
const SuperAdminLayout = lazyNamed(() => import('../roles/super-admin'), 'SuperAdminLayout');
const RadiologyLayout = lazyNamed(() => import('../roles/radiology/RadiologyLayout'), 'RadiologyLayout');
const LaboratoryLayout = lazyNamed(() => import('../roles/laboratory/LaboratoryLayout'), 'LaboratoryLayout');
const ReceptionistLayout = lazyNamed(() => import('../roles/receptionist/ReceptionistLayout'), 'ReceptionistLayout');
 
const RadiologyStudyQc = lazy(() => import('../roles/radiology/pages/StudyQc'));
const LaboratorySamples = lazy(() => import('../roles/laboratory/pages/Samples'));
const RadiologyRequests = lazy(() => import('../roles/radiology/pages/Requests'));
const LaboratoryWorklist = lazy(() => import('../roles/laboratory/pages/Worklist'));
const RadiologyDashboard = lazy(() => import('../roles/radiology/pages/Dashboard'));
const AdminSetupPasswordPage = lazyNamed(() => import('../pages/admin-setup-password'), 'AdminSetupPasswordPage');
const OwnerSetupPasswordPage = lazyNamed(() => import('../pages/owner-setup-password'), 'OwnerSetupPasswordPage');
const StaffSetupPasswordPage = lazyNamed(() => import('../pages/staff-setup-password'), 'StaffSetupPasswordPage');
const RadiologyImageUpload = lazy(() => import('../roles/radiology/pages/ImageUpload'));
const LaboratoryResultEntry = lazy(() => import('../roles/laboratory/pages/ResultEntry'));
const RadiologyNotifications = lazy(() => import('../roles/radiology/pages/Notifications'));
const LaboratoryNotifications = lazy(() => import('../roles/laboratory/pages/Notifications'));
const LaboratoryReportsHistory = lazy(() => import('../roles/laboratory/pages/ReportsHistory'));
const LaboratoryProfileSettings = lazy(() => import('../roles/laboratory/pages/ProfileSettings'));
const RadiologyCompletedStudies = lazy(() => import('../roles/radiology/pages/CompletedStudies'));
const AddOnPlansPage = lazyNamed(() => import('../roles/super-admin/pages/addons/AddOnPlansPage'), 'AddOnPlansPage');
const HospitalsPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/HospitalsPage'), 'HospitalsPage');
const EmailOutboxPage = lazyNamed(() => import('../roles/super-admin/pages/emails/EmailOutboxPage'), 'EmailOutboxPage');
const SuperAdminLoginPage = lazyNamed(() => import('../roles/super-admin/pages/SuperAdminLoginPage'), 'SuperAdminLoginPage');
const HospitalLoginPage = lazyNamed(() => import('../roles/hospital/login/HospitalLoginPage'), 'HospitalLoginPage');
const HospitalForgotPasswordPage = lazyNamed(() => import('../roles/hospital/login/HospitalForgotPasswordPage'), 'HospitalForgotPasswordPage');
const BranchSetupPage = lazyNamed(() => import('../roles/super-admin/pages/branches/BranchSetupPage'), 'BranchSetupPage');
const CreateAddOnPlanPage = lazyNamed(() => import('../roles/super-admin/pages/addons/CreateAddOnPlanPage'), 'CreateAddOnPlanPage');
const CreateHospitalPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/CreateHospitalPage'), 'CreateHospitalPage');
const SystemHealthPage = lazyNamed(() => import('../roles/super-admin/pages/system-health/SystemHealthPage'), 'SystemHealthPage');
const BranchOnboardingPage = lazyNamed(() => import('../roles/super-admin/pages/branches/BranchOnboardingPage'), 'BranchOnboardingPage');
const HospitalUrlPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/hospital-url/HospitalUrlPage'), 'HospitalUrlPage');
const PlanFormPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/plan-form/PlanFormPage'), 'PlanFormPage');
const SiteVisitsPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/site-visits/SiteVisitsPage'), 'SiteVisitsPage');
const AddOnFormPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/addon-form/AddOnFormPage'), 'AddOnFormPage');
const SuperAdminDashboardPage = lazyNamed(() => import('../roles/super-admin/pages/dashboard/SuperAdminDashboardPage'), 'SuperAdminDashboardPage');
const SuperAdminForgotPasswordPage = lazyNamed(() => import('../roles/super-admin/pages/SuperAdminForgotPasswordPage'), 'SuperAdminForgotPasswordPage');
const MyProfileSecurityPage = lazyNamed(() => import('../roles/super-admin/pages/profile-security/MyProfileSecurityPage'), 'MyProfileSecurityPage');
const BranchDetailsPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/branch-details/BranchDetailsPage'), 'BranchDetailsPage');
const NotificationsCenterPage = lazyNamed(() => import('../roles/super-admin/pages/notifications/NotificationsCenterPage'), 'NotificationsCenterPage');
const BranchTimelinePage = lazyNamed(() => import('../roles/super-admin/pages/branches/branch-timeline/BranchTimelinePage'), 'BranchTimelinePage');
const HospitalTimelinesPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/timelines/HospitalTimelinesPage'), 'HospitalTimelinesPage');
const UpgradePlanPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/upgrade-plan/UpgradePlanPage'), 'UpgradePlanPage');
const HospitalRecordPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/hospital-record/HospitalRecordPage'), 'HospitalRecordPage');
const ManageAddOnsPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/manage-addons/ManageAddOnsPage'), 'ManageAddOnsPage');
const ActivatePlanPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/activate-plan/ActivatePlanPage'), 'ActivatePlanPage');
const BranchRequestsPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/branch-requests/BranchRequestsPage'), 'BranchRequestsPage');
const SiteInspectionPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/site-inspection/SiteInspectionPage'), 'SiteInspectionPage');
const DowngradePlanPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/downgrade-plan/DowngradePlanPage'), 'DowngradePlanPage');
const CreateStandardPlan = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/standard-plans/CreateStandardPlan'), 'CreateStandardPlan');
const OwnerInvitationEmailPreviewPage = lazyNamed(() => import('../roles/super-admin/pages/branches/OwnerInvitationEmailPreviewPage'), 'OwnerInvitationEmailPreviewPage');
const PlanComparisonPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/plan-comparison/PlanComparisonPage'), 'PlanComparisonPage');
const HospitalRegistrationSuccessPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/HospitalRegistrationSuccessPage'), 'HospitalRegistrationSuccessPage');
const ApprovedBranchesPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/approved-branches/ApprovedBranchesPage'), 'ApprovedBranchesPage');
const HospitalRegistrationEmailPreviewPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/HospitalRegistrationEmailPreviewPage'), 'HospitalRegistrationEmailPreviewPage');
const PlanRecommendationsPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/plan-recommendations/PlanRecommendationsPage'), 'PlanRecommendationsPage');
const SubscriptionDetailsPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/subscription-details/SubscriptionDetailsPage'), 'SubscriptionDetailsPage');
const CreateAddOnPlan = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/addon-plans/CreateAdd-onPlan'), 'CreateAddOnPlan');

function InvitationSetupPasswordRoute() {
  const [searchParams] = useSearchParams();
  const invitationType = searchParams.get('type');
  if (invitationType === 'admin') return <AdminSetupPasswordPage />;
  if (invitationType === 'staff') {
    return (
      <AuthLayout>
        <StaffSetupPasswordPage />
      </AuthLayout>
    );
  }
  return (
    <AuthLayout>
      <OwnerSetupPasswordPage />
    </AuthLayout>
  );
}
const CustomerSubscriptions = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/customer-subscriptions/CustomerSubscriptions'), 'CustomerSubscriptions');
const BranchRequestDetailsPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/branch-request-details/BranchRequestDetailsPage'), 'BranchRequestDetailsPage');
const ExpiredSubscriptionsPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/expired-subscriptions/ExpiredSubscriptionsPage'), 'ExpiredSubscriptionsPage');
const HospitalAdminLayout = lazyNamed(() => import('../roles/hospital-admin/HospitalAdminLayout'), 'HospitalAdminLayout');
=======
import { HospitalLogoutControl } from '../components/HospitalLogoutDialog';

function lazyNamed(load, exportName) {
  return lazy(() => load().then((module) => ({ default: module[exportName] })));
}

const AuthLayout = lazyNamed(() => import('../layouts/auth'), 'AuthLayout');
const DashboardLayout = lazyNamed(() => import('../layouts/dashboard'), 'DashboardLayout');
const SuperAdminLayout = lazyNamed(() => import('../roles/super-admin'), 'SuperAdminLayout');
const HospitalOwnerLayout = lazyNamed(() => import('../roles/hospital-owner'), 'HospitalOwnerLayout');
const RadiologyLayout = lazyNamed(() => import('../roles/radiology/RadiologyLayout'), 'RadiologyLayout');
const LaboratoryLayout = lazyNamed(() => import('../roles/laboratory/LaboratoryLayout'), 'LaboratoryLayout');
const ReceptionistLayout = lazyNamed(() => import('../roles/receptionist/ReceptionistLayout'), 'ReceptionistLayout');
const DoctorPortalProvider = lazyNamed(() => import('../roles/doctor/context/DoctorPortalContext'), 'DoctorPortalProvider');

const RadiologyStudyQc = lazy(() => import('../roles/radiology/pages/StudyQc'));
const LaboratorySamples = lazy(() => import('../roles/laboratory/pages/Samples'));
const RadiologyRequests = lazy(() => import('../roles/radiology/pages/Requests'));
const LaboratoryWorklist = lazy(() => import('../roles/laboratory/pages/Worklist'));
const RadiologyDashboard = lazy(() => import('../roles/radiology/pages/Dashboard'));
const AdminSetupPasswordPage = lazyNamed(() => import('../pages/admin-setup-password'), 'AdminSetupPasswordPage');
const OwnerSetupPasswordPage = lazyNamed(() => import('../pages/owner-setup-password'), 'OwnerSetupPasswordPage');
const DoctorDashboard = lazy(() => import('../roles/doctor/pages/dashboard/Dashboard'));
const RadiologyImageUpload = lazy(() => import('../roles/radiology/pages/ImageUpload'));
const DoctorHistory = lazy(() => import('../roles/doctor/pages/history/PatientHistory'));
const DoctorPatients = lazy(() => import('../roles/doctor/pages/my-patients/MyPatients'));
const DoctorTemplates = lazy(() => import('../roles/doctor/pages/templates/MyTemplates'));
const LaboratoryResultEntry = lazy(() => import('../roles/laboratory/pages/ResultEntry'));
const RadiologyNotifications = lazy(() => import('../roles/radiology/pages/Notifications'));
const LaboratoryNotifications = lazy(() => import('../roles/laboratory/pages/Notifications'));
const LaboratoryReportsHistory = lazy(() => import('../roles/laboratory/pages/ReportsHistory'));
const DoctorAppointments = lazy(() => import('../roles/doctor/pages/appointments/Appointments'));
const DoctorLabRadiology = lazy(() => import('../roles/doctor/pages/lab-radiology/LabRadiology'));
const DoctorProfileSettings = lazy(() => import('../roles/doctor/pages/profile/ProfileSettings'));
const LaboratoryProfileSettings = lazy(() => import('../roles/laboratory/pages/ProfileSettings'));
const RadiologyCompletedStudies = lazy(() => import('../roles/radiology/pages/CompletedStudies'));
const AddOnPlansPage = lazyNamed(() => import('../roles/super-admin/pages/addons/AddOnPlansPage'), 'AddOnPlansPage');
const HospitalsPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/HospitalsPage'), 'HospitalsPage');
const EmailOutboxPage = lazyNamed(() => import('../roles/super-admin/pages/emails/EmailOutboxPage'), 'EmailOutboxPage');
const DoctorConsultations = lazy(() => import('../roles/doctor/pages/consultations/Consultations'));
const SuperAdminLoginPage = lazyNamed(() => import('../roles/super-admin/pages/SuperAdminLoginPage'), 'SuperAdminLoginPage');
const HospitalLoginPage = lazyNamed(() => import('../roles/hospital/login/HospitalLoginPage'), 'HospitalLoginPage');
const HospitalForgotPasswordPage = lazyNamed(() => import('../roles/hospital/login/HospitalForgotPasswordPage'), 'HospitalForgotPasswordPage');
const BranchSetupPage = lazyNamed(() => import('../roles/super-admin/pages/branches/BranchSetupPage'), 'BranchSetupPage');
const CreateAddOnPlanPage = lazyNamed(() => import('../roles/super-admin/pages/addons/CreateAddOnPlanPage'), 'CreateAddOnPlanPage');
const CreateHospitalPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/CreateHospitalPage'), 'CreateHospitalPage');
const SystemHealthPage = lazyNamed(() => import('../roles/super-admin/pages/system-health/SystemHealthPage'), 'SystemHealthPage');
const BranchOnboardingPage = lazyNamed(() => import('../roles/super-admin/pages/branches/BranchOnboardingPage'), 'BranchOnboardingPage');
const HospitalUrlPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/hospital-url/HospitalUrlPage'), 'HospitalUrlPage');
const PlanFormPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/plan-form/PlanFormPage'), 'PlanFormPage');
const MyOrganizationPage = lazyNamed(() => import('../roles/hospital-owner/pages/my-organization/MyOrganizationPage'), 'MyOrganizationPage');
const SiteVisitsPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/site-visits/SiteVisitsPage'), 'SiteVisitsPage');
const AddOnFormPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/addon-form/AddOnFormPage'), 'AddOnFormPage');
const SuperAdminDashboardPage = lazyNamed(() => import('../roles/super-admin/pages/dashboard/SuperAdminDashboardPage'), 'SuperAdminDashboardPage');
const SuperAdminForgotPasswordPage = lazyNamed(() => import('../roles/super-admin/pages/SuperAdminForgotPasswordPage'), 'SuperAdminForgotPasswordPage');
const CreateNewBranchPage = lazyNamed(() => import('../roles/hospital-owner/pages/create-new-branch/CreateNewBranchPage'), 'CreateNewBranchPage');
const MyProfileSecurityPage = lazyNamed(() => import('../roles/super-admin/pages/profile-security/MyProfileSecurityPage'), 'MyProfileSecurityPage');
const BranchDetailsPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/branch-details/BranchDetailsPage'), 'BranchDetailsPage');
const NotificationsCenterPage = lazyNamed(() => import('../roles/super-admin/pages/notifications/NotificationsCenterPage'), 'NotificationsCenterPage');
const BranchTimelinePage = lazyNamed(() => import('../roles/super-admin/pages/branches/branch-timeline/BranchTimelinePage'), 'BranchTimelinePage');
const HospitalTimelinesPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/timelines/HospitalTimelinesPage'), 'HospitalTimelinesPage');
const OwnerBranchDetailsPage = lazyNamed(() => import('../roles/hospital-owner/pages/branch-details/OwnerBranchDetailsPage'), 'OwnerBranchDetailsPage');
const UpgradePlanPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/upgrade-plan/UpgradePlanPage'), 'UpgradePlanPage');
const HospitalRecordPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/hospital-record/HospitalRecordPage'), 'HospitalRecordPage');
const HospitalOwnerDashboardPage = lazyNamed(() => import('../roles/hospital-owner/pages/dashboard/HospitalOwnerDashboardPage'), 'HospitalOwnerDashboardPage');
const HospitalOwnerWorkspacePage = lazyNamed(() => import('../roles/hospital-owner/pages/workspace/HospitalOwnerWorkspacePage'), 'HospitalOwnerWorkspacePage');
const ManageAddOnsPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/manage-addons/ManageAddOnsPage'), 'ManageAddOnsPage');
const ActivatePlanPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/activate-plan/ActivatePlanPage'), 'ActivatePlanPage');
const BranchRequestsPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/branch-requests/BranchRequestsPage'), 'BranchRequestsPage');
const SiteInspectionPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/site-inspection/SiteInspectionPage'), 'SiteInspectionPage');
const DowngradePlanPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/downgrade-plan/DowngradePlanPage'), 'DowngradePlanPage');
const CreateStandardPlan = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/standard-plans/CreateStandardPlan'), 'CreateStandardPlan');
const OwnerInvitationEmailPreviewPage = lazyNamed(() => import('../roles/super-admin/pages/branches/OwnerInvitationEmailPreviewPage'), 'OwnerInvitationEmailPreviewPage');
const PlanComparisonPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/plan-comparison/PlanComparisonPage'), 'PlanComparisonPage');
const HospitalRegistrationSuccessPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/HospitalRegistrationSuccessPage'), 'HospitalRegistrationSuccessPage');
const OwnerInvitationAcceptancePage = lazyNamed(() => import('../roles/hospital-owner/pages/invitation/OwnerInvitationAcceptancePage'), 'OwnerInvitationAcceptancePage');
const ApprovedBranchesPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/approved-branches/ApprovedBranchesPage'), 'ApprovedBranchesPage');
const HospitalRegistrationEmailPreviewPage = lazyNamed(() => import('../roles/super-admin/pages/hospitals/HospitalRegistrationEmailPreviewPage'), 'HospitalRegistrationEmailPreviewPage');
const PlanRecommendationsPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/plan-recommendations/PlanRecommendationsPage'), 'PlanRecommendationsPage');
const SubscriptionDetailsPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/subscription-details/SubscriptionDetailsPage'), 'SubscriptionDetailsPage');
const CreateAddOnPlan = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/addon-plans/CreateAdd-onPlan'), 'CreateAddOnPlan');
const CustomerSubscriptions = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/customer-subscriptions/CustomerSubscriptions'), 'CustomerSubscriptions');
const BranchRequestDetailsPage = lazyNamed(() => import('../roles/super-admin/pages/branch-requests/branch-request-details/BranchRequestDetailsPage'), 'BranchRequestDetailsPage');
const ExpiredSubscriptionsPage = lazyNamed(() => import('../roles/super-admin/pages/subscription-plans/expired-subscriptions/ExpiredSubscriptionsPage'), 'ExpiredSubscriptionsPage');
const HospitalAdminLayout = lazyNamed(() => import('../roles/hospital-admin/HospitalAdminLayout'), 'HospitalAdminLayout');

function InvitationAcceptanceRouter() {
  const [search] = useSearchParams();
  return search.get('type') === 'staff'
    ? <AuthLayout><HospitalLoginPage /></AuthLayout>
    : <OwnerInvitationAcceptancePage />;
}
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

function HospitalRecordRoute() {
  const { hospitalId } = useParams();

  return <HospitalRecordPage hospitalId={hospitalId} />;
}

const DashboardPage = lazy(() => import('../pages/dashboard'));
const BlogPage = lazy(() => import('../pages/blog'));
const UserPage = lazy(() => import('../pages/user'));
const ProductsPage = lazy(() => import('../pages/products'));
const Page404 = lazy(() => import('../pages/page-not-found'));
<<<<<<< HEAD
=======
const SubscriptionsPage = lazy(() =>
  import('../roles/hospital-owner/pages/subscriptions/SubscriptionsPage').then((module) => ({
    default: module.SubscriptionsPage,
  }))
);
const HospitalAdminsPage = lazy(() =>
  import('../roles/hospital-owner/pages/hospital-admins/HospitalAdminsPage').then((module) => ({
    default: module.HospitalAdminsPage,
  }))
);
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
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
<<<<<<< HEAD
=======
const ownerPortalPages = [
  [
    'branches',
    lazy(() =>
      import('../roles/hospital-owner/pages/branches/BranchesPage').then((m) => ({
        default: m.BranchesPage,
      }))
    ),
  ],
  [
    'doctor-fees',
    lazy(() =>
      import('../roles/hospital-owner/pages/doctor-fees/DoctorFeesPage').then((m) => ({
        default: m.DoctorFeesPage,
      }))
    ),
  ],
  [
    'laboratory-pricing',
    lazy(() =>
      import('../roles/hospital-owner/pages/laboratory-pricing/LaboratoryPricingPage').then(
        (m) => ({ default: m.LaboratoryPricingPage })
      )
    ),
  ],
  [
    'radiology-pricing',
    lazy(() =>
      import('../roles/hospital-owner/pages/radiology-pricing/RadiologyPricingPage').then((m) => ({
        default: m.RadiologyPricingPage,
      }))
    ),
  ],
  [
    'bed-ipd-pricing',
    lazy(() =>
      import('../roles/hospital-owner/pages/bed-ipd-pricing/BedIpdPricingPage').then((m) => ({
        default: m.BedIpdPricingPage,
      }))
    ),
  ],
  [
    'package-pricing',
    lazy(() =>
      import('../roles/hospital-owner/pages/package-pricing/PackagePricingPage').then((m) => ({
        default: m.PackagePricingPage,
      }))
    ),
  ],
  [
    'reports',
    lazy(() =>
      import('../roles/hospital-owner/pages/reports/ReportsPage').then((m) => ({
        default: m.ReportsPage,
      }))
    ),
  ],
  [
    'alerts',
    lazy(() =>
      import('../roles/hospital-owner/pages/notifications/NotificationsPage').then((m) => ({
        default: m.NotificationsPage,
      }))
    ),
  ],
  [
    'operations',
    lazy(() => import('../roles/hospital-owner/pages/operations/OperationsMonitoringPage').then((m) => ({ default: m.OperationsMonitoringPage }))),
  ],
  [
    'doctor-monitoring',
    lazy(() => import('../roles/hospital-owner/pages/doctor-monitoring/DoctorMonitoringPage').then((m) => ({ default: m.DoctorMonitoringPage }))),
  ],
  ['staff-overview', lazy(() => import('../roles/hospital-owner/pages/staff-overview/StaffOverviewPage').then((m) => ({ default: m.StaffOverviewPage })))],
  ['profile-security', lazy(() => import('../roles/hospital-owner/pages/profile-security/OwnerProfileSecurityPage').then((m) => ({ default: m.OwnerProfileSecurityPage })))],
];
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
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
<<<<<<< HEAD
  {
    path: 'hospital-owner',
=======
  ...ownerPortalPages.map(([path, Page]) => ({
    path: 'hospital-owner/' + path,
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    element: (
      <HospitalRoleGuard role="HOSPITAL_OWNER">
        <Suspense fallback={renderFallback()}>
          <Outlet />
        </Suspense>
      </HospitalRoleGuard>
    ),
    children: hospitalOwnerRoutes,
  },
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
    path: 'accept-invitation',
<<<<<<< HEAD
    element: <InvitationSetupPasswordRoute />,
=======
    element: <InvitationAcceptanceRouter />,
  },
  {
    path: 'owner/setup-password',
    element: (
      <AuthLayout>
        <OwnerSetupPasswordPage />
      </AuthLayout>
    ),
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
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
    path: 'owner/setup-password',
    element: (
      <AuthLayout>
        <OwnerSetupPasswordPage />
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
export { Page404, BlogPage, UserPage, ProductsPage, DashboardPage, routesSection, renderFallback };
