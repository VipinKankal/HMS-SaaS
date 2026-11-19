import { lazy, Suspense } from 'react';
import { Skeleton } from '@mui/material';
import { Navigate } from 'react-router-dom';

const Page = (load) => {
  const Component = lazy(load);
  return <Suspense fallback={<Skeleton height={260} />}><Component /></Suspense>;
};
export const hospitalAdminRoutes = [
  { path: 'logout', element: null },
  { index: true, element: null },
  {
    path: 'staff',
    element: Page(() => import('../pages/staff-management/StaffManagementPage')),
  },
  { path: 'clinical-configuration', element: <Navigate replace to="/hospital-admin/clinical-configuration/laboratory" /> },
  {
    path: 'clinical-configuration/:module',
    element: Page(() => import('../pages/clinical-config/ClinicalConfigurationPage')),
  },
  {
    path: 'ward-room-bed',
    element: Page(() => import('../pages/ward-room-bed/WardRoomBedPage')),
  },
  { path: 'notifications', element: Page(() => import('../pages/notifications/NotificationsPage')) },
  { path: 'notifications/:id', element: Page(() => import('../pages/notifications/NotificationDetailsPage')) },
  {
    path: 'profile',
    element: Page(() => import('../pages/profile/MyProfilePage')),
  },
];
