import { lazy, Suspense } from 'react';
import { Skeleton } from '@mui/material';
import { Navigate, useLocation } from 'react-router-dom';

import { canonicalCatalogPath } from '../constants/catalogRoutes';

const Page = (load) => {
  const Component = lazy(load);
  return <Suspense fallback={<Skeleton height={260} />}><Component /></Suspense>;
};
const catalogRoutes = [
  ['laboratory-tests', () => import('../pages/operational-catalogs/laboratory/LaboratoryTestsPage')],
  ['laboratory-tests/add', () => import('../pages/operational-catalogs/laboratory/AddLaboratoryTestPage')],
  ['laboratory-tests/:id/edit', () => import('../pages/operational-catalogs/laboratory/EditLaboratoryTestPage')],
  ['laboratory-tests/:id', () => import('../pages/operational-catalogs/laboratory/LaboratoryTestDetailsPage')],
  ['radiology-services', () => import('../pages/operational-catalogs/radiology/RadiologyServicesPage')],
  ['radiology-services/add', () => import('../pages/operational-catalogs/radiology/AddRadiologyServicePage')],
  ['radiology-services/:id/edit', () => import('../pages/operational-catalogs/radiology/EditRadiologyServicePage')],
  ['radiology-services/:id', () => import('../pages/operational-catalogs/radiology/RadiologyServiceDetailsPage')],
  ['ward-room-bed/wards', () => import('../pages/operational-catalogs/wards/WardsPage')],
  ['ward-room-bed/wards/add', () => import('../pages/operational-catalogs/wards/AddWardPage')],
  ['ward-room-bed/wards/:id/edit', () => import('../pages/operational-catalogs/wards/EditWardPage')],
  ['ward-room-bed/wards/:id', () => import('../pages/operational-catalogs/wards/WardDetailsPage')],
  ['ward-room-bed/rooms', () => import('../pages/operational-catalogs/rooms/RoomsPage')],
  ['ward-room-bed/rooms/add', () => import('../pages/operational-catalogs/rooms/AddRoomPage')],
  ['ward-room-bed/rooms/:id/edit', () => import('../pages/operational-catalogs/rooms/EditRoomPage')],
  ['ward-room-bed/rooms/:id', () => import('../pages/operational-catalogs/rooms/RoomDetailsPage')],
  ['ward-room-bed/beds', () => import('../pages/operational-catalogs/beds/BedsPage')],
  ['ward-room-bed/beds/add', () => import('../pages/operational-catalogs/beds/AddBedPage')],
  ['ward-room-bed/beds/:id/edit', () => import('../pages/operational-catalogs/beds/EditBedPage')],
  ['ward-room-bed/beds/:id', () => import('../pages/operational-catalogs/beds/BedDetailsPage')],
  ['ipd-packages', () => import('../pages/operational-catalogs/ipd-packages/IPDPackagesPage')],
  ['ipd-packages/add', () => import('../pages/operational-catalogs/ipd-packages/AddIPDPackagePage')],
  ['ipd-packages/:id/edit', () => import('../pages/operational-catalogs/ipd-packages/EditIPDPackagePage')],
  ['ipd-packages/:id', () => import('../pages/operational-catalogs/ipd-packages/IPDPackageDetailsPage')],
];
const catalogBulkPaths = [
  'laboratory-tests', 'radiology-services', 'ward-room-bed/wards',
  'ward-room-bed/rooms', 'ward-room-bed/beds', 'ipd-packages',
];

function LegacyCatalogRedirect() {
  const location = useLocation();
  const path = canonicalCatalogPath(location.pathname);
  return <Navigate replace to={(path === location.pathname ? '/hospital-admin/laboratory-tests' : path) + location.search + location.hash} />;
}

export const hospitalAdminRoutes = [
  { path: 'logout', element: null },
  { index: true, element: <Navigate replace to="/hospital-admin/services-dashboard" /> },
  { path: 'dashboard', element: Page(() => import('../pages/services/ServicesDashboardPage')) },
  { path: 'services-dashboard', element: Page(() => import('../pages/services/ServicesDashboardPage')) },
  { path: 'create-service', element: Page(() => import('../pages/services/CreateServicePage')) },
  ...catalogRoutes.map(([path, load]) => ({ path, element: Page(load) })),
  ...catalogBulkPaths.map((path) => ({
    path: path + '/bulk',
    element: Page(() => import('../pages/operational-catalogs/bulk/BulkCatalogPage')),
  })),
  { path: 'notifications', element: Page(() => import('../pages/notifications/NotificationsPage')) },
  { path: 'notifications/:id', element: Page(() => import('../pages/notifications/NotificationDetailsPage')) },
  { path: 'profile', element: Page(() => import('../pages/profile-security/MyProfilePage')) },
  { path: 'profile/edit', element: Page(() => import('../pages/profile-security/EditMyProfilePage')) },
  { path: 'profile/password', element: Page(() => import('../pages/profile-security/ChangePasswordPage')) },
  { path: 'staff', element: Page(() => import('../pages/staff/StaffListPage')) },
  { path: 'staff/add', element: Page(() => import('../pages/staff/AddStaffPage')) },
  { path: 'staff/:staffId', element: Page(() => import('../pages/staff/StaffProfilePage')) },
  { path: 'staff/:staffId/edit', element: Page(() => import('../pages/staff/EditStaffPage')) },
  { path: 'staff/change-password', element: Page(() => import('../pages/staff/ChangePasswordPage')) },
  { path: 'laboratory-radiology', element: <Navigate replace to="/hospital-admin/laboratory-tests" /> },
  { path: 'ward-room-bed', element: <Navigate replace to="/hospital-admin/ward-room-bed/wards" /> },
  { path: 'catalogs', element: <Navigate replace to="/hospital-admin/laboratory-tests" /> },
  { path: 'catalogs/*', element: <LegacyCatalogRedirect /> },
];
