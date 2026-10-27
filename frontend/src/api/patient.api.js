import { apiClient, unwrapApiResponse } from './client';

export const patientService = {
  async list(params = {}) {
    const response = await apiClient.get('/patients', { params });
    return unwrapApiResponse(response);
  },

  async get(uhid) {
    const response = await apiClient.get(`/patients/${uhid}`);
    return unwrapApiResponse(response);
  },

  async create(patientData) {
    const response = await apiClient.post('/patients', patientData);
    return unwrapApiResponse(response);
  },

  async update(uhid, patientData) {
    const response = await apiClient.put(`/patients/${uhid}`, patientData);
    return unwrapApiResponse(response);
  },

  async listContacts(patientId, params = {}) {
    const response = await apiClient.get(`/patients/${patientId}/contacts`, { params });
    return unwrapApiResponse(response);
  },

  async addContact(patientId, contactData) {
    const response = await apiClient.post(`/patients/${patientId}/contacts`, contactData);
    return unwrapApiResponse(response);
  },

  async listFamilyRelationships(patientId) {
    const response = await apiClient.get(`/patients/${patientId}/family-relationships`);
    return unwrapApiResponse(response);
  },

  async addFamilyRelationship(patientId, relationshipData) {
    const response = await apiClient.post(`/patients/${patientId}/family-relationships`, relationshipData);
    return unwrapApiResponse(response);
  },

  async removeFamilyRelationship(patientId, relationshipId) {
    const response = await apiClient.delete(`/patients/${patientId}/family-relationships/${relationshipId}`);
    return unwrapApiResponse(response);
  },

};
