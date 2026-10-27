import { createBrowserRouter, Navigate } from 'react-router-dom'
import ReceptionistLayout from '../layouts/ReceptionistLayout.jsx'
import RouteErrorPage from '../components/common/RouteErrorPage.jsx'
import Login from '../../../auth/Login.jsx'

const lazyPage = (load) => async () => ({ Component: (await load()).default })

export const routeConfig = [
  {
    path: '/login',
    element: <Login />,
  },
  {
    path: '/',
    element: <Navigate to="/receptionist/dashboard" replace />,
  },
  {
    path: '/receptionist',
    element: <ReceptionistLayout />,
    errorElement: <RouteErrorPage />,
    children: [
      { index: true, element: <Navigate to="dashboard" replace /> },
      { path: 'dashboard', lazy: lazyPage(() => import('../features/dashboard/pages/DashboardPage.jsx')) },
      { path: 'patients', lazy: lazyPage(() => import('../features/patients/pages/PatientsPage.jsx')) },
      { path: 'patients/new', lazy: lazyPage(() => import('../features/patients/pages/RegistrationPage.jsx')) },
      { path: 'patients/:patientId', lazy: lazyPage(() => import('../features/patients/pages/PatientProfilePage.jsx')) },
      { path: 'appointments', lazy: lazyPage(() => import('../features/appointments/pages/AppointmentsPage.jsx')) },
      { path: 'doctor-schedule', lazy: lazyPage(() => import('../features/doctor-schedule/pages/DoctorSchedulePage.jsx')) },
      { path: 'queue', lazy: lazyPage(() => import('../features/queue/pages/QueuePage.jsx')) },
      { path: 'reports', lazy: lazyPage(() => import('../features/reports/pages/ReportsPage.jsx')) },
      { path: 'billing', lazy: lazyPage(() => import('../features/billing/pages/BillingPage.jsx')) },
      { path: 'ipd', lazy: lazyPage(() => import('../features/ipd/pages/IpdPage.jsx')) },
      { path: 'tasks', lazy: lazyPage(() => import('../features/tasks/pages/TasksPage.jsx')) },
      { path: 'settings', lazy: lazyPage(() => import('../features/settings/pages/SettingsPage.jsx')) },
    ],
  },
  {
    path: '*',
    element: <Navigate to="/receptionist/dashboard" replace />,
  },
]

export const router = createBrowserRouter(routeConfig)
