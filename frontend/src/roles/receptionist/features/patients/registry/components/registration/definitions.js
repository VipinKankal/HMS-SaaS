'use strict';

export const MAX_DOCUMENT_COUNT = 5;
export const MAX_DOCUMENT_SIZE = 5 * 1024 * 1024;
const DOCUMENT_MIME_TYPES = {
  pdf: 'application/pdf',
  jpg: 'image/jpeg',
  jpeg: 'image/jpeg',
  png: 'image/png',
};
export function documentFileError(file) {
  const extension = file.name.split('.').pop()?.toLowerCase() ?? '';
  const expectedType = DOCUMENT_MIME_TYPES[extension];
  if (!expectedType || expectedType !== file.type) {
    return 'Only PDF, JPEG or PNG files are allowed.';
  }
  if (file.size === 0) return 'Empty files are not allowed.';
  if (file.size > MAX_DOCUMENT_SIZE) return 'Each file must be 5 MB or smaller.';
  return '';
}
export const INDIAN_STATES = [
  'Andhra Pradesh',
  'Arunachal Pradesh',
  'Assam',
  'Bihar',
  'Chhattisgarh',
  'Delhi',
  'Goa',
  'Gujarat',
  'Haryana',
  'Himachal Pradesh',
  'Jharkhand',
  'Karnataka',
  'Kerala',
  'Madhya Pradesh',
  'Maharashtra',
  'Odisha',
  'Punjab',
  'Rajasthan',
  'Tamil Nadu',
  'Telangana',
  'Uttar Pradesh',
  'Uttarakhand',
  'West Bengal',
  'Chandigarh',
  'Jammu & Kashmir',
  'Ladakh',
  'Puducherry',
  'Other',
];
export const ID_PROOF_HINTS = {
  'Aadhaar Card': '12 digits, e.g. 1234 5678 9012',
  'PAN Card': '10 characters, e.g. ABCDE1234F',
  'Voter ID': '3 letters and 7 digits, e.g. ABC1234567',
  'Driving Licence': 'Licence number as printed on the card',
  Passport: '1 letter and 7 digits, e.g. P1234567',
  'Other Government ID': '4\u201350 letters, digits, spaces or slashes',
};
export const ARRIVAL_TYPES = ['Walk-in', 'Ambulance', 'Referred', 'Other'];
export const BLOOD_GROUP_OPTIONS = [
  { label: 'A+', value: 'A_POSITIVE' },
  { label: 'A-', value: 'A_NEGATIVE' },
  { label: 'B+', value: 'B_POSITIVE' },
  { label: 'B-', value: 'B_NEGATIVE' },
  { label: 'AB+', value: 'AB_POSITIVE' },
  { label: 'AB-', value: 'AB_NEGATIVE' },
  { label: 'O+', value: 'O_POSITIVE' },
  { label: 'O-', value: 'O_NEGATIVE' },
  { label: 'Unknown', value: 'UNKNOWN' },
  { label: 'Not provided', value: 'NOT_PROVIDED' },
];
export const GENDER_OPTIONS = [
  { label: 'Male', value: 'MALE' },
  { label: 'Female', value: 'FEMALE' },
  { label: 'Non-binary', value: 'NON_BINARY' },
  { label: 'Other', value: 'OTHER' },
  { label: 'Unknown', value: 'UNKNOWN' },
  { label: 'Prefer not to say', value: 'PREFER_NOT_TO_SAY' },
];
export function todayIso(timeZone) {
  const now = /* @__PURE__ */ new Date();
  if (timeZone) {
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).formatToParts(now);
    const values = Object.fromEntries(parts.map(({ type, value }) => [type, value]));
    return `${values.year}-${values.month}-${values.day}`;
  }
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(
    now.getDate()
  ).padStart(2, '0')}`;
}
export const INITIAL_FORM = {
  identity: 'known',
  firstName: '',
  middleName: '',
  lastName: '',
  gender: '',
  dob: '',
  bloodGroup: '',
  maritalStatus: '',
  mobile: '',
  emergencyName: '',
  emergencyNumber: '',
  relationship: '',
  address1: '',
  address2: '',
  city: '',
  state: '',
  pin: '',
  country: 'India',
  idType: '',
  idNumber: '',
  consent: '',
  attendantName: '',
  attendantMobile: '',
  arrivalType: '',
  remarks: '',
  consentStatus: '',
  consentReason: '',
};
export const STANDARD_STEPS = [
  {
    id: 'identity',
    nav: 'Personal',
    navHint: 'Name, birth & gender',
    title: 'Personal details',
    description:
      'Record the patient\u2019s name, gender and birth details exactly as they appear on their government ID.',
    fields: ['firstName', 'middleName', 'lastName', 'gender', 'dob', 'bloodGroup', 'maritalStatus'],
  },
  {
    id: 'contact',
    nav: 'Contact',
    navHint: 'Phone & emergency contact',
    title: 'Contact & emergency',
    description:
      'A valid mobile number is the primary way the clinic reaches the patient. Add someone we can call if needed.',
    fields: ['mobile', 'emergencyName', 'emergencyNumber', 'relationship'],
  },
  {
    id: 'address',
    nav: 'Address',
    navHint: 'Residential address',
    title: 'Address details',
    description:
      'Kept for the patient record. Country and PIN are checked for format; the remaining lines are optional.',
    fields: ['address1', 'address2', 'city', 'state', 'pin', 'country'],
  },
  {
    id: 'identity-proof',
    nav: 'ID proof',
    navHint: 'Government ID & documents',
    title: 'ID proof & documents',
    description:
      'Optional but recommended. A government ID makes future visits, billing and insurance claims faster.',
    fields: ['idType', 'idNumber'],
  },
  {
    id: 'review',
    nav: 'Review',
    navHint: 'Confirm & register',
    title: 'Review & consent',
    description:
      'Check every detail below before registering. A patient ID is generated automatically after you submit.',
    fields: ['consent'],
  },
];
export const EMERGENCY_STEPS = [
  {
    id: 'identity',
    nav: 'Identity',
    navHint: 'Known or unknown patient',
    title: 'Patient identity',
    description:
      'Register with whatever is known right now. Care should not wait for complete details.',
    fields: [],
  },
  {
    id: 'attendant',
    nav: 'Attendant',
    navHint: 'Who brought the patient',
    title: 'Attendant & arrival',
    description: 'Record who accompanied the patient and how they arrived at the clinic.',
    fields: [],
  },
  {
    id: 'consent',
    nav: 'ID & consent',
    navHint: 'Documents & consent status',
    title: 'ID proof & consent',
    description:
      'ID proof is optional in an emergency. Consent status must be documented before registering.',
    fields: ['idType', 'idNumber', 'consentStatus', 'consentReason'],
  },
  {
    id: 'review',
    nav: 'Review',
    navHint: 'Confirm & register',
    title: 'Review & register',
    description:
      'Confirm the details below. Missing information will not block emergency registration.',
    fields: [],
  },
];
