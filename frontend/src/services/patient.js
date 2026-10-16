import { apiClient, unwrapApiResponse } from '../lib/axios';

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
    const response = await apiClient.patch(`/patients/${uhid}`, patientData);
    return unwrapApiResponse(response);
  },

  async searchDuplicate(data) {
    const response = await apiClient.get('/patients/duplicate-search', { params: data });
    return unwrapApiResponse(response);
  },

  async getTimeline(uhid) {
    const response = await apiClient.get(`/patients/${uhid}/timeline`);
    return unwrapApiResponse(response);
  },
};