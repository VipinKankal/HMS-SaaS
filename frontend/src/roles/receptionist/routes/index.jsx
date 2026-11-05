import { lazy, Suspense } from 'react';
import { Navigate } from 'react-router-dom';

import { LinearProgress } from '@mui/material';

const Dashboard = lazy(() => import('../pages/Dashboard/Dashboard'));
const Patients = lazy(() => import('../pages/Patients/Patients'));
const PatientRegistration = lazy(() => import('../pages/PatientRegistration/PatientRegistration'));
const Appointments = lazy(() => import('../pages/Appointments/Appointments'));
const DoctorAutoSchedule = lazy(() => import('../pages/DoctorAutoSchedule/DoctorAutoSchedule'));
const LiveQueue = lazy(() => import('../pages/LiveQueue/LiveQueue'));
const BillingPayments = lazy(() => import('../pages/BillingPayments/BillingPayments'));
const IPDAdmissionDischarge = lazy(
  () => import('../pages/IPDAdmissionDischarge/IPDAdmissionDischarge')
);
const TasksHandover = lazy(() => import('../pages/TasksHandover/TasksHandover'));
const ProfileSecurity = lazy(() => import('../pages/ProfileSecurity/ProfileSecurity'));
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
  { path: 'dashboard', element: loading(<Dashboard />) },
  { path: 'patients', element: loading(<Patients />) },
  { path: 'patient-registration', element: loading(<PatientRegistration />) },
  { path: 'appointments', element: loading(<Appointments />) },
  { path: 'doctor-auto-schedule', element: loading(<DoctorAutoSchedule />) },
  { path: 'live-queue', element: loading(<LiveQueue />) },
  { path: 'billing-payments', element: loading(<BillingPayments />) },
  { path: 'ipd-admission-discharge', element: loading(<IPDAdmissionDischarge />) },
  { path: 'tasks-handover', element: loading(<TasksHandover />) },
  { path: 'profile-security', element: loading(<ProfileSecurity />) },
  { path: '*', element: <Navigate to="/receptionist/dashboard" replace /> },
];
