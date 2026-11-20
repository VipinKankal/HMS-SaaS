export const hospitalAdminNavigation = [
  { key: 'dashboard', title: 'Dashboard', path: '/hospital-admin' },
  { key: 'staff-management', title: 'Staff Management', path: '/hospital-admin/staff' },
  {
    key: 'clinical-operations',
    title: 'Clinical Operations',
    children: [
      { key: 'laboratory', title: 'Laboratory Management', path: '/hospital-admin/clinical-configuration/laboratory' },
      { key: 'radiology', title: 'Radiology Services', path: '/hospital-admin/clinical-configuration/radiology' },
    ],
  },
  {
    key: 'facilities',
    title: 'Facilities',
    children: [
      { key: 'packages', title: 'IPD Packages', path: '/hospital-admin/clinical-configuration/ipd-packages' },
      { key: 'ward-room-bed', title: 'Ward / Room / Bed', path: '/hospital-admin/ward-room-bed' },
    ],
  },
  { key: 'profile', title: 'My Profile', path: '/hospital-admin/profile', permission: null },
  { key: 'notifications', title: 'Notifications', path: '/hospital-admin/notifications', permission: null },
  { key: 'logout', title: 'Logout', path: '/hospital-admin/logout', permission: null },
];
