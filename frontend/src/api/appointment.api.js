import { apiClient, unwrapApiResponse } from './client';

export const appointmentService = {
  async list(params = {}) {
    const response = await apiClient.get('/appointments', { params });
    return unwrapApiResponse(response);
  },

  async get(id) {
    const response = await apiClient.get(`/appointments/${id}`);
    return unwrapApiResponse(response);
  },

  async getConsultationFee({ doctorId, appointmentTypeId, patientId, scheduledAt }) {
    const response = await apiClient.get('/appointments/consultation-fee', {
      params: { doctorId, appointmentTypeId, patientId, scheduledAt },
    });
    return unwrapApiResponse(response);
  },

  async getAvailableSlots(params = {}) {
    const response = await apiClient.get('/appointments/available-slots', { params });
    return unwrapApiResponse(response);
  },

  async create(appointmentData) {
    const response = await apiClient.post('/appointments', appointmentData);
    return unwrapApiResponse(response);
  },

  async update(id, appointmentData) {
    const response = await apiClient.put(`/appointments/${id}`, appointmentData);
    return unwrapApiResponse(response);
  },

  async checkIn(id) {
    const response = await apiClient.post(`/appointments/${id}/check-in`);
    return unwrapApiResponse(response);
  },

  async cancel(id) {
    const response = await apiClient.post(`/appointments/${id}/cancel`);
    return unwrapApiResponse(response);
  },

  async noShow(id) {
    const response = await apiClient.post(`/appointments/${id}/no-show`);
    return unwrapApiResponse(response);
  },
};
