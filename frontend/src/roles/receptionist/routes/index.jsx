import { lazy, Suspense } from 'react';
import { Navigate } from 'react-router-dom';
import { LinearProgress } from '@mui/material';

const ReceptionWorkspace = lazy(() =>
  import('../features/reception/pages/ReceptionWorkspace').then((module) => ({
    default: module.ReceptionWorkspace,
  }))
);

const loading = (page) => (
  <Suspense
    fallback={
      <div className="rx-page" role="status" aria-label="Loading receptionist page">
        <LinearProgress />
        <p>Loading workspace…</p>
      </div>
    }
  >
    {page}
  </Suspense>
);

export const receptionistRoutes = [
  { index: true, element: <Navigate to="dashboard" replace /> },
  { path: 'dashboard', element: loading(<ReceptionWorkspace />) },
  { path: 'appointments', element: loading(<ReceptionWorkspace initialNav="Appointments" />) },
  { path: 'patients', element: loading(<ReceptionWorkspace initialNav="Patients" />) },
  { path: 'billing', element: loading(<ReceptionWorkspace initialNav="Billing & Payments" />) },
  { path: 'ipd', element: loading(<ReceptionWorkspace initialNav="IPD Management" />) },
  { path: 'profile', element: loading(<ReceptionWorkspace initialNav="My Profile" />) },
  { path: '*', element: <Navigate to="/receptionist/dashboard" replace /> },
];
