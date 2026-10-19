import { apiClient, unwrapApiResponse } from '../lib/axios';

// Owner dashboard & insights
export async function getOwnerDashboard() {
  const response = await apiClient.get('/owner/dashboard');
  return unwrapApiResponse(response);
}

export async function getOwnerAlerts() {
  const response = await apiClient.get('/owner/alerts');
  return unwrapApiResponse(response);
}

export async function getOwnerSubscriptions() {
  const response = await apiClient.get('/owner/subscriptions');
  return unwrapApiResponse(response);
}

// Branches (org-scoped reads)
export async function listBranches(params = {}) {
  const response = await apiClient.get('/branches', { params });
  return unwrapApiResponse(response);
}

// Branch onboarding
export async function listOnboardings() {
  const response = await apiClient.get('/owner/onboarding');
  return unwrapApiResponse(response);
}

export async function createOnboarding(payload) {
  const response = await apiClient.post('/owner/onboarding', payload);
  return unwrapApiResponse(response);
}

export async function getOnboarding(id) {
  const response = await apiClient.get(`/owner/onboarding/${id}`);
  return unwrapApiResponse(response);
}

export async function payOnboarding(id, payload = {}) {
  const response = await apiClient.post(`/owner/onboarding/${id}/payment`, payload);
  return unwrapApiResponse(response);
}

export async function sendOnboardingInvitation(id) {
  const response = await apiClient.post(`/owner/onboarding/${id}/invitation`);
  return unwrapApiResponse(response);
}

export async function getOnboardingInvitation(id) {
  const response = await apiClient.get(`/owner/onboarding/${id}/invitation`);
  return unwrapApiResponse(response);
}

export async function cancelOnboarding(id) {
  const response = await apiClient.post(`/owner/onboarding/${id}/cancel`);
  return unwrapApiResponse(response);
}

// Staff
export async function getStaffDirectory(params = {}) {
  const response = await apiClient.get('/staff/directory', { params });
  return unwrapApiResponse(response);
}

export async function getStaffDashboard() {
  const response = await apiClient.get('/staff/dashboard');
  return unwrapApiResponse(response);
}

export async function getStaffRoleOptions() {
  const response = await apiClient.get('/staff/roles/options');
  return unwrapApiResponse(response);
}

export async function onboardStaff(payload) {
  const response = await apiClient.post('/staff/onboarding', payload, { skipAuthRefresh: false });
  return unwrapApiResponse(response);
}

export async function setStaffAccessStatus(staffId, status, reason) {
  const response = await apiClient.patch(`/staff/${staffId}/access/status`, { status, reason });
  return unwrapApiResponse(response);
}
