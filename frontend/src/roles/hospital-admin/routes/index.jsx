import { lazy, Suspense } from 'react';
import { Skeleton } from '@mui/material';
import { Navigate, useLocation } from 'react-router-dom';

import { canonicalCatalogPath } from '../constants/catalogRoutes';

const Page0 = lazy(() => import('../pages/dashboard/DashboardPage'));
const Page1 = lazy(() => import('../pages/staff-onboarding/StaffOnboardingPage'));
const Page2 = lazy(() => import('../pages/staff-directory/StaffDirectoryPage'));
const Page3 = lazy(() => import('../pages/invitations/InvitationsPage'));
const Page4 = lazy(() => import('../pages/access-control/AccessControlPage'));
const Page5 = lazy(() => import('../pages/duty-shifts/DutyShiftsPage'));
const Page6 = lazy(() => import('../pages/staff-documents/StaffDocumentsPage'));
const Page7 = lazy(() => import('../pages/onboarding-checklist/OnboardingChecklistPage'));
const Page8 = lazy(() => import('../pages/activity-audit/ActivityAuditPage'));
const Page9 = lazy(() => import('../pages/notifications/NotificationsPage'));
const PendingTasksReview = lazy(() => import('../pages/pending-tasks/PendingTasksReviewPage'));
const Page10 = lazy(() => import('../pages/staff-onboarding/AddStaffPage'));
const Page11 = lazy(() => import('../pages/staff-directory/EditStaffPage'));
const Page12 = lazy(() => import('../pages/access-control/ManageAccessPage'));
const Page13 = lazy(() => import('../pages/staff-directory/ChangeRolePage'));
const Page14 = lazy(() => import('../pages/duty-shifts/AssignShiftPage'));
const Page15 = lazy(() => import('../pages/duty-shifts/EditShiftPage'));
const Page16 = lazy(() => import('../pages/staff-documents/UploadDocumentPage'));
const Page17 = lazy(() => import('../pages/staff-documents/VerifyDocumentPage'));
const Page18 = lazy(() => import('../pages/onboarding-checklist/EditChecklistPage'));
const Page19 = lazy(() => import('../pages/profile-security/ChangePasswordPage'));
const Page20 = lazy(() => import('../pages/duty-shifts/AddShiftDefinitionPage'));
const Page21 = lazy(() => import('../pages/staff-directory/StaffProfilePage'));
const Page22 = lazy(() => import('../pages/staff-onboarding/OnboardingDetailsPage'));
const Page23 = lazy(() => import('../pages/invitations/InvitationDetailsPage'));
const Page24 = lazy(() => import('../pages/access-control/AccessDetailsPage'));
const Page25 = lazy(() => import('../pages/duty-shifts/ShiftDetailsPage'));
const Page26 = lazy(() => import('../pages/staff-documents/DocumentDetailsPage'));
const Page27 = lazy(() => import('../pages/onboarding-checklist/ChecklistDetailsPage'));
const Page28 = lazy(() => import('../pages/activity-audit/AuditEventDetailsPage'));
const Page29 = lazy(() => import('../pages/notifications/NotificationDetailsPage'));
const Page30 = lazy(() => import('../pages/profile-security/MyProfilePage'));
const Page31 = lazy(() => import('../pages/operational-catalogs/laboratory/LaboratoryTestsPage'));
const Page32 = lazy(() => import('../pages/operational-catalogs/laboratory/AddLaboratoryTestPage'));
const Page33 = lazy(
  () => import('../pages/operational-catalogs/laboratory/EditLaboratoryTestPage')
);
const Page34 = lazy(
  () => import('../pages/operational-catalogs/laboratory/LaboratoryTestDetailsPage')
);
const Page35 = lazy(() => import('../pages/operational-catalogs/radiology/RadiologyServicesPage'));
const Page36 = lazy(
  () => import('../pages/operational-catalogs/radiology/AddRadiologyServicePage')
);
const Page37 = lazy(
  () => import('../pages/operational-catalogs/radiology/EditRadiologyServicePage')
);
const Page38 = lazy(
  () => import('../pages/operational-catalogs/radiology/RadiologyServiceDetailsPage')
);
const Page39 = lazy(() => import('../pages/operational-catalogs/wards/WardsPage'));
const Page40 = lazy(() => import('../pages/operational-catalogs/wards/AddWardPage'));
const Page41 = lazy(() => import('../pages/operational-catalogs/wards/EditWardPage'));
const Page42 = lazy(() => import('../pages/operational-catalogs/wards/WardDetailsPage'));
const Page43 = lazy(() => import('../pages/operational-catalogs/rooms/RoomsPage'));
const Page44 = lazy(() => import('../pages/operational-catalogs/rooms/AddRoomPage'));
const Page45 = lazy(() => import('../pages/operational-catalogs/rooms/EditRoomPage'));
const Page46 = lazy(() => import('../pages/operational-catalogs/rooms/RoomDetailsPage'));
const Page47 = lazy(() => import('../pages/operational-catalogs/beds/BedsPage'));
const Page48 = lazy(() => import('../pages/operational-catalogs/beds/AddBedPage'));
const Page49 = lazy(() => import('../pages/operational-catalogs/beds/EditBedPage'));
const Page50 = lazy(() => import('../pages/operational-catalogs/beds/BedDetailsPage'));
const Page51 = lazy(() => import('../pages/operational-catalogs/ipd-packages/IPDPackagesPage'));
const Page52 = lazy(() => import('../pages/operational-catalogs/ipd-packages/AddIPDPackagePage'));
const Page53 = lazy(() => import('../pages/operational-catalogs/ipd-packages/EditIPDPackagePage'));
const Page54 = lazy(
  () => import('../pages/operational-catalogs/ipd-packages/IPDPackageDetailsPage')
);
const EditMyProfile = lazy(() => import('../pages/profile-security/EditMyProfilePage'));
const existingRoutes = [
  {
    path: 'profile/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <EditMyProfile />
      </Suspense>
    ),
  },
  {
    path: 'dashboard',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page0 />
      </Suspense>
    ),
  },
  {
    index: true,
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page0 />
      </Suspense>
    ),
  },
  {
    path: 'onboarding',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page1 />
      </Suspense>
    ),
  },
  {
    path: 'staff',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page2 />
      </Suspense>
    ),
  },
  {
    path: 'invitations',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page3 />
      </Suspense>
    ),
  },
  {
    path: 'access',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page4 />
      </Suspense>
    ),
  },
  {
    path: 'shifts',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page5 />
      </Suspense>
    ),
  },
  {
    path: 'documents',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page6 />
      </Suspense>
    ),
  },
  {
    path: 'checklists',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page7 />
      </Suspense>
    ),
  },
  {
    path: 'audit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page8 />
      </Suspense>
    ),
  },
  {
    path: 'notifications',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page9 />
      </Suspense>
    ),
  },
  {
    path: 'staff/add',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page10 />
      </Suspense>
    ),
  },
  {
    path: 'staff/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page11 />
      </Suspense>
    ),
  },
  {
    path: 'access/:id/manage',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page12 />
      </Suspense>
    ),
  },
  {
    path: 'staff/:id/role',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page13 />
      </Suspense>
    ),
  },
  {
    path: 'shifts/assign',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page14 />
      </Suspense>
    ),
  },
  {
    path: 'shifts/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page15 />
      </Suspense>
    ),
  },
  {
    path: 'documents/upload',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page16 />
      </Suspense>
    ),
  },
  {
    path: 'documents/:id/verify',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page17 />
      </Suspense>
    ),
  },
  {
    path: 'checklists/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page18 />
      </Suspense>
    ),
  },
  {
    path: 'profile/password',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page19 />
      </Suspense>
    ),
  },
  {
    path: 'shifts/definitions/add',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page20 />
      </Suspense>
    ),
  },
  {
    path: 'staff/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page21 />
      </Suspense>
    ),
  },
  {
    path: 'onboarding/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page22 />
      </Suspense>
    ),
  },
  {
    path: 'invitations/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page23 />
      </Suspense>
    ),
  },
  {
    path: 'access/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page24 />
      </Suspense>
    ),
  },
  {
    path: 'shifts/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page25 />
      </Suspense>
    ),
  },
  {
    path: 'documents/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page26 />
      </Suspense>
    ),
  },
  {
    path: 'checklists/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page27 />
      </Suspense>
    ),
  },
  {
    path: 'audit/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page28 />
      </Suspense>
    ),
  },
  {
    path: 'notifications/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page29 />
      </Suspense>
    ),
  },
  {
    path: 'profile',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page30 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/laboratory',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page31 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/laboratory/add',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page32 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/laboratory/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page33 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/laboratory/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page34 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/radiology',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page35 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/radiology/add',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page36 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/radiology/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page37 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/radiology/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page38 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/wards',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page39 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/wards/add',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page40 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/wards/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page41 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/wards/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page42 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/rooms',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page43 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/rooms/add',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page44 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/rooms/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page45 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/rooms/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page46 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/beds',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page47 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/beds/add',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page48 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/beds/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page49 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/beds/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page50 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/ipd-packages',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page51 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/ipd-packages/add',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page52 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/ipd-packages/:id/edit',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page53 />
      </Suspense>
    ),
  },
  {
    path: 'catalogs/ipd-packages/:id',
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page54 />
      </Suspense>
    ),
  },
];

