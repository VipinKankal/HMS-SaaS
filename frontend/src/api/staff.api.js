import { apiClient, unwrapApiResponse } from './client';

// Staff endpoints already implemented by the owner workspace are re-used (never re-implemented)
// so both role surfaces call exactly one HTTP client function per endpoint.
export {
  getStaffDirectory,
  getStaffDashboard,
  getStaffRoleOptions,
  onboardStaff,
  setStaffAccessStatus,
  listBranches,
} from './owner.api';

// ------------------------------------------------------------------ directory ----

export async function getStaffProfile(staffId) {
  const response = await apiClient.get(`/staff/${staffId}/profile`);
  return unwrapApiResponse(response);
}

export async function getStaffProfessionalDetails(staffId) {
  return unwrapApiResponse(await apiClient.get(`/staff/${staffId}/professional-details`));
}

export async function updateStaffProfile(staffId, payload) {
  const response = await apiClient.patch(`/staff/${staffId}/profile`, payload);
  return unwrapApiResponse(response);
}

// ---------------------------------------------------------------- invitations ----

export async function listStaffInvitations(params = {}) {
  const response = await apiClient.get('/staff/invitations', { params });
  return unwrapApiResponse(response);
}

export async function getStaffInvitation(invitationId) {
  const response = await apiClient.get(`/staff/invitations/${invitationId}`);
  return unwrapApiResponse(response);
}

export async function resendStaffInvitation(invitationId) {
  const response = await apiClient.post(`/staff/invitations/${invitationId}/resend`);
  return unwrapApiResponse(response);
}

export async function revokeStaffInvitation(invitationId) {
  const response = await apiClient.post(`/staff/invitations/${invitationId}/revoke`);
  return unwrapApiResponse(response);
}

// ----------------------------------------------------------- account access ----

export async function getStaffAccess(staffId) {
  const response = await apiClient.get(`/staff/${staffId}/access`);
  return unwrapApiResponse(response);
}

export async function unlockStaffAccount(staffId) {
  const response = await apiClient.post(`/staff/${staffId}/access/unlock`);
  return unwrapApiResponse(response);
}

export async function sendStaffPasswordReset(staffId) {
  const response = await apiClient.post(`/staff/${staffId}/access/password-reset`);
  return unwrapApiResponse(response);
}

export async function revokeStaffSessions(staffId) {
  const response = await apiClient.post(`/staff/${staffId}/access/revoke-sessions`);
  return unwrapApiResponse(response);
}

// -------------------------------------------------------------------- roles ----

export async function changeStaffRole(staffId, roleCode) {
  const response = await apiClient.patch(`/staff/${staffId}/role`, { roleCode });
  return unwrapApiResponse(response);
}

// ------------------------------------------------------------------- shifts ----

export async function listShiftDefinitions(branchId) {
  const response = await apiClient.get('/staff/shifts/definitions', {
    params: branchId ? { branchId } : {},
  });
  return unwrapApiResponse(response);
}

export async function createShiftDefinition(branchId, payload) {
  const response = await apiClient.post('/staff/shifts/definitions', payload, { params: { branchId } });
  return unwrapApiResponse(response);
}

export async function updateShiftDefinition(definitionId, payload) {
  const response = await apiClient.patch(`/staff/shifts/definitions/${definitionId}`, payload);
  return unwrapApiResponse(response);
}

export async function deactivateShiftDefinition(definitionId) {
  const response = await apiClient.post(`/staff/shifts/definitions/${definitionId}/deactivate`);
  return unwrapApiResponse(response);
}

export async function assignStaffShift(branchId, payload) {
  const response = await apiClient.post('/staff/shifts/assignments', payload, { params: { branchId } });
  return unwrapApiResponse(response);
}

export async function updateStaffShift(shiftId, payload) {
  const response = await apiClient.patch(`/staff/shifts/assignments/${shiftId}`, payload);
  return unwrapApiResponse(response);
}

export async function cancelStaffShift(shiftId) {
  const response = await apiClient.post(`/staff/shifts/assignments/${shiftId}/cancel`);
  return unwrapApiResponse(response);
}

export async function getStaffWeekSchedule({ branchId, weekStart } = {}) {
  const params = { weekStart };
  if (branchId) params.branchId = branchId;
  const response = await apiClient.get('/staff/shifts/week-schedule', { params });
  return unwrapApiResponse(response);
}

// ---------------------------------------------------------------- checklist ----

export async function getStaffChecklist(staffId) {
  const response = await apiClient.get(`/staff/${staffId}/checklist`);
  return unwrapApiResponse(response);
}

export async function updateStaffChecklist(staffId, payload) {
  const response = await apiClient.patch(`/staff/${staffId}/checklist`, payload);
  return unwrapApiResponse(response);
}

export async function getStaffOnboardingSummary(staffId) {
  const response = await apiClient.get(`/staff/${staffId}/onboarding-summary`);
  return unwrapApiResponse(response);
}

// ---------------------------------------------------------------- documents ----

export async function listStaffDocuments(staffId) {
  const response = await apiClient.get('/staff/documents', { params: { staffId } });
  return unwrapApiResponse(response);
}

export async function uploadStaffDocument(payload) {
  const response = await apiClient.post('/staff/documents', payload);
  return unwrapApiResponse(response);
}

export async function verifyStaffDocument(metadataId, payload) {
  const response = await apiClient.patch(`/staff/documents/${metadataId}/verify`, payload);
  return unwrapApiResponse(response);
}

export async function deleteStaffDocument(metadataId) {
  const response = await apiClient.delete(`/staff/documents/${metadataId}`);
  return unwrapApiResponse(response);
}

// ------------------------------------------------------------------- audit ----

export async function getStaffAudit(params = {}) {
  const response = await apiClient.get('/staff/audit', { params });
  return unwrapApiResponse(response);
}

export async function getRecentStaffAudit(limit = 10, branchId) {
  const params = { limit };
  if (branchId) params.branchId = branchId;
  const response = await apiClient.get('/staff/audit/recent', { params });
  return unwrapApiResponse(response);
}

// ------------------------------------------------------- profile & security ----

export async function getMe() {
  const response = await apiClient.get('/me');
  return unwrapApiResponse(response);
}

export async function listMyBranches() {
  const response = await apiClient.get('/me/branches');
  return unwrapApiResponse(response);
}

export async function changeMyPassword(currentPassword, newPassword) {
  const response = await apiClient.post('/auth/change-password', { currentPassword, newPassword });
  return unwrapApiResponse(response);
}

export async function listMySessions() {
  const response = await apiClient.get('/auth/sessions');
  return unwrapApiResponse(response);
}

export async function revokeMySession(sessionId) {
  const response = await apiClient.delete(`/auth/sessions/${sessionId}`);
  return unwrapApiResponse(response);
}

export async function logoutAllSessions() {
  const response = await apiClient.post('/auth/logout-all');
  return unwrapApiResponse(response);
}

export async function setupMfa() {
  const response = await apiClient.post('/auth/mfa/setup');
  return unwrapApiResponse(response);
}

export async function enableMfa(code) {
  const response = await apiClient.post('/auth/mfa/enable', { code });
  return unwrapApiResponse(response);
}

export async function disableMfa(code) {
  const response = await apiClient.post('/auth/mfa/disable', { code });
  return unwrapApiResponse(response);
}

// ------------------------------------------------------------ reference data ----

export async function listDepartments(params = {}) {
  const response = await apiClient.get('/departments', { params });
  return unwrapApiResponse(response);
}

export async function createDepartment(payload) {
  const response = await apiClient.post('/departments', payload);
  return unwrapApiResponse(response);
}
