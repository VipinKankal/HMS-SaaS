export const hospitalAdminNavigation = [
  {
    key: 'create-services',
    title: 'Create Services',
    children: [
      { title: 'All Services', path: '/hospital-admin/services-dashboard' },
      { title: 'Laboratory', path: '/hospital-admin/laboratory-tests' },
      { title: 'Radiology', path: '/hospital-admin/radiology-services' },
      { title: 'IPD Package', path: '/hospital-admin/ipd-packages' },
      { title: 'Ward / Room / Bed Management', path: '/hospital-admin/ward-room-bed' },
    ],
  },
  { key: 'notifications', title: 'Notifications', path: '/hospital-admin/notifications', permission: null },
  { key: 'staff', title: 'Staff Management', path: '/hospital-admin/staff', permission: 'USER_VIEW' },
  { key: 'profile', title: 'Profile & Security', path: '/hospital-admin/profile', permission: null },
  { key: 'logout', title: 'Logout', path: '/hospital-admin/logout', permission: null },
];
