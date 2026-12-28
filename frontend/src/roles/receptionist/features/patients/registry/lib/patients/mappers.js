'use strict';

import { formatMobileDisplay } from '../format';
import { formatLastVisit } from '../../../services/patientMappers';
import { GENDER_OPTIONS, BLOOD_GROUP_OPTIONS } from '../../components/registration/definitions';

const GENDER_MASTER_CODE_BY_LABEL = {
  Female: 'FEMALE',
  Male: 'MALE',
  'Non-binary': 'NON_BINARY',
  Other: 'OTHER',
  Unknown: 'UNKNOWN',
  'Prefer not to say': 'PREFER_NOT_TO_SAY',
};
export const GENDERS = GENDER_OPTIONS.map((option) => option.label);
export const MARITAL_STATUSES = ['Single', 'Married', 'Divorced', 'Widowed', 'Unknown', 'Not provided'];
export const RELATIONSHIPS = ['Spouse', 'Parent', 'Child', 'Sibling', 'Friend', 'Other'];
export const COUNTRIES = ['India'];
export const ID_PROOF_TYPES = [
  'Aadhaar Card',
  'PAN Card',
  'Voter ID',
  'Driving Licence',
  'Passport',
  'Other Government ID',
];
export const EMERGENCY_CONSENT_STATUSES = ['Obtained', 'Unavailable', 'Not applicable'];
function text(value) {
  return String(value ?? '').trim();
}
export function initialsOf(name) {
  return text(name)
    .split(/\s+/)
    .filter(Boolean)
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();
}
function formattedPhone(value) {
  const raw = text(value);
  if (!raw || !/^\+?[0-9() -]+$/.test(raw) || raw.includes('(') !== raw.includes(')')) {
    return '';
  }
  return raw.replace(/[ ()-]/g, '');
}
function countryCodeFor(country) {
  return text(country) === 'India' ? 'IN' : '';
}
export function normalizeMobile(value, country = 'India') {
  const formatted = formattedPhone(value);
  if (!formatted || country !== 'India') return '';
  const local = formatted.startsWith('+91')
    ? formatted.slice(3)
    : formatted.startsWith('91') && formatted.length === 12
      ? formatted.slice(2)
      : formatted;
  return /^[6-9][0-9]{9}$/.test(local) ? local : '';
}
function normalizePhone(value, country = 'India') {
  const formatted = formattedPhone(value);
  if (!formatted || country !== 'India') return '';
  const local = formatted.startsWith('+91')
    ? formatted.slice(3)
    : formatted.startsWith('91') && formatted.length === 12
      ? formatted.slice(2)
      : formatted;
  return /^[6-9][0-9]{9}$/.test(local) || /^0[1-9][0-9]{8}$/.test(local) ? local : '';
}
function optionalPhone(value, country = 'India') {
  const raw = text(value);
  if (!raw) return null;
  return normalizePhone(raw, country) || null;
}
function validDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const [year, month, day] = value.split('-').map(Number);
  const parsed = new Date(Date.UTC(year, month - 1, day));
  return (
    parsed.getUTCFullYear() === year &&
    parsed.getUTCMonth() === month - 1 &&
    parsed.getUTCDate() === day
  );
}
function todayValue(timeZone) {
  if (timeZone) {
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).formatToParts(new Date());
    const values = Object.fromEntries(parts.map(({ type, value }) => [type, value]));
    return `${values.year}-${values.month}-${values.day}`;
  }
  const today = /* @__PURE__ */ new Date();
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
}
function isFutureDate(value, timeZone) {
  return value > todayValue(timeZone);
}
export function isValidDateOfBirth(value, timeZone) {
  return validDate(value) && !isFutureDate(value, timeZone);
}
export function calculateAgeFromDob(value, today = /* @__PURE__ */ new Date(), timeZone) {
  if (!validDate(value)) return '\u2014';
  const [year, month, day] = value.split('-').map(Number);
  let todayYear = today.getFullYear();
  let todayMonth = today.getMonth() + 1;
  let todayDay = today.getDate();
  if (timeZone) {
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).formatToParts(today);
    const values = Object.fromEntries(parts.map(({ type, value }) => [type, value]));
    todayYear = Number(values.year);
    todayMonth = Number(values.month);
    todayDay = Number(values.day);
  }
  let age = todayYear - year;
  const anniversaryDay =
    month === 2 && day === 29 && !((todayYear % 4 === 0 && todayYear % 100 !== 0) || todayYear % 400 === 0)
      ? 28
      : day;
  if (todayMonth < month || (todayMonth === month && todayDay < anniversaryDay)) {
    age -= 1;
  }
  return age < 0 ? '\u2014' : age;
}
function validName(value) {
  return /^[\p{L}\p{M} .'-]+$/u.test(text(value));
}
function validPostalCode(value, country) {
  if (!text(value)) return true;
  return country === 'India' && /^[1-9][0-9]{5}$/.test(text(value));
}
function validIdentifier(type, value) {
  const normalizedType = text(type)
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '');
  const identifier = text(value);
  if (['AADHAAR', 'AADHAARCARD', 'AADHAR', 'AADHARCARD'].includes(normalizedType)) {
    return /^[0-9]{4}\s?[0-9]{4}\s?[0-9]{4}$/.test(identifier);
  }
  if (['PAN', 'PANCARD'].includes(normalizedType))
    return /^[A-Z]{5}[0-9]{4}[A-Z]$/i.test(identifier);
  if (normalizedType === 'VOTERID') return /^[A-Z]{3}[0-9]{7}$/i.test(identifier);
  if (normalizedType === 'PASSPORT') return /^[A-Z][0-9]{7}$/i.test(identifier);
  if (normalizedType === 'DRIVINGLICENCE') return /^[A-Z0-9 /-]{5,30}$/i.test(identifier);
  return /^[A-Z0-9][A-Z0-9 ./-]{3,49}$/i.test(identifier);
}
export function resolveGenderId(genderMasters, label) {
  const value = text(label);
  if (!value || !Array.isArray(genderMasters) || genderMasters.length === 0) return null;
  const code = GENDER_MASTER_CODE_BY_LABEL[value] || value.toUpperCase();
  const active = genderMasters.filter(
    (master) => master?.status === 'ACTIVE' || master?.status === void 0
  );
  const byCode = active.find((master) => master.code === code);
  if (byCode) return byCode.id;
  const byName = active.find((master) => text(master.name).toLowerCase() === label.toLowerCase());
  return byName?.id ?? null;
}
export function genderLabel(value) {
  const normalized = text(value).toUpperCase();
  return GENDER_OPTIONS.find((option) => option.value === normalized || option.label === value)?.label || '\u2014';
}
export function resolveBloodGroupId(bloodGroupMasters, label) {
  const value = text(label);
  if (!value) return null;
  const option = BLOOD_GROUP_OPTIONS.find((item) => item.value === value || item.label === value);
  if (!option) return null;
  const normalized = option.value;
  return (
    bloodGroupMasters.find(
      (master) => text(master.code).toUpperCase() === normalized ||
        text(master.name).replace('\u2212', '-').toLowerCase() === option.label.toLowerCase()
    )?.id ?? null
  );
}
export function validateRegistrationForm(
  form = {},
  { genderMasters = [], bloodGroupMasters = [], hasIdProofDocument = false, timeZone } = {}
) {
  const errors = {};
  const requiredNames = [['firstName', 'First name']];
  requiredNames.forEach(([field, label]) => {
    if (!text(form[field])) errors[field] = `${label} is required.`;
    else if (!validName(form[field])) errors[field] = `${label} must contain letters only.`;
  });
  if (text(form.lastName) && !validName(form.lastName)) {
    errors.lastName = 'Last name must contain letters only.';
  }
  if (text(form.middleName) && !validName(form.middleName)) {
    errors.middleName = 'Middle name must contain letters only.';
  }
  if (!text(form.gender)) errors.gender = 'Gender is required.';
  else if (!GENDERS.includes(GENDER_OPTIONS.find((option) => option.value === text(form.gender) || option.label === text(form.gender))?.label) ||
    !resolveGenderId(genderMasters, text(form.gender))) {
    errors.gender = 'Select a valid gender.';
  }
  if (!text(form.dob)) errors.dob = 'Date of birth is required.';
  else if (!isValidDateOfBirth(text(form.dob), timeZone)) {
    errors.dob = 'Enter a valid date of birth that is not in the future.';
  }
  if (!normalizeMobile(form.mobile, form.country)) {
    errors.mobile = `Enter a valid ${text(form.country) || 'selected-country'} mobile number.`;
  }
  if (text(form.emergencyName) && !validName(form.emergencyName)) {
    errors.emergencyName = 'Emergency contact name must contain letters only.';
  }
  if (text(form.emergencyNumber) && !normalizePhone(form.emergencyNumber, form.country)) {
    errors.emergencyNumber = 'Enter a valid emergency contact number.';
  }
  if (text(form.relationship) && !RELATIONSHIPS.includes(text(form.relationship))) {
    errors.relationship = 'Select a valid relationship.';
  }
  if (text(form.maritalStatus) && !MARITAL_STATUSES.includes(text(form.maritalStatus))) {
    errors.maritalStatus = 'Select a valid marital status.';
  }
  if (!COUNTRIES.includes(text(form.country))) {
    errors.country = 'Select a valid country.';
  }
  if (!validPostalCode(form.pin, form.country)) {
    errors.pin = `Enter a valid ${text(form.country) || 'selected-country'} postal code.`;
  }
  const hasIdType = Boolean(text(form.idType));
  const hasIdNumber = Boolean(text(form.idNumber));
  if ((hasIdType && !hasIdNumber && !hasIdProofDocument) || (!hasIdType && hasIdNumber)) {
    errors.idNumber = 'Select an ID proof type and enter its number, or leave both empty.';
  } else if (hasIdType && hasIdNumber && !validIdentifier(form.idType, form.idNumber)) {
    errors.idNumber = 'Enter an ID number in the selected proof type format.';
  }
  if (!form.consent) errors.consent = 'Patient registration consent is required.';
  return errors;
}
export function buildRegistrationPayload(
  form = {},
  { mode = 'normal', genderMasters = [], bloodGroupMasters = [], hasIdProofDocument = false, timeZone } = {}
) {
  const emergency = mode === 'emergency';
  if (!emergency) {
    const errors = validateRegistrationForm(form, {
      genderMasters,
      bloodGroupMasters,
      hasIdProofDocument,
      timeZone,
    });
    const firstError = Object.values(errors)[0];
    if (firstError) throw new Error(firstError);
  }
  const splitName = [form.firstName, form.middleName, form.lastName]
    .map(text)
    .filter(Boolean)
    .join(' ');
  const fullName =
    text(form.fullName) || splitName || (emergency ? 'Unknown Emergency Patient' : '');
  if (!fullName) throw new Error('Patient full name is required.');
  const nameParts = text(fullName).split(/\s+/).filter(Boolean);
  const firstName = nameParts[0] || '';
  const middleName = nameParts.length > 2 ? nameParts.slice(1, -1).join(' ') : null;
  const lastName = nameParts.length > 1 ? nameParts[nameParts.length - 1] : null;
  const genderValue = text(form.gender) || (emergency ? 'UNKNOWN' : '');
  const genderId = resolveGenderId(genderMasters, genderValue);
  if (!genderId && !emergency) {
    throw new Error('Gender options could not be loaded. Refresh the page and try again.');
  }
  const dateOfBirth = text(form.dob);
  if (!dateOfBirth && !emergency) throw new Error('Date of birth is required.');
  const mobileNumber = normalizeMobile(form.mobile, form.country);
  if (!mobileNumber && !emergency) throw new Error('A valid 10-digit mobile number is required.');
  const countryCode = countryCodeFor(form.country);
  const hasAddressDetails = Boolean(
    text(form.address1) ||
      text(form.address2) ||
      text(form.city) ||
      text(form.state) ||
      text(form.pin)
  );
  const addressLine = hasAddressDetails
    ? [
        text(form.address1),
        text(form.address2),
        text(form.city),
        text(form.state),
        text(form.pin) ? `PIN ${text(form.pin)}` : '',
        text(form.country),
      ]
        .filter(Boolean)
        .join(', ')
    : '';
  const emergencyContactName = text(form.emergencyName) || text(form.attendantName);
  const emergencyContactNumber =
    optionalPhone(form.emergencyNumber, form.country) ||
    optionalPhone(form.attendantMobile, form.country);
  const contacts = [
    mobileNumber && {
      contactType: 'MOBILE',
      contactValue: mobileNumber,
      isPrimary: true,
      verified: false,
      countryCode,
    },
    optionalPhone(form.alternateMobile) && {
      contactType: 'ALTERNATE_MOBILE',
      contactValue: optionalPhone(form.alternateMobile) || '',
      isPrimary: false,
      verified: false,
    },
    text(form.email) && {
      contactType: 'EMAIL',
      contactValue: text(form.email),
      isPrimary: false,
      verified: false,
    },
    addressLine && {
      contactType: 'ADDRESS',
      contactValue: addressLine,
      isPrimary: false,
      verified: false,
      countryCode,
      postalCode: text(form.pin) || null,
    },
    emergencyContactName && {
      contactType: 'EMERGENCY_CONTACT_NAME',
      contactValue: emergencyContactName,
      isPrimary: false,
      verified: false,
    },
    emergencyContactNumber && {
      contactType: 'EMERGENCY_CONTACT_PHONE',
      contactValue: emergencyContactNumber,
      isPrimary: false,
      verified: false,
      countryCode,
    },
    text(form.relationship) && {
      contactType: 'EMERGENCY_CONTACT_RELATIONSHIP',
      contactValue: text(form.relationship),
      isPrimary: false,
      verified: false,
    },
    text(form.arrivalType) && {
      contactType: 'EMERGENCY_ARRIVAL_TYPE',
      contactValue: text(form.arrivalType),
      isPrimary: false,
      verified: false,
    },
    text(form.remarks) && {
      contactType: 'REGISTRATION_REMARKS',
      contactValue: text(form.remarks),
      isPrimary: false,
      verified: false,
    },
    emergency &&
      text(form.consentStatus) && {
        contactType: 'CONSENT_STATUS',
        contactValue: text(form.consentStatus),
        isPrimary: false,
        verified: false,
      },
    emergency &&
      text(form.consentReason) && {
        contactType: 'CONSENT_EXCEPTION_REASON',
        contactValue: text(form.consentReason),
        isPrimary: false,
        verified: false,
      },
  ].filter(Boolean);
  const identifiers =
    text(form.idType) && text(form.idNumber)
      ? [
          {
            identifierType: text(form.idType),
            identifierValue: text(form.idNumber),
            isPrimary: true,
          },
        ]
      : [];
  const consents =
    (emergency && text(form.consentStatus) === 'Obtained') || (!emergency && Boolean(form.consent))
      ? [{ consentType: 'PATIENT_REGISTRATION', consentVersion: '1' }]
      : [];
  return {
    firstName,
    middleName,
    lastName,
    dateOfBirth: dateOfBirth || null,
    genderId,
    bloodGroupId: resolveBloodGroupId(bloodGroupMasters, form.bloodGroup),
    maritalStatus:
      text(form.maritalStatus) && text(form.maritalStatus) !== 'Not provided'
        ? text(form.maritalStatus)
        : null,
    registrationMode: emergency ? 'EMERGENCY' : 'STANDARD',
    mobileNumber: mobileNumber || null,
    phoneCountryCode: countryCode || null,
    contacts,
    identifiers,
    consents,
  };
}
export function toPatientDirectoryCounts(result = {}) {
  const filtered = Number(result.filteredTotalElements ?? result.totalElements ?? 0);
  return {
    total: Number(result.totalCount ?? filtered),
    filtered,
    STANDARD: Number(result.standardCount ?? 0),
    EMERGENCY: Number(result.emergencyCount ?? 0),
  };
}
export function toUiPatient(row, { genderMasters = [], timeZone } = {}) {
  const name =
    [row.firstName, row.middleName, row.lastName].filter(Boolean).join(' ') || 'Unnamed patient';
  const active = text(row.status).toUpperCase() === 'ACTIVE';
  const ageFromDob = row.dateOfBirth && timeZone
    ? calculateAgeFromDob(row.dateOfBirth, new Date(), timeZone)
    : '\u2014';
  const age = ageFromDob === '\u2014' ? '\u2014' : `${ageFromDob} yrs`;
  const lastVisit = formatLastVisit(row.lastVisitAt || row.lastVisit, timeZone);
  return {
    id: row.uhid || row.id || '\u2014',
    backendId: row.id || '',
    name,
    initials: initialsOf(name),
    mobile: row.mobileNumber ? `+91 ${formatMobileDisplay(row.mobileNumber)}` : '\u2014',
    age,
    gender: genderLabel(row.genderCode || row.genderName || genderMasters.find((master) => master.id === row.genderId)?.code || genderMasters.find((master) => master.id === row.genderId)?.name),
    lastVisit: lastVisit.date,
    lastVisitTitle: lastVisit.title,
    status: active ? 'Active' : 'Inactive',
    registrationMode: row.registrationMode === 'EMERGENCY' ? 'EMERGENCY' : 'STANDARD',
  };
}
export function bloodGroupLabel(value) {
  const normalized = text(value).toUpperCase();
  return BLOOD_GROUP_OPTIONS.find((option) => option.value === normalized || option.label === value)?.label || '\u2014';
}
export function toUiPatientFromRegistration(registration, mode = 'normal') {
  const emergency = mode === 'emergency' || mode === 'EMERGENCY';
  const name =
    [registration.firstName, registration.middleName, registration.lastName]
      .filter(Boolean)
      .join(' ') || 'Registered patient';
  return {
    id: registration.uhid || registration.id || '\u2014',
    backendId: registration.id || '',
    name,
    initials: initialsOf(name),
    mobile: '\u2014',
    age: '\u2014',
    gender: '\u2014',
    lastVisit: 'Today',
    status: 'Active',
    registrationMode: emergency ? 'EMERGENCY' : 'STANDARD',
  };
}
