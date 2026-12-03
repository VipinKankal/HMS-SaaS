import { apiFetch } from '../../../../services/apiClient';
import {
  getAccountProfile,
  changeAccountPassword,
  removeAccountProfilePhoto,
  uploadAccountProfilePhoto,
} from '../../../../features/account-profile/services/profileService';

export const getHospitalOwnerProfile = getAccountProfile;
export const changeHospitalOwnerPassword = changeAccountPassword;
export const removeHospitalOwnerProfilePhoto = removeAccountProfilePhoto;
export const uploadHospitalOwnerProfilePhoto = uploadAccountProfilePhoto;

export async function updateHospitalOwnerProfile(profile) {
  const parts = String(profile.fullName ?? '').trim().split(/\s+/).filter(Boolean);
  const firstName = parts.shift() ?? '';
  const lastName = parts.pop() ?? firstName;
  const middleName = parts.join(' ');
  const gender = {
    Female: 'FEMALE',
    Male: 'MALE',
    'Non-binary': 'NON_BINARY',
    'Prefer not to say': 'UNDISCLOSED',
  }[profile.gender] ?? null;
  const response = await apiFetch('/api/v1/owner/profile', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      firstName,
      middleName,
      lastName,
      email: String(profile.email ?? '').trim(),
      phone: String(profile.mobile ?? '').trim(),
      gender,
      dateOfBirth: profile.dateOfBirth || null,
      alternateMobile: profile.alternateMobile?.trim() || null,
      alternateEmail: profile.alternateEmail?.trim() || null,
      residentialAddress: profile.residentialAddress?.trim() || null,
      emergencyContact: profile.emergencyContact?.trim() || null,
      preferredLanguage: profile.preferredLanguage || null,
      timeZone: profile.timeZone || null,
      dateFormat: profile.dateFormat || null,
    }),
  });
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(body?.message || body?.error?.message || 'Owner profile update failed.');
  }
  return getAccountProfile();
}
