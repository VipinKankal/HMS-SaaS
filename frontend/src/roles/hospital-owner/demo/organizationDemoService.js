import { isDemoDataReset } from '../../../services/demoDataReset.js';

export const STORAGE_KEY = 'hms-owner-organization-demo-v1';
export const profileLabels = {
  hospitalName: 'Hospital Name',
  hospitalCode: 'Organization Code',
  hospitalType: 'Hospital Type',
  establishedYear: 'Established Year',
  gstin: 'GSTIN',
  licenseNumber: 'Registration / License Number',
  officialEmail: 'Official Email',
  contactNumber: 'Contact Number',
  website: 'Website',
  address: 'Full Address',
  city: 'City',
  state: 'State',
  pinCode: 'PIN Code',
  country: 'Country',
  ownerName: 'Owner Full Name',
  ownerEmail: 'Owner Email',
  ownerMobile: 'Owner Mobile Number',
  notes: 'Additional Notes',
};
export const editableFields = Object.keys(profileLabels).filter((key) => key !== 'hospitalCode');
const pickProfile = (value) =>
  Object.fromEntries(
    Object.keys(profileLabels)
      .filter((key) => typeof value?.[key] === 'string')
      .map((key) => [key, value[key]])
  );
function seed(preview) {
  return {
    profile: {
      hospitalName: 'Aarogya Multispeciality Hospital',
      hospitalCode: 'ORG-AAR-001',
      hospitalType: 'Multispeciality',
      establishedYear: '2012',
      gstin: '27ABCDE1234F1Z5',
      licenseNumber: 'MH/HOSP/2012/04821',
      officialEmail: 'office@aarogya.example',
      contactNumber: '9876543210',
      website: 'https://aarogya.example',
      address: '24, Health Avenue, Shivajinagar',
      city: 'Pune',
      state: 'Maharashtra',
      pinCode: '411005',
      country: 'India',
      ownerName: 'Dr. Ananya Deshmukh',
      ownerEmail: 'ananya@aarogya.example',
      ownerMobile: '9876543211',
      notes: '',
      ...pickProfile(preview),
    },
    status: 'Active',
    branches: ['Central', 'East', 'West', 'South', 'North'].map((name, index) => ({
      id: `BR-00${index + 1}`,
      name: `${name} Branch`,
      city: ['Pune', 'Wagholi', 'Baner', 'Katraj', 'Pimpri'][index],
      parentId: index ? 'BR-001' : null,
      status: index === 4 ? 'Pending Setup' : 'Active',
      admin: {
        name: ['Dr. Meera Kulkarni', 'Rahul Shah', 'Priya Joshi', 'Amit Patil', 'Neha Rao'][index],
        email: `${name.toLowerCase()}.admin@aarogya.example`,
        firstLoginAt: index === 4 ? null : '2026-10-12T09:30:00+05:30',
      },
      subscription: {
        plan: 'Professional',
        billing: 'Annual',
        status: index === 4 ? 'Awaiting first login' : 'Active',
        startsAt: index === 4 ? null : '2026-10-12',
        expiresAt: index === 4 ? null : '2027-10-11',
        users: 50,
        visits: 3000,
      },
      readiness: {
        profile: true,
        adminAssigned: true,
        subscriptionAssigned: true,
        firstLogin: index !== 4,
      },
    })),
    activity: [
      {
        id: 'seed-1',
        at: '2026-10-28T10:15:00+05:30',
        message: 'North Branch setup is awaiting Hospital Admin first login.',
      },
      {
        id: 'seed-2',
        at: '2026-10-12T09:30:00+05:30',
        message: 'South Branch Hospital Admin completed first login; subscription activated.',
      },
    ],
  };
}
export function loadOrganization(storage = localStorage, previewStorage = sessionStorage) {
  const raw = storage.getItem(STORAGE_KEY);
  if (raw && raw !== '{}' && raw !== 'null') {
    const data = JSON.parse(raw);
    if (
      !data?.profile ||
      !Array.isArray(data.branches) ||
      !Array.isArray(data.activity) ||
      typeof data.status !== 'string' ||
      data.branches.some((b) => !b.id || !b.name || !b.admin || !b.subscription || !b.readiness)
    )
      throw new Error('Saved demo data could not be loaded. It has been preserved.');
    return data;
  }
  if (isDemoDataReset(storage)) return { profile: {}, status: '', branches: [], activity: [] };
  let preview = {};
  try {
    preview = JSON.parse(previewStorage.getItem('hms-hospital-registration-preview') || '{}');
  } catch {
    /* Ignore an invalid registration preview. */
  }
  const data = seed(preview);
  storage.setItem(STORAGE_KEY, JSON.stringify(data));
  return data;
}
export function validateProfile(profile) {
  const errors = {};
  for (const key of editableFields) {
    const value = String(profile[key] || '').trim();
    if (!['notes', 'website', 'gstin'].includes(key) && !value)
      errors[key] = 'This field is required.';
    if (value.length > (key === 'notes' || key === 'address' ? 500 : 150))
      errors[key] = 'Value is too long.';
  }
  for (const key of ['officialEmail', 'ownerEmail'])
    if (profile[key] && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(profile[key]))
      errors[key] = 'Enter a valid email.';
  for (const key of ['contactNumber', 'ownerMobile'])
    if (profile[key] && !/^\+?[\d\s()-]{10,18}$/.test(profile[key]))
      errors[key] = 'Enter a valid phone number.';
  if (!/^\d{6}$/.test(profile.pinCode || '')) errors.pinCode = 'Enter a 6-digit PIN code.';
  if (
    !/^\d{4}$/.test(profile.establishedYear || '') ||
    +profile.establishedYear < 1800 ||
    +profile.establishedYear > new Date().getFullYear()
  )
    errors.establishedYear = 'Enter a valid establishment year.';
  if (profile.gstin && !/^\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/.test(profile.gstin))
    errors.gstin = 'Enter a valid GSTIN.';
  if (profile.website) {
    try {
      if (!['http:', 'https:'].includes(new URL(profile.website).protocol)) throw Error();
    } catch {
      errors.website = 'Enter an http or https URL.';
    }
  }
  return errors;
}
export function saveProfile(profile, storage = localStorage) {
  const errors = validateProfile(profile);
  if (Object.keys(errors).length) throw new Error('Please correct the highlighted fields.');
  const current = loadOrganization(storage);
  const next = {
    ...current,
    profile: {
      ...current.profile,
      ...Object.fromEntries(editableFields.map((key) => [key, String(profile[key] || '').trim()])),
    },
    activity: [
      {
        id: `profile-${Date.now()}`,
        at: new Date().toISOString(),
        message: 'Organization profile updated in Demo Mode.',
      },
      ...current.activity,
    ],
  };
  storage.setItem(STORAGE_KEY, JSON.stringify(next));
  return next;
}
export const profileCompletion = (profile) =>
  Math.round(
    (editableFields.filter((key) => key !== 'notes' && String(profile[key] || '').trim()).length /
      (editableFields.length - 1)) *
      100
  );
export const readinessPercent = (branch) =>
  Math.round(
    (Object.values(branch.readiness).filter((value) => value === true).length /
      Math.max(Object.keys(branch.readiness).length, 1)) *
      100
  );
export const exportProfile = (data) => ({
  demoMode: true,
  profile: pickProfile(data.profile),
  status: data.status,
  branches: data.branches.map(({ id, name, city, parentId, status }) => ({
    id,
    name,
    city,
    parentId,
    status,
  })),
});
