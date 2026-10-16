import { apiClient, unwrapApiResponse } from '../lib/axios';

export const userService = {
  async list(params = {}) {
    const response = await apiClient.get('/users', { params });
    return unwrapApiResponse(response);
  },

  async get(id) {
    const response = await apiClient.get(`/users/${id}`);
    return unwrapApiResponse(response);
  },

  async create(user) {
    const response = await apiClient.post('/users', user);
    return unwrapApiResponse(response);
  },

  async update(id, user) {
    const response = await apiClient.put(`/users/${id}`, user);
    return unwrapApiResponse(response);
  },

  async changeStatus(id, status) {
    const response = await apiClient.patch(`/users/${id}/status`, { status });
    return unwrapApiResponse(response);
  },

  async resetPassword(id, password, mustChangePassword = true) {
    const response = await apiClient.post(`/users/${id}/reset-password`, {
      newPassword: password,
      mustChangePassword,
    });
    return unwrapApiResponse(response);
  },

  async assignBranch(id, branchId) {
    const response = await apiClient.post(`/users/${id}/branches/${branchId}`);
    return unwrapApiResponse(response);
  },

  async removeBranch(id, branchId) {
    const response = await apiClient.delete(`/users/${id}/branches/${branchId}`);
    return unwrapApiResponse(response);
  },
};
