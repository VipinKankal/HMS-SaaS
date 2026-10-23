import { apiClient, unwrapApiResponse } from './client';

export const invitationService = {
  async list(params = {}) {
    const response = await apiClient.get('/invitations', { params });
    return unwrapApiResponse(response);
  },

  async create(invitation) {
    const response = await apiClient.post('/invitations', invitation);
    return unwrapApiResponse(response);
  },

  async revoke(id) {
    const response = await apiClient.post(`/invitations/${id}/revoke`);
    return unwrapApiResponse(response);
  },

  async resend(id) {
    const response = await apiClient.post(`/invitations/${id}/resend`);
    return unwrapApiResponse(response);
  },

  async validate(token) {
    const response = await apiClient.get('/invitations/validate', { params: { token } });
    return unwrapApiResponse(response);
  },

  async validateStaff(token) {
    const response = await apiClient.get('/staff/invitations/validate', { params: { token } });
    return unwrapApiResponse(response);
  },

  async validateOwner(token) {
    const response = await apiClient.get('/invitations/validate', { params: { token } });
    return unwrapApiResponse(response);
  },

  async accept(payload) {
    const response = await apiClient.post('/invitations/accept', payload);
    return unwrapApiResponse(response);
  },

  async acceptStaff(payload) {
    const response = await apiClient.post('/staff/invitations/accept', payload);
    return unwrapApiResponse(response);
  },

  async acceptOwner(payload) {
    const response = await apiClient.post('/invitations/accept', payload);
    return unwrapApiResponse(response);
  },
};
