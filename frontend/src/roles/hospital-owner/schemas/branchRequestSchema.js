import { z } from 'zod';

export const branchTypes = ['Additional Branch', 'Specialty Branch', 'Clinic / OPD Center'];
export const branchCategories = ['Hospital', 'Clinic', 'Diagnostic Center'];
export const states = [
  'Andaman and Nicobar Islands',
  'Andhra Pradesh',
  'Arunachal Pradesh',
  'Assam',
  'Bihar',
  'Chandigarh',
  'Chhattisgarh',
  'Dadra and Nagar Haveli and Daman and Diu',
  'Delhi',
  'Goa',
  'Gujarat',
  'Haryana',
  'Himachal Pradesh',
  'Jammu and Kashmir',
  'Jharkhand',
  'Karnataka',
  'Kerala',
  'Ladakh',
  'Lakshadweep',
  'Madhya Pradesh',
  'Maharashtra',
  'Manipur',
  'Meghalaya',
  'Mizoram',
  'Nagaland',
  'Odisha',
  'Puducherry',
  'Punjab',
  'Rajasthan',
  'Sikkim',
  'Tamil Nadu',
  'Telangana',
  'Tripura',
  'Uttar Pradesh',
  'Uttarakhand',
  'West Bengal',
];
export const planCatalog = [
  { id: 'basic', name: 'Basic', description: 'Entry-level plan preference for a smaller branch.' },
  { id: 'standard', name: 'Standard', description: 'Plan preference for a growing branch.' },
  { id: 'premium', name: 'Premium', description: 'Advanced plan preference for a larger branch.' },
  {
    id: 'enterprise',
    name: 'Enterprise',
    description: 'Plan preference for a complex hospital network.',
  },
];
export const capacityFields = {
  expectedDoctors: 'Expected Doctors',
  expectedStaff: 'Expected Staff',
  expectedDailyPatients: 'Expected Daily Patients',
  expectedMonthlyVisits: 'Expected Monthly Visits',
};
export const facilityFields = {
  opd: 'OPD Facility',
  ipd: 'IPD Facility',
  emergency: 'Emergency Services',
  laboratory: 'Laboratory Facility',
  radiology: 'Radiology Facility',
  operationTheatre: 'Operation Theatre',
};
export const defaultValues = {
  branchName: '',
  branchType: '',
  branchCategory: '',
  branchEmail: '',
  contactNumber: '',
  fullAddress: '',
  city: '',
  state: '',
  pinCode: '',
  expectedDoctors: '',
  expectedStaff: '',
  expectedDailyPatients: '',
  expectedMonthlyVisits: '',
  opd: true,
  ipd: false,
  emergency: false,
  laboratory: false,
  radiology: false,
  operationTheatre: false,
  preferredPlan: '',
};
const text = (max) =>
  z.string().trim().min(1, 'This field is required.').max(max, `Use at most ${max} characters.`);
const number = z
  .string()
  .refine(
    (value) =>
      value === '' ||
      (/^\d+$/.test(value) && Number.isSafeInteger(Number(value)) && Number(value) <= 2147483647),
    'Enter a non-negative whole number up to 2,147,483,647.'
  );
export const branchRequestSchema = z.object({
  branchName: text(200),
  branchType: z.enum(branchTypes, { error: 'Select a branch type.' }),
  branchCategory: z.enum(branchCategories, { error: 'Select a branch category.' }),
  branchEmail: z
    .string()
    .trim()
    .max(255)
    .refine(
      (value) => !value || z.email().safeParse(value).success,
      'Enter a valid email address.'
    ),
  contactNumber: text(30).refine(
    (value) =>
      /^\+?[\d\s()-]+$/.test(value) &&
      value.replace(/\D/g, '').length >= 10 &&
      value.replace(/\D/g, '').length <= 15,
    'Enter a valid phone number with 10 to 15 digits.'
  ),
  fullAddress: text(255),
  city: text(100),
  state: z.enum(states, { error: 'Select a state or union territory.' }),
  pinCode: z.string().regex(/^[1-9]\d{5}$/, 'Enter a valid 6-digit Indian PIN code.'),
  ...Object.fromEntries(Object.keys(capacityFields).map((key) => [key, number])),
  ...Object.fromEntries(Object.keys(facilityFields).map((key) => [key, z.boolean()])),
  preferredPlan: z.enum(
    planCatalog.map((plan) => plan.id),
    { error: 'Select a preferred subscription plan.' }
  ),
});
export const stepFields = [
  Object.keys(defaultValues).slice(0, 9),
  Object.keys(defaultValues).slice(9, 19),
  ['preferredPlan'],
];
export function validateDraft(values) {
  return branchRequestSchema
    .partial()
    .safeParse(
      Object.fromEntries(
        Object.entries(values).filter(([key, value]) => key in defaultValues && value !== '')
      )
    );
}
export function validStoredValues(values) {
  return (
    values &&
    Object.keys(defaultValues).every((key) => typeof values[key] === typeof defaultValues[key]) &&
    validateDraft(values).success
  );
}
