import { z } from 'zod';

export const staffRoles = ['DOCTOR', 'RECEPTIONIST', 'LABORATORY_STAFF', 'RADIOLOGY_STAFF'];
const optionalText = (max = 1000) => z.string().trim().max(max).optional().or(z.literal(''));
export const commonStaffFields = [
  ['roleCode', 'Staff Role', 'role'],
  ['fullName', 'Full Name', 'text'],
  ['email', 'Email', 'email'],
  ['phone', 'Mobile Number', 'tel'],
  ['gender', 'Gender', 'gender'],
  ['dateOfBirth', 'Date of Birth', 'date'],
  ['joiningDate', 'Joining Date', 'date'],
  ['branchId', 'Assigned Branch', 'branch'],
  ['departmentId', 'Department', 'department'],
  ['employmentType', 'Employment Type', 'employment'],
  ['photo', 'Staff Photo', 'photo'],
  ['notes', 'Additional Notes', 'textarea'],
  ['employeeCode', 'Employee / Staff Code', 'generated'],
  ['reportingManager', 'Reporting Manager', 'manager'],
  ['workUnit', 'Work Unit / Location', 'workUnit'],
  ['emergencyContact', 'Emergency Contact Number', 'tel'],
];
const professional = [
  ['qualification', 'Qualification', 'text'],
  ['designation', 'Designation', 'text'],
];
const medical = [
  ['registrationNumber', 'Medical Registration Number', 'text'],
  ['medicalCouncil', 'Medical Council', 'text'],
  ['registrationJurisdiction', 'Registration Jurisdiction', 'text'],
];
export const roleFields = {
  DOCTOR: [
    ['specialization', 'Specialization', 'text'],
    ...medical,
    ...professional,
    ['experienceYears', 'Years of Experience', 'number'],
    ['shiftDefinitionId', 'Preferred Shift', 'shift'],
    ['certificate', 'Professional Certificate', 'file'],
    ['licenseExpiry', 'License Expiry', 'date'],
    ['consultationModes', 'Consultation Modes', 'text'],
  ],
  RECEPTIONIST: [
    ['assignedDesk', 'Reception Counter / Desk', 'text'],
    ...professional,
    ['shiftDefinitionId', 'Preferred Shift', 'shift'],
    ['deskDate', 'Desk Assignment Date', 'date'],
    ['appointmentDeskAssignment', 'Appointment Desk Assignment', 'deskAssignment'],
    ['appointmentAccess', 'Appointment Access', 'indicator'],
  ],
  LABORATORY_STAFF: [
    ['laboratorySection', 'Laboratory Section', 'text'],
    ...professional,
    ['experienceYears', 'Experience', 'number'],
    ['shiftDefinitionId', 'Preferred Shift', 'shift'],
    ['certificate', 'Laboratory Certification', 'file'],
    ['licenseExpiry', 'Certification Expiry', 'date'],
    ['labAccess', 'Laboratory Access', 'indicator'],
  ],
  RADIOLOGY_STAFF: [
    ['specialization', 'Radiology Specialization', 'text'],
    ...medical,
    ...professional,
    ['imagingExpertise', 'Modality Expertise', 'text'],
    ['experienceYears', 'Experience', 'number'],
    ['shiftDefinitionId', 'Preferred Shift', 'shift'],
    ['certificate', 'Professional Certificate', 'file'],
    ['licenseExpiry', 'License Expiry', 'date'],
    ['reportingAccess', 'Reporting Access', 'indicator'],
  ],
};
export const basicStaffSchema = z.object({
  notes: optionalText(),
  reportingManager: optionalText(),
  workUnit: optionalText(100),
  emergencyContact: optionalText(30),
  photo: z.any().optional(),
  roleCode: z.enum(staffRoles),
  fullName: z
    .string()
    .trim()
    .min(3)
    .max(201)
    .refine((value) => value.split(/\s+/).length >= 2, 'Enter first and last name.'),
  email: z.string().email().max(255),
  phone: optionalText(30).refine(
    (value) => !value || /^\+?[\d ()-]{7,30}$/.test(value),
    'Enter a valid phone number.'
  ),
  branchId: z.string().uuid(),
  departmentId: z.union([z.string().uuid(), z.literal('')]),
  gender: z.enum(['', 'FEMALE', 'MALE', 'OTHER', 'UNDISCLOSED']),
  dateOfBirth: optionalText().refine(
    (value) => !value || (Number.isFinite(Date.parse(value)) && new Date(value) < new Date()),
    'Choose a past date.'
  ),
  joiningDate: optionalText(),
  employmentType: z.enum(['FULL_TIME', 'PART_TIME', 'CONTRACT', 'VISITING']),
});
export const staffSchema = basicStaffSchema
  .extend({
    appointmentDeskAssignment: optionalText(100),
    billingAssignment: optionalText(100),
    certificate: z.any().optional(),
    licenseExpiry: optionalText(),
    deskDate: optionalText(),
    financeWorkUnit: optionalText(100),
    qualification: z.string().trim().min(1).max(300),
    designation: z.string().trim().min(1).max(100),
    registrationNumber: optionalText(100),
    medicalCouncil: optionalText(100),
    registrationJurisdiction: optionalText(100),
    specialization: optionalText(200),
    experienceYears: z.union([z.literal(''), z.coerce.number().min(0).max(80)]),
    assignedDesk: optionalText(100),
    laboratorySection: optionalText(100),
    imagingExpertise: optionalText(300),
    consultationModes: optionalText(100),
    shiftDefinitionId: z.union([z.string().uuid(), z.literal('')]),
  })
  .superRefine((value, ctx) => {
    if (['DOCTOR', 'RADIOLOGY_STAFF'].includes(value.roleCode))
      for (const name of ['registrationNumber', 'medicalCouncil', 'registrationJurisdiction'])
        if (!value[name]?.trim())
          ctx.addIssue({
            code: 'custom',
            path: [name],
            message: 'Required for this professional role.',
          });
  });
