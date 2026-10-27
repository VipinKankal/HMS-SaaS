import BedListPage from '../roles/hospital-admin/beds/BedListPage';
import BedEditorPage from '../roles/hospital-admin/beds/BedEditorPage';
import BulkCreateBedsPage from '../roles/hospital-admin/beds/BulkCreateBedsPage';
import RoomBedsPage from '../roles/hospital-admin/rooms/RoomBedsPage';
import RoomListPage from '../roles/hospital-admin/rooms/RoomListPage';
import RoomEditorPage from '../roles/hospital-admin/rooms/RoomEditorPage';
import BulkCreateRoomsPage from '../roles/hospital-admin/rooms/BulkCreateRoomsPage';
import { WardListPage, WardEditorPage, WardDetailsPage } from '../roles/hospital-admin/wards/WardPages';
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
import DoctorFeesPage from '../roles/hospital-owner/doctorFees/DoctorFeesPage';
import IpdPricingPage from '../roles/hospital-owner/ipdPricing/IpdPricingPage';
import LaboratoryPricingPage from '../roles/hospital-owner/laboratory/LaboratoryPricingPage';
import RadiologyPricingPage from '../roles/hospital-owner/radiology/RadiologyPricingPage';
import PackagePricingPage from '../roles/hospital-owner/laboratory/PackagePricingPage';
import DiscountsPage from '../roles/hospital-owner/laboratory/DiscountsPage';
import TaxRulesPage from '../roles/hospital-owner/laboratory/TaxRulesPage';
import PricingAnalyticsPage from '../roles/hospital-owner/laboratory/PricingAnalyticsPage';
import LaboratoryCatalogPage from '../roles/hospital-admin/laboratory/LaboratoryCatalogPage';
import { RadiologyCatalogPage, RadiologyEditorPage, RadiologyDetailsPage } from '../roles/hospital-admin/radiology/RadiologyCatalogPage';
import LaboratoryPackagesPage from '../roles/hospital-admin/laboratory/LaboratoryPackagesPage';
import LaboratoryPackageFormPage from '../roles/hospital-admin/laboratory/LaboratoryPackageFormPage';
import LaboratoryPackageCompositionPage from '../roles/hospital-admin/laboratory/LaboratoryPackageCompositionPage';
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
import NotificationInboxPage from '../shared/notifications/NotificationInboxPage';
import { IpdPackageListPage, IpdPackageFormPage, IpdPackageDetailsPage } from '../roles/hospital-admin/ipdPackages/IpdPackagePages';
import ReceptionistRoute from '../roles/receptionist/routes/ReceptionistRoute';
import ReceptionistLayout from '../roles/receptionist/layouts/ReceptionistLayout';

