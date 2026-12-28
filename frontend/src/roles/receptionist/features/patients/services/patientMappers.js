import { GENDER_OPTIONS, BLOOD_GROUP_OPTIONS } from '../registry/components/registration/definitions';

const GENDER_CODE_BY_LABEL = {
  Female: 'FEMALE',
  Male: 'MALE',
  'Non-binary': 'NON_BINARY',
  Other: 'OTHER',
  Unknown: 'UNKNOWN',
  'Prefer not to say': 'PREFER_NOT_TO_SAY',
};

const AVATAR_COLORS = ['rose', 'blue', 'violet', 'amber', 'green'];
const GENDERS = GENDER_OPTIONS.map((option) => option.label);
const MARITAL_STATUSES = ['Single', 'Married', 'Divorced', 'Widowed', 'Not provided'];
const RELATIONSHIPS = ['Spouse', 'Parent', 'Child', 'Sibling', 'Friend', 'Other'];
const COUNTRIES = ['India'];

function text(value) {
  return String(value ?? '').trim();
}

export function splitFullName(fullName) {
  const parts = text(fullName).split(/\s+/).filter(Boolean);
  if (parts.length === 0) return { firstName: '', lastName: '' };
  return { firstName: parts[0], lastName: parts.slice(1).join(' ') };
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

export function colorFor(name) {
  const seed = [...text(name)].reduce((total, char) => total + char.charCodeAt(0), 0);
  return AVATAR_COLORS[seed % AVATAR_COLORS.length];
}

function formattedPhone(value) {
  const raw = text(value);
  if (!raw || !/^\+?[0-9() -]+$/.test(raw) || raw.includes('(') !== raw.includes(')')) {
    return '';
  }
  return raw.replace(/[ ()-]/g, '');
}

export function countryCodeFor(country) {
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

function isFutureDate(value, timeZone, today = new Date()) {
  let todayValue = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
  if (timeZone) {
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).formatToParts(today);
    const values = Object.fromEntries(parts.map(({ type, value }) => [type, value]));
    todayValue = `${values.year}-${values.month}-${values.day}`;
  }
  return value > todayValue;
}

export function calculateAgeFromDob(value, today = new Date(), timeZone) {
  if (!validDate(value) || isFutureDate(value, timeZone, today)) return '—';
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
  return age;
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

export function validateRegistrationForm(
  form = {},
  { genderMasters = [], bloodGroupMasters = [], hasIdProofDocument = false } = {}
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
  if (!GENDERS.includes(GENDER_OPTIONS.find((option) => option.value === text(form.gender) || option.label === text(form.gender))?.label) || !resolveGenderId(genderMasters, form.gender)) {
    errors.gender = 'Select a valid gender.';
  }
  if (!text(form.dob)) errors.dob = 'Date of birth is required.';
  else if (!validDate(text(form.dob)) || isFutureDate(text(form.dob))) {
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

export function estimateDateOfBirthFromAge(age) {
  const years = Number(age);
  if (!Number.isFinite(years) || years < 0 || years > 130) return '';
  const date = new Date();
  date.setFullYear(date.getFullYear() - Math.round(years));
  return date.toISOString().slice(0, 10);
}

function resolveGenderId(genderMasters, label) {
  const value = text(label);
  if (!value || !Array.isArray(genderMasters) || genderMasters.length === 0) return null;
  const code = GENDER_CODE_BY_LABEL[value] || value.toUpperCase();
  const active = genderMasters.filter(
    (master) => master?.status === 'ACTIVE' || master?.status === undefined
  );
  const byCode = active.find((master) => master.code === code);
  if (byCode) return byCode.id;
  const byName = active.find((master) => text(master.name).toLowerCase() === label.toLowerCase());
  return byName?.id ?? null;
}

function displayGender(value) {
  const normalized = text(value).toUpperCase();
  return GENDER_OPTIONS.find((option) => option.value === normalized || option.label === value)?.label || '\u2014';
}

function resolveBloodGroupId(bloodGroupMasters, label) {
  const value = text(label);
  if (!value) return null;
  const option = BLOOD_GROUP_OPTIONS.find((item) => item.value === value || item.label === value);
  if (!option) return null;
  return bloodGroupMasters.find(
    (master) => text(master.code).toUpperCase() === option.value ||
      text(master.name).toLowerCase() === option.label.toLowerCase()
  )?.id ?? null;
}

export function buildRegistrationPayload(
  form = {},
  { mode = 'normal', genderMasters = [], bloodGroupMasters = [], hasIdProofDocument = false } = {}
) {
  const emergency = mode === 'emergency';
  if (!emergency) {
    const errors = validateRegistrationForm(form, {
      genderMasters,
      bloodGroupMasters,
      hasIdProofDocument,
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
  if (!fullName) throw new Error('Patient ka full name required hai.');
  const nameParts = text(fullName).split(/\s+/).filter(Boolean);
  const firstName = nameParts[0] || '';
  const middleName = nameParts.length > 2 ? nameParts.slice(1, -1).join(' ') : null;
  const lastName = nameParts.length > 1 ? nameParts[nameParts.length - 1] : '';
  const genderId = resolveGenderId(genderMasters, text(form.gender) || (emergency ? 'UNKNOWN' : ''));
  if (!genderId && !emergency) {
    throw new Error('Gender master load nahi hua. Page refresh karke retry karein.');
  }
  const dateOfBirth = text(form.dob) || (emergency ? estimateDateOfBirthFromAge(form.age) : '');
  if (!dateOfBirth && !emergency) throw new Error('Date of birth required hai.');
  const mobileNumber = normalizeMobile(form.mobile, form.country);
  if (!mobileNumber && !emergency) throw new Error('Valid 10-digit mobile number required hai.');
  const countryCode = countryCodeFor(form.country);
  const addressLine = [
    text(form.address1),
    text(form.address2),
    text(form.city),
    text(form.state),
    text(form.pin) ? `PIN ${text(form.pin)}` : '',
    text(form.country),
  ]
    .filter(Boolean)
    .join(', ');
  const emergencyContactName = text(form.emergencyName) || text(form.attendantName);
  const emergencyContactNumber =
    optionalPhone(form.emergencyNumber, form.country) ||
    optionalPhone(form.attendantMobile, form.country);

  return {
    firstName,
    middleName,
    lastName: lastName || null,
    dateOfBirth: dateOfBirth || null,
    genderId,
    bloodGroupId: resolveBloodGroupId(bloodGroupMasters, form.bloodGroup),
    maritalStatus: text(form.maritalStatus) || null,
    registrationMode: emergency ? 'EMERGENCY' : 'STANDARD',
    mobileNumber: mobileNumber || null,
    phoneCountryCode: countryCode || null,
    contacts: [
      mobileNumber && {
        contactType: 'MOBILE',
        contactValue: mobileNumber,
        isPrimary: true,
        verified: false,
        countryCode,
      },
      optionalPhone(form.alternateMobile) && {
        contactType: 'ALTERNATE_MOBILE',
        contactValue: optionalPhone(form.alternateMobile),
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
    ].filter(Boolean),
    identifiers:
      text(form.idType) && text(form.idNumber)
        ? [
            {
              identifierType: text(form.idType),
              identifierValue: text(form.idNumber),
              isPrimary: true,
            },
          ]
        : [],
    consents:
      (emergency && text(form.consentStatus) === 'Obtained') ||
      (!emergency && Boolean(form.consent))
        ? [{ consentType: 'PATIENT_REGISTRATION', consentVersion: '1' }]
        : [],
  };
}

export function toUiPatient(row = {}, { genderMasters = [] } = {}) {
  const name =
    [row.firstName, row.middleName, row.lastName].map(text).filter(Boolean).join(' ') ||
    'Unnamed patient';
  const active = text(row.status).toUpperCase() === 'ACTIVE';
  return {
    id: row.uhid || row.id,
    backendId: row.id,
    name,
    initials: initialsOf(name),
    mobile: '—',
    age: Number.isInteger(row.estimatedAgeYears)
      ? `${row.estimatedAgeYears} years`
      : row.dateOfBirth
        ? `${calculateAgeFromDob(row.dateOfBirth)} years`
        : '—',
    gender: displayGender(row.genderCode || row.genderName || genderMasters.find((master) => master.id === row.genderId)?.code || genderMasters.find((master) => master.id === row.genderId)?.name),
    time: '',
    visit: active ? 'Active patient' : 'Inactive patient',
    provider: '',
    status: active ? 'Active' : 'Inactive',
    color: colorFor(name),
  };
}

export const RECENT_WINDOW_MS = 30 * 60 * 1000;
const RECENT_PATIENT_WINDOW_MS = RECENT_WINDOW_MS;

export function formatLastVisit(value, timeZone) {
  if (!value) return { date: '\u2014', title: undefined };
  const timestamp = Date.parse(value);
  if (!Number.isFinite(timestamp)) return { date: '\u2014', title: undefined };
  const date = new Date(timestamp);
  const zone = timeZone || 'Asia/Kolkata';
  const options = {
    timeZone: zone,
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  };
  try {
    return {
      date: new Intl.DateTimeFormat('en-GB', options).format(date),
      title: new Intl.DateTimeFormat('en-GB', {
        ...options,
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
        timeZoneName: 'short',
        hour12: true,
      }).format(date),
    };
  } catch {
    const utcOptions = { ...options, timeZone: 'UTC' };
    return {
      date: new Intl.DateTimeFormat('en-GB', utcOptions).format(date),
      title: new Intl.DateTimeFormat('en-GB', {
        ...utcOptions,
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
        timeZoneName: 'short',
        hour12: true,
      }).format(date),
    };
  }
}

export const formatPatientVisit = formatLastVisit;

export function isRecentlyCreatedPatient(row = {}, newlyCreatedIds = [], now = Date.now()) {
  const id = String(row.id ?? row.backendId ?? '');
  const createdIds = newlyCreatedIds instanceof Set ? newlyCreatedIds : new Set(newlyCreatedIds);
  if (id && createdIds.has(id)) return true;
  if (!row.createdAt) return false;
  const createdAt = Date.parse(row.createdAt);
  return Number.isFinite(createdAt) && createdAt <= now && now - createdAt <= RECENT_PATIENT_WINDOW_MS;
}

export function toUiPatientFromRegistration(registration = {}, mode = 'normal') {
  const name =
    [registration.firstName, registration.middleName, registration.lastName]
      .map(text)
      .filter(Boolean)
      .join(' ') ||
    text(registration.patientName) ||
    'Registered patient';
  const registeredAt = registration.createdAt ? new Date(registration.createdAt) : new Date();
  const validDate = Number.isNaN(registeredAt.getTime()) ? new Date() : registeredAt;
  return {
    id: registration.uhid || registration.patientId,
    backendId: registration.id || registration.patientId,
    name,
    initials: initialsOf(name),
    time: validDate.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
    visit: mode === 'emergency' ? 'Emergency registration' : 'New patient',
    provider: 'Unassigned',
    status: 'Arrived',
    color: colorFor(name),
  };
}
