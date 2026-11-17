export const hospitalAdminNavigation = [
  {
    key: 'create-services',
    title: 'Create Services',
    children: [
      { title: 'Laboratory', path: '/hospital-admin/laboratory-tests' },
      { title: 'Radiology Services', path: '/hospital-admin/radiology-services' },
      { title: 'IPD Packages', path: '/hospital-admin/ipd-packages' },
      { title: 'Ward / Room / Bed', path: '/hospital-admin/ward-room-bed' },
    ],
  },
  { key: 'notifications', title: 'Notifications', path: '/hospital-admin/notifications', permission: null },
  { key: 'profile', title: 'Profile & Security', path: '/hospital-admin/profile', permission: null },
  { key: 'logout', title: 'Logout', path: '/hospital-admin/logout', permission: null },
];