const receptionistPage = (load) => async () => ({ Component: (await load()).default });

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
    path: '/receptionist',
    element: <ReceptionistRoute><ReceptionistLayout /></ReceptionistRoute>,
    children: [
      { index: true, element: <Navigate to="dashboard" replace /> },
      { path: 'dashboard', lazy: receptionistPage(() => import('../roles/receptionist/features/dashboard/pages/DashboardPage')) },
      { path: 'patients', lazy: receptionistPage(() => import('../roles/receptionist/features/patients/pages/PatientsPage')) },
      { path: 'patients/new', lazy: receptionistPage(() => import('../roles/receptionist/features/patients/pages/RegistrationPage')) },
      { path: 'patients/:patientId', lazy: receptionistPage(() => import('../roles/receptionist/features/patients/pages/PatientProfilePage')) },
      { path: 'appointments', lazy: receptionistPage(() => import('../roles/receptionist/features/appointments/pages/AppointmentsPage')) },
      { path: 'doctor-schedule', lazy: receptionistPage(() => import('../roles/receptionist/features/doctor-schedule/pages/DoctorSchedulePage')) },
      { path: 'queue', lazy: receptionistPage(() => import('../roles/receptionist/features/queue/pages/QueuePage')) },
      { path: 'reports', lazy: receptionistPage(() => import('../roles/receptionist/features/reports/pages/ReportsPage')) },
      { path: 'billing', lazy: receptionistPage(() => import('../roles/receptionist/features/billing/pages/BillingPage')) },
      { path: 'ipd', lazy: receptionistPage(() => import('../roles/receptionist/features/ipd/pages/IpdPage')) },
      { path: 'tasks', lazy: receptionistPage(() => import('../roles/receptionist/features/tasks/pages/TasksPage')) },
      { path: 'settings', lazy: receptionistPage(() => import('../roles/receptionist/features/settings/pages/SettingsPage')) },
    ],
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
      { path: 'subscriptions', element: <Navigate to="/hospital-owner/branches" replace /> },
      { path: 'hospital-admins', element: <OwnerHospitalAdmins /> },
      { path: 'service-pricing', element: <OwnerPricingPage /> },
      { path: 'laboratory-pricing', element: <LaboratoryPricingPage /> },
      { path: 'radiology-pricing', element: <RadiologyPricingPage /> },
      { path: 'package-pricing', element: <PackagePricingPage /> },
      { path: 'discounts', element: <DiscountsPage /> },
      { path: 'tax-rules', element: <TaxRulesPage /> },
      { path: 'pricing-analytics', element: <PricingAnalyticsPage /> },
      { path: 'doctor-fees', element: <Navigate to="overview" replace /> },
      { path: 'doctor-fees/:section', element: <DoctorFeesPage /> },
      { path: 'ipd-pricing', element: <Navigate to="overview" replace /> },
      { path: 'ipd-pricing/:section', element: <IpdPricingPage /> },
      { path: 'reports', element: <OwnerReportsPage /> },
      { path: 'alerts', element: <Navigate to="/hospital-owner/notifications" replace /> },
      { path: 'notifications', element: <NotificationInboxPage /> },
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
      { path: 'laboratory-catalog', element: <LaboratoryCatalogPage /> },
      { path: 'radiology-catalog', element: <RadiologyCatalogPage /> },
      { path: 'radiology-catalog/new', element: <RadiologyEditorPage /> },
      { path: 'radiology-catalog/:id', element: <RadiologyDetailsPage /> },
      { path: 'radiology-catalog/:id/edit', element: <RadiologyEditorPage /> },
      { path: 'laboratory-packages', element: <LaboratoryPackagesPage /> },
      { path: 'laboratory-packages/new', element: <LaboratoryPackageFormPage /> },
      { path: 'laboratory-packages/:id', element: <LaboratoryPackageFormPage /> },
      { path: 'laboratory-packages/:id/composition', element: <LaboratoryPackageCompositionPage /> },
      { path: 'wards', element: <WardListPage /> },
      { path: 'wards/new', element: <WardEditorPage /> },
      { path: 'wards/:id', element: <WardDetailsPage /> },
      { path: 'wards/:id/edit', element: <WardEditorPage /> },
      { path: 'beds', element: <BedListPage /> },
      { path: 'beds/new', element: <BedEditorPage /> },
      { path: 'beds/bulk', element: <BulkCreateBedsPage /> },
      { path: 'beds/:id', element: <BedEditorPage readOnly /> },
      { path: 'beds/:id/edit', element: <BedEditorPage /> },
      { path: 'rooms', element: <RoomListPage /> },
      { path: 'rooms/new', element: <RoomEditorPage /> },
      { path: 'rooms/bulk', element: <BulkCreateRoomsPage /> },
      { path: 'rooms/:id', element: <RoomEditorPage readOnly /> },
      { path: 'rooms/:id/beds', element: <RoomBedsPage /> },
      { path: 'rooms/:id/edit', element: <RoomEditorPage /> },
      { path: 'directory', element: <DirectoryPage /> },
      { path: 'directory/profile', element: <StaffProfilePage /> },
      { path: 'onboarding', element: <OnboardingPage /> },
      { path: 'invitations', element: <InvitationsPage /> },
      { path: 'access', element: <AccessControlPage /> },
      { path: 'roles', element: <RoleManagementPage /> },
      { path: 'departments', element: <DepartmentsPage /> },
      { path: 'ipd-packages', element: <IpdPackageListPage /> },
      { path: 'ipd-packages/new', element: <IpdPackageFormPage /> },
      { path: 'ipd-packages/:id', element: <IpdPackageDetailsPage /> },
      { path: 'ipd-packages/:id/edit', element: <IpdPackageFormPage /> },
      { path: 'shifts', element: <ShiftsPage /> },
      { path: 'documents', element: <DocumentsPage /> },
      { path: 'checklist', element: <ChecklistPage /> },
      { path: 'audit', element: <AuditPage /> },
      { path: 'profile', element: <ProfileSecurityPage /> },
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
