import { createBrowserRouter, Navigate, Outlet, RouterProvider } from 'react-router-dom';
import Login from '../hospital/auth/pages/Login';
import NotFound from '../components/NotFound';
import AccessDenied from '../components/AccessDenied';
import ForgotPassword from '../hospital/auth/pages/ForgotPassword';
import ResetPassword from '../hospital/auth/pages/ResetPassword';
import AcceptInvitation from '../hospital/auth/pages/AcceptInvitation';
import SuperAdminRoute from '../components/auth/SuperAdminRoute';
import { SuperAdminFeature } from '../platform/super-admin/SuperAdminFeature';
import OwnerRoute from '../hospital/roles/hospital-owner/routes/OwnerRoute';
import OwnerLayout from '../hospital/roles/hospital-owner/layouts/OwnerLayout';
import OwnerDashboard from '../hospital/roles/hospital-owner/pages/OwnerDashboard';
import OwnerBranches from '../hospital/roles/hospital-owner/pages/OwnerBranches';
import OwnerStaff from '../hospital/roles/hospital-owner/pages/OwnerStaff';
import HospitalAdminRoute from '../hospital/roles/hospital-admin/routes/HospitalAdminRoute';
import HospitalAdminLayout from '../hospital/roles/hospital-admin/layouts/HospitalAdminLayout';
import OverviewPage from '../hospital/roles/hospital-admin/pages/OverviewPage';
import DirectoryPage from '../hospital/roles/hospital-admin/pages/DirectoryPage';
import StaffProfilePage from '../hospital/roles/hospital-admin/pages/StaffProfilePage';
import OnboardingPage from '../hospital/roles/hospital-admin/pages/OnboardingPage';
import InvitationsPage from '../hospital/roles/hospital-admin/pages/InvitationsPage';
import AccessControlPage from '../hospital/roles/hospital-admin/pages/AccessControlPage';
import RoleManagementPage from '../hospital/roles/hospital-admin/pages/RoleManagementPage';
import ShiftsPage from '../hospital/roles/hospital-admin/pages/ShiftsPage';
import DocumentsPage from '../hospital/roles/hospital-admin/pages/DocumentsPage';
import ChecklistPage from '../hospital/roles/hospital-admin/pages/ChecklistPage';
import AuditPage from '../hospital/roles/hospital-admin/pages/AuditPage';
import ProfileSecurityPage from '../hospital/roles/hospital-admin/pages/ProfileSecurityPage';

export const router = createBrowserRouter([
  { path: '/', Component: Outlet, errorElement: <NotFound />, children: [
    { index: true, element: <Navigate to="login" replace /> },
    { path: 'login', Component: Login },
    { path: 'forgot-password', Component: ForgotPassword },
    { path: 'reset-password', Component: ResetPassword },
    { path: 'accept-invitation', Component: AcceptInvitation },
    { path: 'access-denied', Component: AccessDenied },
  ] },
  { path: '/super-admin/hospital-details/:organizationId', element: <SuperAdminRoute><SuperAdminFeature /></SuperAdminRoute> },
  { path: '/super-admin/:page', element: <SuperAdminRoute><SuperAdminFeature /></SuperAdminRoute> },
  { path: '/super-admin', element: <Navigate to="/super-admin/overview" replace /> },
  { path: '/hospital-owner', element: <OwnerRoute><OwnerLayout /></OwnerRoute>, children: [
    { index: true, element: <Navigate to="dashboard" replace /> },
    { path: 'dashboard', element: <OwnerDashboard /> },
    { path: 'branches', element: <OwnerBranches /> },
    { path: 'staff', element: <OwnerStaff /> },
  ] },
  { path: '/hospital-admin', element: <HospitalAdminRoute><HospitalAdminLayout /></HospitalAdminRoute>, children: [
    { index: true, element: <Navigate to="overview" replace /> },
    { path: 'overview', element: <OverviewPage /> },
    { path: 'directory', element: <DirectoryPage /> },
    { path: 'directory/:staffId', element: <StaffProfilePage /> },
    { path: 'onboarding', element: <OnboardingPage /> },
    { path: 'invitations', element: <InvitationsPage /> },
    { path: 'access', element: <AccessControlPage /> },
    { path: 'roles', element: <RoleManagementPage /> },
    { path: 'shifts', element: <ShiftsPage /> },
    { path: 'documents', element: <DocumentsPage /> },
    { path: 'checklist', element: <ChecklistPage /> },
    { path: 'audit', element: <AuditPage /> },
    { path: 'profile', element: <ProfileSecurityPage /> },
  ] },
  { path: '/internal/*', element: <Navigate to="/login" replace /> },
  { path: '*', Component: NotFound },
]);

export default function RouterComponent() { return <RouterProvider router={router} />; }
