export const STAFF_ROLES = {
  DOCTOR: 'Doctor', ACCOUNTANT: 'Accountant', RECEPTIONIST: 'Receptionist',
  LAB_TECHNICIAN: 'Laboratory Staff', RADIOLOGIST: 'Radiologist',
};

const field = (key, label, options, required = false, type = 'text') => ({ key, label, options, required, type });
const qualification = field('qualification', 'Qualification', null, true);
const experience = field('experienceYears', 'Years of experience', null, false, 'number');
const registration = [
  field('registrationNumber', 'Medical registration number', null, true),
  field('medicalCouncil', 'Medical council / issuing authority', null, true),
  field('registrationJurisdiction', 'Registration jurisdiction', null, true),
];
export const PROFESSIONAL_FIELDS = {
  DOCTOR: [...registration, qualification, field('specialization', 'Specialization', null, true), experience,
    field('designation', 'Designation', ['Consultant', 'Senior Consultant', 'Resident Doctor', 'Visiting Consultant'], true),
    field('consultationModes', 'Consultation modes', ['OPD', 'IPD'], false, 'multi')],
  ACCOUNTANT: [qualification, { ...experience, label: 'Finance experience (years)' },
    field('designation', 'Designation', ['Accountant', 'Senior Accountant', 'Billing Accountant'], true)],
  RECEPTIONIST: [qualification, experience,
    field('designation', 'Designation', ['Receptionist', 'Senior Receptionist'], true),
    field('languages', 'Languages known', ['English', 'Hindi', 'Bengali', 'Tamil', 'Telugu', 'Marathi', 'Other'], false, 'multi'),
    field('assignedDesk', 'Assigned desk', ['OPD Reception', 'Patient Registration', 'Appointment Desk', 'IPD Admission Desk'])],
  LAB_TECHNICIAN: [field('qualification', 'Qualification', ['DMLT', 'BMLT', 'MLT', 'Other approved qualification'], true),
    field('registrationNumber', 'Professional registration number'), field('medicalCouncil', 'Issuing authority (if registered)'),
    field('registrationJurisdiction', 'Registration jurisdiction (if registered)'),
    field('laboratorySection', 'Laboratory section', ['Hematology', 'Biochemistry', 'Microbiology', 'Pathology', 'Clinical Laboratory']),
    field('specialization', 'Technical specialization'), experience,
    field('designation', 'Designation', ['Lab Technician', 'Senior Lab Technician', 'Lab Supervisor'], true)],
  RADIOLOGIST: [...registration, qualification, field('specialization', 'Radiology specialization', null, true), experience,
    field('designation', 'Designation', ['Radiologist', 'Senior Radiologist', 'Consultant Radiologist'], true),
    field('imagingExpertise', 'Imaging expertise', ['X-Ray', 'CT Scan', 'MRI', 'Ultrasound', 'Mammography'], false, 'multi')],
};

export const EMPTY_STAFF = {
  firstName: '', lastName: '', email: '', phone: '', roleCode: '', departmentId: '', shiftDefinitionId: '',
  professionalDetails: { employmentType: 'FULL_TIME' },
};

export function validateStaff(form, step) {
  const errors = {};
  if (step === 0) {
    for (const key of ['firstName', 'lastName', 'email', 'phone', 'roleCode']) {
      if (!form[key]?.trim()) errors[key] = 'This field is required.';
    }
    for (const key of ['firstName', 'lastName']) {
      if ((form[key] || '').length > 100) errors[key] = 'Use at most 100 characters.';
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim()) || form.email.length > 255) errors.email = 'Enter a valid email address.';
    if (!/^\+[1-9][0-9]{6,14}$/.test(form.phone.trim())) errors.phone = 'Use international format, for example +919876543210.';
    const dob = form.professionalDetails.dateOfBirth;
    if (dob && (!Number.isFinite(Date.parse(dob)) || dob >= new Date().toLocaleDateString('en-CA'))) errors.dateOfBirth = 'Enter a date before today.';
  }
  if (step === 1) {
    for (const item of PROFESSIONAL_FIELDS[form.roleCode] || []) {
      const value = form.professionalDetails[item.key];
      if (item.required && !String(value || '').trim()) errors[item.key] = 'This field is required.';
      if (String(value || '').length > (['qualification', 'imagingExpertise', 'languages'].includes(item.key) ? 300 : item.key === 'specialization' ? 200 : 100)) errors[item.key] = 'This value is too long.';
    }
    const years = form.professionalDetails.experienceYears;
    if (years !== undefined && years !== '' && (!Number.isFinite(Number(years)) || Number(years) < 0 || Number(years) > 80)) errors.experienceYears = 'Enter a number from 0 to 80.';
    const registrationNumber = form.professionalDetails.registrationNumber;
    if (registrationNumber && !/^[\p{L}\p{N}][\p{L}\p{N} /.-]{1,99}$/u.test(registrationNumber.trim())) errors.registrationNumber = 'Enter a valid registration number.';
    if (registrationNumber) {
      for (const key of ['medicalCouncil', 'registrationJurisdiction']) {
        if (!form.professionalDetails[key]?.trim()) errors[key] = 'Required for a registered professional.';
      }
    }
  }
  if (step === 2 && !form.professionalDetails.employmentType) errors.employmentType = 'Select employment type.';
  return errors;
}

export function staffPayload(form, branchId, requestKey, sendInvitation) {
  const professionalDetails = Object.fromEntries(Object.entries(form.professionalDetails)
    .filter(([, value]) => value !== '' && value != null)
    .map(([key, value]) => [key, typeof value === 'string' ? value.trim() : value]));
  if (professionalDetails.experienceYears != null) professionalDetails.experienceYears = Number(professionalDetails.experienceYears);
  return { firstName: form.firstName.trim(), lastName: form.lastName.trim(), email: form.email.trim().toLowerCase(),
    phone: form.phone.trim(), roleCode: form.roleCode, branchId, departmentId: form.departmentId || undefined,
    shiftDefinitionId: form.shiftDefinitionId || undefined, professionalDetails, requestKey, sendInvitation };
}
