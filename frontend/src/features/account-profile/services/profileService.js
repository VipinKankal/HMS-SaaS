import { apiFetch } from '../../../services/apiClient';

function displayStatus(value) {
  return String(value ?? '').toLowerCase().split('_').map((part) => part.charAt(0).toUpperCase() + part.slice(1)).join(' ');
}

function readApiResponseBody(response, label) {
  return response.json().catch(() => null).then((body) => {
    if (!response.ok || body?.success === false) {
      throw new Error(body?.message || body?.error?.message || `${label} request failed (${response.status}).`);
    }
    return body?.data ?? body;
  });
}

function fromProfileResponse(profile) {
  if (!profile?.accountId || !profile?.email) {
    throw new Error('The profile response is incomplete.');
  }
  const gender = { FEMALE: 'Female', MALE: 'Male', NON_BINARY: 'Non-binary', UNDISCLOSED: 'Prefer not to say' }[profile.gender] ?? '';
  const employmentType = { FULL_TIME: 'Full-time', PART_TIME: 'Part-time', CONTRACT: 'Contract', VISITING: 'Visiting' }[profile.employmentType] ?? '';
  return {
    ...profile,
    fullName: profile.fullName ?? '',
    mobile: profile.mobile ?? '',
    gender,
    dateOfBirth: profile.dateOfBirth ?? '',
    alternateMobile: profile.alternateMobile ?? '',
    alternateEmail: profile.alternateEmail ?? '',
    residentialAddress: profile.residentialAddress ?? '',
    emergencyContact: profile.emergencyContact ?? '',
    designation: profile.designation ?? '',
    employmentType,
    joiningDate: profile.joiningDate ?? '',
    qualification: profile.qualification ?? '',
    specialization: profile.specialization ?? '',
    registrationNumber: profile.registrationNumber ?? '',
    registrationAuthority: profile.registrationAuthority ?? '',
    registrationJurisdiction: profile.registrationJurisdiction ?? '',
    doctorLevel: profile.doctorLevel ?? '',
    experienceYears: profile.experienceYears ?? '',
    consultationModes: profile.consultationModes ?? '',
    preferredLanguage: profile.preferredLanguage ?? '',
    timeZone: profile.timeZone ?? '',
    dateFormat: profile.dateFormat ?? '',
    accountCreated: profile.accountCreated?.slice(0, 10) ?? '',
    lastLogin: profile.lastLogin ?? '',
    accountStatus: displayStatus(profile.accountStatus),
    role: displayStatus(profile.role),
    hospitalId: profile.hospitalCode ?? '',
    hospitalName: profile.hospitalName ?? '',
    organizationStatus: displayStatus(profile.organizationStatus),
    ownerName: profile.ownerName ?? '',
    ownerEmail: profile.ownerEmail ?? '',
    ownerMobile: profile.ownerMobile ?? '',
    branchName: profile.branchName ?? '',
    branchCode: profile.branchCode ?? '',
    branchStatus: displayStatus(profile.branchStatus),
    branchAddress: profile.branchAddress ?? '',
    department: profile.department ?? '',
    workUnit: profile.workUnit ?? '',
    reportingManager: profile.reportingManager ?? '',
    photoUrl: '',
  };
}

function toProfileRequest(profile) {
  const gender = { Female: 'FEMALE', Male: 'MALE', 'Non-binary': 'NON_BINARY', 'Prefer not to say': 'UNDISCLOSED' }[profile.gender] ?? null;
  const employmentType = { 'Full-time': 'FULL_TIME', 'Part-time': 'PART_TIME', Contract: 'CONTRACT', Visiting: 'VISITING' }[profile.employmentType] ?? null;
  return {
    fullName: profile.fullName?.trim() ?? '',
    email: profile.email?.trim() ?? '',
    mobile: profile.mobile?.trim() ?? '',
    gender,
    dateOfBirth: profile.dateOfBirth || null,
    alternateMobile: profile.alternateMobile?.trim() || null,
    alternateEmail: profile.alternateEmail?.trim() || null,
    residentialAddress: profile.residentialAddress?.trim() || null,
    emergencyContact: profile.emergencyContact?.trim() || null,
    designation: profile.designation?.trim() || null,
    employmentType,
    joiningDate: profile.joiningDate || null,
    preferredLanguage: profile.preferredLanguage || null,
    timeZone: profile.timeZone || null,
    dateFormat: profile.dateFormat || null,
  };
}

export async function getAccountProfile() {
  const response = await apiFetch('/api/v1/me/profile', { method: 'GET' });
  const profile = fromProfileResponse(await readApiResponseBody(response, 'Profile'));
  if (!profile.profilePhotoAvailable) return profile;
  const photoResponse = await apiFetch('/api/v1/me/profile/photo', { method: 'GET' });
  if (!photoResponse.ok) {
    if (photoResponse.status === 404) return profile;
    await readApiResponseBody(photoResponse, 'Profile photo');
  }
  return { ...profile, photoUrl: URL.createObjectURL(await photoResponse.blob()) };
}

export async function updateAccountProfile(profile) {
  const response = await apiFetch('/api/v1/me/profile', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(toProfileRequest(profile)),
  });
  const saved = fromProfileResponse(await readApiResponseBody(response, 'Profile'));
  return { ...saved, photoUrl: profile.photoUrl ?? '' };
}

export async function uploadAccountProfilePhoto(file) {
  const dataUrl = await new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.onerror = () => reject(new Error('Profile photo could not be read.'));
    reader.readAsDataURL(file);
  });
  const contentBase64 = dataUrl.split(',')[1];
  if (!contentBase64) throw new Error('Profile photo content is invalid.');
  const response = await apiFetch('/api/v1/me/profile/photo', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ fileName: file.name, mimeType: file.type, contentBase64 }),
  });
  await readApiResponseBody(response, 'Profile photo');
  return getAccountProfile();
}

export async function removeAccountProfilePhoto() {
  const response = await apiFetch('/api/v1/me/profile/photo', { method: 'DELETE' });
  await readApiResponseBody(response, 'Profile photo');
  return getAccountProfile();
}

export async function changeAccountPassword({ currentPassword, newPassword }) {
  const response = await apiFetch('/api/v1/auth/change-password', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ currentPassword, newPassword }),
  });
  return readApiResponseBody(response, 'Password change');
}
