import { apiClient, unwrapApiResponse } from './client';

// Owner dashboard & insights
export async function getOwnerDashboard() {
  const response = await apiClient.get('/owner/dashboard');
  return unwrapApiResponse(response);
}

export async function getOwnerAlerts() {
  const response = await apiClient.get('/owner/alerts');
  return unwrapApiResponse(response);
}

export async function getOwnerPendingSubscriptions() {
  const response = await apiClient.get('/owner/subscriptions');
  return unwrapApiResponse(response);
}

export async function getOwnerSubscriptions() {
  const response = await apiClient.get('/owner/subscriptions');
  return unwrapApiResponse(response);
}

export async function getOwnerAvailableBranchPlans() {
  const response = await apiClient.get('/owner/available-branch-plans');
  return unwrapApiResponse(response);
}

export async function getOwnerOrganization() {
  const response = await apiClient.get('/owner/organization');
  return unwrapApiResponse(response);
}

export async function getOwnerReports(params = {}) {
  const response = await apiClient.get('/owner/reports', { params });
  return unwrapApiResponse(response);
}

export async function renewOwnerSubscription(subscriptionId) {
  const response = await apiClient.post(`/owner/subscriptions/${subscriptionId}/renew`);
  return unwrapApiResponse(response);
}

export async function getOwnerPricingCatalog(params) {
  const response = await apiClient.get('/owner/pricing/catalog', { params });
  return unwrapApiResponse(response);
}

export async function createLabTest(payload) {
  const response = await apiClient.post('/lab-test-masters', payload);
  return unwrapApiResponse(response);
}

export async function createRadiologyProcedure(payload) {
  const response = await apiClient.post('/radiology/procedures', payload);
  return unwrapApiResponse(response);
}

export async function getOwnerPriceVersions(params) {
  const response = await apiClient.get('/owner/pricing/versions', { params });
  return unwrapApiResponse(response);
}

export async function createOwnerPriceVersion(payload) {
  const response = await apiClient.post('/owner/pricing/versions', payload);
  return unwrapApiResponse(response);
}

export async function createOwnerPriceVersionsBulk(updates) {
  const response = await apiClient.post('/owner/pricing/versions/bulk', { updates });
  return unwrapApiResponse(response);
}

export async function cancelOwnerPriceVersion(versionId) {
  const response = await apiClient.post(`/owner/pricing/versions/${versionId}/cancel`);
  return unwrapApiResponse(response);
}

export async function getOwnerPricingImpact(versionId, params = {}) {
  const response = await apiClient.get(`/owner/pricing/versions/${versionId}/impact`, { params });
  return unwrapApiResponse(response);
}

export async function getOwnerOpdIpdMonitoring(params = {}) {
  const response = await apiClient.get('/owner/monitoring/opd-ipd', { params });
  return unwrapApiResponse(response);
}

export async function getOwnerDoctorMonitoring(params = {}) {
  const response = await apiClient.get('/owner/monitoring/doctors', { params });
  return unwrapApiResponse(response);
}

// Branches (org-scoped reads)
export async function listBranches(params = {}) {
  const response = await apiClient.get('/branches', { params });
  return unwrapApiResponse(response);
}

export async function inviteHospitalAdmin({ organizationId, branchId, email }) {
  const response = await apiClient.post('/invitations', {
    organizationId,
    branchId,
    email,
    roleCode: 'HOSPITAL_ADMIN',
  });
  return unwrapApiResponse(response);
}

export async function getOwnerInvitations(organizationId) {
  const response = await apiClient.get('/invitations', {
    params: { organizationId, page: 0, size: 100 },
  });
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

export async function confirmOnboardingPlanRecommendation({ id, accepted }) {
  const response = await apiClient.post(`/owner/onboarding/${id}/plan-recommendation/confirm`, null, { params: { accepted } });
  return unwrapApiResponse(response);
}

export async function payOnboarding(id, payload = {}) {
  const response = await apiClient.post(`/owner/onboarding/${id}/payment`, payload);
  return unwrapApiResponse(response);
}

export async function submitOnboardingPayment(id, payload) {
  const response = await apiClient.post(`/owner/onboarding/${id}/submit-payment`, payload);
  return unwrapApiResponse(response);
}

export async function sendOnboardingInvitation({ id, email }) {
  const response = await apiClient.post(`/owner/onboarding/${id}/invitation`, { email });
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

// A removal is a safe withdrawal of a pending setup request. The server retains its
// audit history and cancels only the provisional branch/subscription records.
export async function removeBranchSetupRequest(id) {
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
