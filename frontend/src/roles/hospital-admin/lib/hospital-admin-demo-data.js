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

export const hospitalAdminProfileSeed = {
  fullName: 'Avery Morgan',
  gender: 'Prefer not to say',
  dateOfBirth: '1988-06-12',
  email: 'avery.morgan@example.test',
  mobile: '+1 (202) 555-0142',
  alternateMobile: '',
  alternateEmail: '',
  residentialAddress: '',
  emergencyContact: '',
  designation: 'Hospital Administrator',
  employmentType: 'Full-time',
  joiningDate: '2022-04-18',
  preferredLanguage: 'English',
  timeZone: 'Asia/Kolkata',
  dateFormat: 'DD/MM/YYYY',
  accountId: 'ADM-0082',
  accountCreated: '18 Apr 2022',
  lastLogin: 'Today, 09:42 AM',
  accountStatus: 'Active',
  role: 'Hospital Admin',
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
  {
    id: 'notice-003',
    category: 'Profile',
    title: 'Profile information needs attention',
    message: 'Add your residential address and emergency contact to complete the profile preview.',
    createdAt: '2026-11-17T10:30:00',
    read: false,
    destination: 'profile',
  },
  {
    id: 'notice-004',
    category: 'Security',
    title: 'Account security reminder',
    message: 'Review your account security details from My Profile.',
    createdAt: '2026-11-15T12:05:00',
    read: true,
    destination: 'security',
  },
];

export const profileCompletionPreview = {
  percentage: 76,
  missingFields: ['Residential address', 'Emergency contact'],
};

export const authorizedBranchPreview = [hospitalAdminBranch];
