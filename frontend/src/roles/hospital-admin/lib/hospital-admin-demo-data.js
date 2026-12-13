export const hospitalAdminBranch = {
  name: 'Northfield Main Branch',
  code: 'BR-001',
  hospitalName: 'Northfield Community Hospital',
  hospitalId: 'HSP-2401',
  status: 'Active',
  address: 'Northfield, California',
  department: 'Administration',
  workUnit: 'Hospital Operations',
  reportingManager: 'Hospital Owner',
};

export const initialAdminNotifications = [
  {
    id: 'notice-001',
    category: 'Staff',
    title: 'Staff profile updated',
    message: 'A staff profile in your branch was updated.',
    createdAt: '2026-11-19T08:50:00',
    read: false,
    destination: 'staff',
  },
  {
    id: 'notice-002',
    category: 'Services',
    title: 'Service configuration changed',
    message: 'A configured radiology service was updated for this branch.',
    createdAt: '2026-11-18T15:12:00',
    read: false,
    destination: 'radiology',
  },
];

export const authorizedBranchPreview = [hospitalAdminBranch];
