import { apiClient, unwrapApiResponse } from '../lib/axios';

export const opdService = {
  async getQueue(params = {}) {
    const response = await apiClient.get('/opd-queue', { params });
    return unwrapApiResponse(response);
  },

  async callPatient(token) {
    const response = await apiClient.post(`/opd-queue/${token}/call`);
    return unwrapApiResponse(response);
  },

  async startConsultation(token) {
    const response = await apiClient.post(`/opd-queue/${token}/start-consultation`);
    return unwrapApiResponse(response);
  },
};

export const clinicalService = {
  async getNotes(visitId) {
    const response = await apiClient.get(`/clinical-notes/${visitId}`);
    return unwrapApiResponse(response);
  },

  async saveDraft(noteData) {
    const response = await apiClient.post('/clinical-notes/draft', noteData);
    return unwrapApiResponse(response);
  },

  async finalize(noteData) {
    const response = await apiClient.post('/clinical-notes/finalize', noteData);
    return unwrapApiResponse(response);
  },

  async searchDiagnoses(query) {
    const response = await apiClient.get('/diagnoses/search', { params: { q: query } });
    return unwrapApiResponse(response);
  },
};