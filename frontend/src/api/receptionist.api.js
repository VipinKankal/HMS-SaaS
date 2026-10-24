import { apiClient, unwrapApiResponse } from './client';

const get = async (url, params) => unwrapApiResponse(await apiClient.get(url, { params }));
const post = async (url, data, config) => unwrapApiResponse(await apiClient.post(url, data, config));

// Presentation-specific façade over canonical APIs. It intentionally contains no mock fallback.
export const receptionistService = {
  dashboard: () => get('/receptionist/dashboard'),
  worklist: () => get('/receptionist/worklist'),
  profile: (patientId) => get(`/receptionist/patient-profile/${patientId}`),
  tasks: (params) => get('/receptionist-tasks', params),
  createTask: (data) => post('/receptionist-tasks', data),
  completeTask: (id) => post(`/receptionist-tasks/${id}/complete`),
  handovers: (date) => get('/shift-handovers', { date }),
  createHandover: (data) => post('/shift-handovers', data),
  acknowledgeHandover: (id) => post(`/shift-handovers/${id}/acknowledge`),
  admissions: (params) => get('/admission-requests', params),
  canonicalAdmissions: (params) => get('/receptionist/ipd/admissions', params),
  beds: (params) => get('/receptionist/ipd/beds', params),
  createAdmission: (data) => post('/admission-requests', data),
  submitAdmission: (id) => post(`/admission-requests/${id}/submit`),
  admissionSlip: (id) => get(`/admission-requests/${id}/admission-slip`),
  doctorAdvice: (patientId) => get(`/doctor-advice/patient/${patientId}`),
  transfers: (params) => get('/bed-transfer-requests', params),
  createTransfer: (data) => post('/bed-transfer-requests', data),
  attendantPasses: (params) => get('/attendant-passes', params),
  issuePass: (data) => post('/attendant-passes', data),
  dischargeClearances: (admissionId) => get(`/discharge-clearances/admission/${admissionId}`),
};