function LegacyCatalogRedirect() {
  const location = useLocation();
  return (
    <Navigate
      replace
      to={
        (canonicalCatalogPath(location.pathname) === location.pathname
          ? '/hospital-admin/laboratory-radiology/laboratory'
          : canonicalCatalogPath(location.pathname)) +
        location.search +
        location.hash
      }
    />
  );
}
const ActionCenter = lazy(() => import('../pages/action-center/ActionCenterPage'));
const ActionDetails = lazy(() => import('../pages/action-center/ActionDetailsPage'));
const DepartmentChange = lazy(() => import('../pages/staff-directory/StaffDepartmentChangePage'));
const BulkStaff = lazy(() => import('../pages/staff-onboarding/BulkStaffOnboardingPage'));
const BulkCatalog = lazy(() => import('../pages/operational-catalogs/bulk/BulkCatalogPage'));
const canonicalRoutes = existingRoutes
  .filter((route) => route.path !== 'catalogs')
  .map((route) =>
    route.path?.startsWith('catalogs/')
      ? {
          ...route,
          path: canonicalCatalogPath('/hospital-admin/' + route.path).replace(
            '/hospital-admin/',
            ''
          ),
        }
      : route
  );
export const hospitalAdminRoutes = [
  { path: 'logout', element: null },
  ...canonicalRoutes,
  { path: 'pending-tasks', element: <Suspense fallback={<Skeleton height={260} />}><PendingTasksReview /></Suspense> },
  ...[
    ['onboarding/bulk', BulkStaff],
    ...[
      'laboratory-radiology/laboratory',
      'laboratory-radiology/radiology',
      'ward-room-bed/wards',
      'ward-room-bed/rooms',
      'ward-room-bed/beds',
      'ipd-packages',
    ].map((path) => [path + '/bulk', BulkCatalog]),
    ['action-center', ActionCenter],
    ['action-center/:id', ActionDetails],
    ['staff/:id/department', DepartmentChange],
  ].map(([path, Page]) => ({
    path,
    element: (
      <Suspense fallback={<Skeleton height={260} />}>
        <Page />
      </Suspense>
    ),
  })),
  {
    path: 'laboratory-radiology',
    element: <Navigate replace to="/hospital-admin/laboratory-radiology/laboratory" />,
  },
  { path: 'ward-room-bed', element: <Navigate replace to="/hospital-admin/ward-room-bed/wards" /> },
  {
    path: 'catalogs',
    element: <Navigate replace to="/hospital-admin/laboratory-radiology/laboratory" />,
  },
  { path: 'catalogs/*', element: <LegacyCatalogRedirect /> },
];
