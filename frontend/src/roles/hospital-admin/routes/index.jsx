import { lazy, Suspense } from 'react';
import { Skeleton } from '@mui/material';
import { Navigate, useNavigate, useOutletContext } from 'react-router-dom';

const Page = (load) => {
  const Component = lazy(load);
  return <Suspense fallback={<Skeleton height={260} />}><Component /></Suspense>;
};

function NotificationsRoute() {
  const navigate = useNavigate();
  const { notifications, setNotifications } = useOutletContext();
  const Component = lazy(async () => {
    const module = await import('../pages/notifications/hospital-admin-notifications');
    return { default: module.HospitalAdminNotifications };
  });
  return (
    <Suspense fallback={<Skeleton height={260} />}>
      <Component
        notifications={notifications}
        setNotifications={setNotifications}
        onNavigate={(destination) => navigate(
          destination === 'radiology'
            ? '/hospital-admin/clinical-configuration/radiology'
            : `/hospital-admin/${destination}`
        )}
      />
    </Suspense>
  );
}

export const hospitalAdminRoutes = [
  { path: 'logout', element: null },
  { index: true, element: null },
  {
    path: 'notifications',
    element: <NotificationsRoute />,
  },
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
  {
    path: 'profile',
    element: Page(() => import('../pages/profile/MyProfilePage')),
  },
];
