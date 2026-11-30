import { apiRequest } from './services-pricing/apiClient'

// Proposed endpoint contracts only. Confirm actual Spring Boot routes before wiring these calls.
export const doctorManagementApi = {
  getDoctors: (branchId) =>
    apiRequest(`/api/v1/doctors?branchId=${encodeURIComponent(branchId)}`),

  getDoctorProfile: (doctorId) =>
    apiRequest(`/api/v1/doctors/${encodeURIComponent(doctorId)}/profile`),

  getDoctorDutyHistory: (doctorId) =>
    apiRequest(`/api/v1/doctors/${encodeURIComponent(doctorId)}/duty-history`),
}
