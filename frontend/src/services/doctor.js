import { apiClient, unwrapApiResponse } from '../lib/axios';

export const doctorService = {
  async list(params = {}) {
    const response = await apiClient.get('/doctors', { params });
    return unwrapApiResponse(response);
  },

  async get(id) {
    const response = await apiClient.get(`/doctors/${id}`);
    return unwrapApiResponse(response);
  },

  async getConsultationFee({ doctorId, appointmentTypeId }) {
    const response = await apiClient.get('/appointments/consultation-fee', {
      params: { doctorId, appointmentTypeId },
    });
    return unwrapApiResponse(response);
  },

  async getSchedules(id, params = {}) {
    const response = await apiClient.get(`/doctors/${id}/schedules`, { params });
    return unwrapApiResponse(response);
  },
};

export const appointmentService = {
  async list(params = {}) {
    const response = await apiClient.get('/appointments', { params });
    return unwrapApiResponse(response);
  },

  async get(id) {
    const response = await apiClient.get(`/appointments/${id}`);
    return unwrapApiResponse(response);
  },

  async create(appointmentData) {
    const response = await apiClient.post('/appointments', appointmentData);
    return unwrapApiResponse(response);
  },

  async update(id, appointmentData) {
    const response = await apiClient.patch(`/appointments/${id}`, appointmentData);
    return unwrapApiResponse(response);
  },

  async getAvailableSlots(params = {}) {
    const response = await apiClient.get('/appointments/available-slots', { params });
    return unwrapApiResponse(response);
  },
};
