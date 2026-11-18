import { staffBase } from '../../services/adminService';

const unwrap = (response) => {
  if (response?.data?.success !== true) throw new Error(response?.data?.message || 'The server rejected this request.');
  return response.data.data;
};

export async function listStaff(api, params) {
  const response = await api.get(`${staffBase}/directory`, { params });
  return unwrap(response);
}
export async function getStaffProfile(api, id) {
  const response = await api.get(`${staffBase}/${id}/profile`);
  const profile = unwrap(response);
  if (!profile || profile.id !== id) {
    throw new Error('The server did not return this staff member\'s profile. Retry or return to Staff Management.');
  }
  return profile;
}
export async function getStaffAccess(api, id) {
  const response = await api.get(`${staffBase}/${id}/access`);
  return unwrap(response);
}
export async function onboardStaff(api, payload) {
  const response = await api.post(`${staffBase}/onboarding`, payload);
  return unwrap(response);
}
export async function updateStaff(api, id, payload) {
  const response = await api.patch(`${staffBase}/${id}/profile`, payload);
  return unwrap(response);
}
export async function updateStaffStatus(api, id, payload) {
  const response = await api.patch(`${staffBase}/${id}/access/status`, payload);
  return unwrap(response);
}
export async function removeStaff(api, id, reason) {
  const response = await api.post(`${staffBase}/${id}/remove`, { reason });
  return unwrap(response);
}
export async function getStaffProfessionalDetails(api, id) {
  const response = await api.get(`${staffBase}/${id}/professional-details`);
  return unwrap(response);
}
export async function resendInvitation(api, id) {
  const response = await api.post(`${staffBase}/invitations/${id}/resend`);
  return unwrap(response);
}
export async function listInvitations(api, params) {
  const response = await api.get(`${staffBase}/invitations`, { params });
  return unwrap(response);
}
export async function acceptInvitation(api, token, password) {
  const response = await api.post(`${staffBase}/invitations/accept`, { token, password });
  return unwrap(response);
}
export async function authAction(api, path, payload) {
  const response = await api.post(path, payload);
  return unwrap(response);
}

export { unwrap };
