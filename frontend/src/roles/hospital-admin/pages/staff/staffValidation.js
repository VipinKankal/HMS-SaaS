export const STAFF_ROLES = [
  { value: 'DOCTOR', label: 'Doctor' },
  { value: 'RECEPTIONIST', label: 'Receptionist' },
  { value: 'LABORATORY_STAFF', label: 'Laboratory Staff' },
  { value: 'RADIOLOGY_STAFF', label: 'Radiology Staff' },
];

export const ROLE_FIELDS = {
  DOCTOR: ['qualification', 'specialization', 'registrationNumber', 'medicalCouncil', 'registrationJurisdiction', 'designation'],
  RECEPTIONIST: ['qualification', 'assignedDesk', 'designation'],
  LABORATORY_STAFF: ['qualification', 'laboratorySection', 'designation'],
  RADIOLOGY_STAFF: ['qualification', 'imagingExpertise', 'registrationNumber', 'medicalCouncil', 'designation'],
};

export function validateStaff(values) {
  const errors = {};
  for (const field of ['firstName', 'lastName', 'email', 'phone', 'roleCode', 'qualification', 'designation']) {
    if (!String(values[field] || '').trim()) errors[field] = 'This field is required.';
  }
  if (values.email && !/^\S+@\S+\.\S+$/.test(values.email)) errors.email = 'Enter a valid email address.';
  if (values.phone && !/^\+[1-9][0-9]{6,14}$/.test(values.phone)) errors.phone = 'Use international format, e.g. +919876543210.';
  if (values.dateOfBirth && new Date(values.dateOfBirth) >= new Date()) errors.dateOfBirth = 'Date of birth must be in the past.';
  return errors;
}

export function validatePassword(values) {
  const errors = {};
  if (!values.password || values.password.length < 8) errors.password = 'Use at least 8 characters.';
  if (values.confirmPassword !== values.password) errors.confirmPassword = 'Passwords do not match.';
  return errors;
}
