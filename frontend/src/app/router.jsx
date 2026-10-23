import { createBrowserRouter, Navigate, Outlet, RouterProvider } from 'react-router-dom';
import Login from '../auth/Login';
import NotFound from '../shared/ui/NotFound';
import AccessDenied from '../shared/ui/AccessDenied';
import ForgotPassword from '../auth/ForgotPassword';
import ResetPassword from '../auth/ResetPassword';
import AcceptInvitation from '../auth/AcceptInvitation';
import SuperAdminRoute from '../auth/guards/SuperAdminRoute';
import { SuperAdminFeature } from '../roles/super-admin/SuperAdminFeature';
import OwnerRoute from '../roles/hospital-owner/routes/OwnerRoute';
import OwnerLayout from '../roles/hospital-owner/layouts/OwnerLayout';
import OwnerDashboard from '../roles/hospital-owner/dashboard/OwnerDashboard';
import OwnerBranchManagement from '../roles/hospital-owner/branches/OwnerBranchManagement';
import OwnerHospitalAdmins from '../roles/hospital-owner/staff/OwnerHospitalAdmins';
import OwnerStaffOverview from '../roles/hospital-owner/staff/OwnerStaffOverview';
import {
  OwnerDoctorMonitoringPage,
  OwnerOpdIpdMonitoringPage,
  OwnerOrganizationPage,
  OwnerPricingPage,
  OwnerProfileSecurityPage,
  OwnerReportsPage,
  OwnerSubscriptionsPage,
} from '../roles/hospital-owner/management/OwnerManagementPages';
import HospitalAdminRoute from '../roles/hospital-admin/routes/HospitalAdminRoute';
import HospitalAdminLayout from '../roles/hospital-admin/layouts/HospitalAdminLayout';
import OverviewPage from '../roles/hospital-admin/dashboard/OverviewPage';
import DirectoryPage from '../roles/hospital-admin/staff/DirectoryPage';
import StaffProfilePage from '../roles/hospital-admin/staff/StaffProfilePage';
import OnboardingPage from '../roles/hospital-admin/onboarding/OnboardingPage';
import InvitationsPage from '../roles/hospital-admin/invitations/InvitationsPage';
import AccessControlPage from '../roles/hospital-admin/access/AccessControlPage';
import RoleManagementPage from '../roles/hospital-admin/access/RoleManagementPage';
import ShiftsPage from '../roles/hospital-admin/shifts/ShiftsPage';
import DocumentsPage from '../roles/hospital-admin/documents/DocumentsPage';
import ChecklistPage from '../roles/hospital-admin/checklist/ChecklistPage';
import AuditPage from '../roles/hospital-admin/audit/AuditPage';
import ProfileSecurityPage from '../roles/hospital-admin/profile/ProfileSecurityPage';
import DepartmentsPage from '../roles/hospital-admin/departments/DepartmentsPage';
import StaffHome from '../roles/staff/home/StaffHome';
import ReceptionistRoute from '../roles/receptionist/routes/ReceptionistRoute';
import ReceptionistLayout from '../roles/receptionist/layouts/ReceptionistLayout';
import DashboardPage from '../roles/receptionist/dashboard/DashboardPage';
import PatientsPage from '../roles/receptionist/patients/PatientsPage';
import RegistrationPage from '../roles/receptionist/patients/RegistrationPage';
import AppointmentsPage from '../roles/receptionist/appointments/AppointmentsPage';
import SchedulePage from '../roles/receptionist/appointments/SchedulePage';
import QueuePage from '../roles/receptionist/queue/QueuePage';
import IpdPage from '../roles/receptionist/ipd/IpdPage';
import BillingPage from '../roles/receptionist/billing/BillingPage';
import WorklistPage from '../roles/receptionist/worklist/WorklistPage';
import TasksPage from '../roles/receptionist/tasks/TasksPage';
import ProfilePage from '../roles/receptionist/profile/ProfilePage';
import PatientProfilePage from '../roles/receptionist/patients/PatientProfilePage';
import NotificationInboxPage from '../shared/notifications/NotificationInboxPage';