export function buildStaffPayload(values, requestKey) {
  const value = staffSchema.parse(values);
  const names = value.fullName.trim().split(/\s+/);
  const lastName = names.pop();
  const firstName = names.shift();
  const permitted = new Set(roleFields[value.roleCode].map(([name]) => name));
  const professionalDetails = {
    qualification: value.qualification,
    designation: value.designation,
    employmentType: value.employmentType,
    gender: value.gender || null,
    dateOfBirth: value.dateOfBirth || null,
    joiningDate: value.joiningDate || null,
  };
  for (const field of [
    'registrationNumber',
    'medicalCouncil',
    'registrationJurisdiction',
    'specialization',
    'experienceYears',
    'assignedDesk',
    'laboratorySection',
    'imagingExpertise',
    'consultationModes',
  ])
    if (permitted.has(field) && value[field] !== '' && value[field] != null)
      professionalDetails[field] = value[field];
  return {
    firstName,
    middleName: names.join(' ') || null,
    lastName,
    email: value.email,
    phone: value.phone || null,
    roleCode: value.roleCode,
    branchId: value.branchId,
    departmentId: value.departmentId || null,
    shiftDefinitionId: value.shiftDefinitionId || null,
    sendInvitation: true,
    requestKey,
    professionalDetails,
    demoDetails: {
      notes: values.notes || '',
      reportingManager: values.reportingManager || '',
      workUnit: values.workUnit || values.financeWorkUnit || '',
      emergencyContact: values.emergencyContact || '',
      licenseExpiry: values.licenseExpiry || null,
      deskDate: values.deskDate || null,
      appointmentDeskAssignment: values.appointmentDeskAssignment || null,
      billingAssignment: values.billingAssignment || null,
    },
  };
}
