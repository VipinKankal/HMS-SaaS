import { createBrowserRouter, Navigate, Outlet, RouterProvider } from 'react-router-dom';
import Login from '../modules/auth/Login';
import Dashboard from '../layouts/DashboardLayout';
import PatientPortalLayout from '../layouts/PatientPortalLayout';
import NotFound from '../components/NotFound';
import AccessDenied from '../components/AccessDenied';
import FeatureDisabled from '../components/FeatureDisabled';
import BranchSelection from '../components/BranchSelection';
import ForgotPassword from '../modules/auth/ForgotPassword';
import ResetPassword from '../modules/auth/ResetPassword';
import AcceptInvitation from '../modules/auth/AcceptInvitation';
import { AuthenticatedRoute, PatientPortalRoute } from '../components/auth/RouteGuards';
import SuperAdminRoute from '../components/auth/SuperAdminRoute';
import { ZipSuperAdminLayout } from '../modules/ZipSuperAdmin';
import RoleWorkspaceLayout from '../layouts/RoleWorkspaceLayout';
import RoleWorkspaceHome from '../modules/RoleWorkspaceHome';

import internalRoutes from './internal_routes';
import patientPortalRoutes from './patient_portal_routes';

export const router = createBrowserRouter([
  {
    path: '/',
    Component: Outlet,
    errorElement: <NotFound />,
    children: [
      {
        index: true,
        element: <Navigate to="login" replace />,
      },
      {
        path: 'login',
        Component: Login,
        meta: { title: 'Login' },
      },
      {
        path: 'forgot-password',
        Component: ForgotPassword,
        meta: { title: 'Forgot Password' },
      },
      {
        path: 'reset-password',
        Component: ResetPassword,
        meta: { title: 'Reset Password' },
      },
      {
        path: 'accept-invitation',
        Component: AcceptInvitation,
        meta: { title: 'Accept Invitation' },
      },
      {
        path: 'access-denied',
        Component: AccessDenied,
        meta: { title: 'Access Denied' },
      },
      {
        path: 'feature-disabled',
        Component: FeatureDisabled,
        meta: { title: 'Feature Disabled' },
      },
      {
        path: 'branch-selection',
        Component: BranchSelection,
        meta: { title: 'Branch Selection' },
      },
    ],
  },
  {
    path: '/internal',
    element: (
      <AuthenticatedRoute>
        <Dashboard />
      </AuthenticatedRoute>
    ),
    meta: { requiresAuth: true },
    children: internalRoutes,
  },
  {
    path: '/super-admin/hospital-details/:organizationId',
    element: (
      <SuperAdminRoute>
        <ZipSuperAdminLayout />
      </SuperAdminRoute>
    ),
  },
  {
    path: '/super-admin/:page',
    element: (
      <SuperAdminRoute>
        <ZipSuperAdminLayout />
      </SuperAdminRoute>
    ),
  },
  {
    path: '/super-admin',
    element: <Navigate to="/super-admin/overview" replace />,
  },
  ...['owner', 'admin', 'receptionist', 'doctor', 'laboratory', 'radiology', 'accountant'].map((roleKey) => ({
    path: `/workspace/${roleKey}`,
    element: <AuthenticatedRoute><RoleWorkspaceLayout roleKey={roleKey} /></AuthenticatedRoute>,
    children: [{ index: true, element: <RoleWorkspaceHome roleKey={roleKey} /> }],
  })),
  {
    path: '/patient-portal',
    element: (
      <PatientPortalRoute>
        <PatientPortalLayout />
      </PatientPortalRoute>
    ),
    meta: { patientPortal: true },
    children: patientPortalRoutes,
  },
]);

function RouterComponent() {
  return <RouterProvider router={router} />;
}

export default RouterComponent;