export const router = createBrowserRouter([
  {
    path: '/',
    Component: Outlet,
    errorElement: <NotFound />,
    children: [
      { index: true, element: <Navigate to="login" replace /> },
      { path: 'login', Component: Login },
      { path: 'forgot-password', Component: ForgotPassword },
      { path: 'reset-password', Component: ResetPassword },
      { path: 'accept-invitation', Component: AcceptInvitation },
      { path: 'access-denied', Component: AccessDenied },
    ],
  },
  {
    path: '/super-admin/hospital-details/:organizationId',
    element: (
      <SuperAdminRoute>
        <SuperAdminFeature />
      </SuperAdminRoute>
    ),
  },
  {
    path: '/super-admin/:page',
    element: (
      <SuperAdminRoute>
        <SuperAdminFeature />
      </SuperAdminRoute>
    ),
  },
  { path: '/super-admin', element: <Navigate to="/super-admin/overview" replace /> },
  {
    path: '/hospital-owner',
    element: (
      <OwnerRoute>
        <OwnerLayout />
      </OwnerRoute>
    ),
    children: [
      { index: true, element: <Navigate to="dashboard" replace /> },
      { path: 'dashboard', element: <OwnerDashboard /> },
      { path: 'branches', element: <OwnerBranchManagement /> },
      { path: 'staff', element: <OwnerStaffOverview /> },
      { path: 'organization', element: <OwnerOrganizationPage /> },
      { path: 'subscriptions', element: <OwnerSubscriptionsPage /> },
      { path: 'hospital-admins', element: <OwnerHospitalAdmins /> },
      { path: 'service-pricing', element: <OwnerPricingPage /> },
      { path: 'reports', element: <OwnerReportsPage /> },
      { path: 'alerts', element: <NotificationInboxPage /> },
      { path: 'notifications', element: <Navigate to="/hospital-owner/alerts" replace /> },
      { path: 'monitoring/opd-ipd', element: <OwnerOpdIpdMonitoringPage /> },
      { path: 'monitoring/doctors', element: <OwnerDoctorMonitoringPage /> },
      { path: 'profile-security', element: <OwnerProfileSecurityPage /> },
    ],
  },
  {
    path: '/hospital-admin',
    element: (
      <HospitalAdminRoute>
        <HospitalAdminLayout />
      </HospitalAdminRoute>
    ),
    children: [
      { index: true, element: <Navigate to="overview" replace /> },
      { path: 'overview', element: <OverviewPage /> },
      { path: 'directory', element: <DirectoryPage /> },
      { path: 'directory/:staffId', element: <StaffProfilePage /> },
      { path: 'onboarding', element: <OnboardingPage /> },
      { path: 'invitations', element: <InvitationsPage /> },
      { path: 'access', element: <AccessControlPage /> },
      { path: 'roles', element: <RoleManagementPage /> },
      { path: 'departments', element: <DepartmentsPage /> },
      { path: 'shifts', element: <ShiftsPage /> },
      { path: 'documents', element: <DocumentsPage /> },
      { path: 'checklist', element: <ChecklistPage /> },
      { path: 'audit', element: <AuditPage /> },
      { path: 'profile', element: <ProfileSecurityPage /> },
      { path: 'notifications', element: <NotificationInboxPage /> },
    ],
  },
  {
    path: '/receptionist',
    element: <ReceptionistRoute><ReceptionistLayout /></ReceptionistRoute>,
    children: [
      { index: true, element: <Navigate to="dashboard" replace /> },
      { path: 'dashboard', element: <DashboardPage /> },
      { path: 'patients', element: <PatientsPage /> },
      { path: 'patients/:patientId', element: <PatientProfilePage /> },
      { path: 'registration', element: <RegistrationPage /> },
      { path: 'appointments', element: <AppointmentsPage /> },
      { path: 'schedule', element: <SchedulePage /> },
      { path: 'queue', element: <QueuePage /> },
      { path: 'ipd', element: <IpdPage /> },
      { path: 'billing', element: <BillingPage /> },
      { path: 'worklist', element: <WorklistPage /> },
      { path: 'tasks', element: <TasksPage /> },
      { path: 'profile', element: <ProfilePage /> },
      { path: 'notifications', element: <NotificationInboxPage /> },
    ],
  },
  { path: '/staff/home', Component: StaffHome },
  { path: '/staff/notifications', element: <StaffHome><NotificationInboxPage /></StaffHome> },
  { path: '/doctor/dashboard', Component: StaffHome },
  { path: '/internal/*', element: <Navigate to="/login" replace /> },
  { path: '*', Component: NotFound },
]);

export default function RouterComponent() {
  return <RouterProvider router={router} />;
}
