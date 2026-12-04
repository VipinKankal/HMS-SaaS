export const HOSPITAL_PROFILE_ROLE_CODES = Object.freeze([
  'HOSPITAL_OWNER',
  'HOSPITAL_ADMIN',
  'RECEPTIONIST',
  'DOCTOR',
  'LABORATORY_STAFF',
  'RADIOLOGY_STAFF',
]);

export const PROFILE_ROLE_CONFIG = Object.freeze({
  HOSPITAL_OWNER: {
    roleName: 'Hospital Owner',
    allowedSections: ['personal', 'contact', 'hospital', 'ownership', 'account', 'security', 'preferences'],
  },
  HOSPITAL_ADMIN: {
    roleName: 'Hospital Admin',
    allowedSections: ['personal', 'contact', 'employment', 'hospital', 'account', 'security', 'preferences'],
  },
  RECEPTIONIST: {
    roleName: 'Receptionist',
    allowedSections: ['personal', 'contact', 'employment', 'hospital', 'account', 'security', 'preferences'],
  },
  DOCTOR: {
    roleName: 'Doctor',
    allowedSections: ['personal', 'contact', 'employment', 'hospital', 'account', 'security', 'preferences'],
  },
  LABORATORY_STAFF: {
    roleName: 'Laboratory Staff',
    allowedSections: ['personal', 'contact', 'employment', 'hospital', 'account', 'security', 'preferences'],
  },
  RADIOLOGY_STAFF: {
    roleName: 'Radiology Staff',
    allowedSections: ['personal', 'contact', 'employment', 'hospital', 'account', 'security', 'preferences'],
  },
});
