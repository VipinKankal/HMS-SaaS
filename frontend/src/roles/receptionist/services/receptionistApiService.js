import { roleApiFetch } from '../../../services/roleApiClient.js';

const path = (p) => `/api/v1/receptionist${p}`;

export const receptionistApi = {
  listPatients(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('RECEPTIONIST', path(`/patient-directory?${qs}`));
  },
  lookupPatient(hospitalPatientId) {
    return roleApiFetch('RECEPTIONIST', path(`/patient-lookup?hospitalPatientId=${encodeURIComponent(hospitalPatientId)}`));
  },
  lookupByAadhaar(aadhaarNumber) {
    return roleApiFetch('RECEPTIONIST', path('/patient-lookup/aadhaar'), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ aadhaarNumber }),
    });
  },
  getPatientProfile(patientId) {
    return roleApiFetch('RECEPTIONIST', path(`/patient-profile/${encodeURIComponent(patientId)}`));
  },
  registerPatient(payload) {
    return roleApiFetch('RECEPTIONIST', '/api/v1/receptionist/patient-registration', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Idempotency-Key': crypto.randomUUID() },
      body: JSON.stringify(payload),
    });
  },
  listAppointments(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('RECEPTIONIST', path(`/appointments?${qs}`));
  },
  bookAppointment(payload) {
    return roleApiFetch('RECEPTIONIST', '/api/v1/appointments', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  updateAppointment(appointmentId, payload) {
    return roleApiFetch('RECEPTIONIST', `/api/v1/appointments/${encodeURIComponent(appointmentId)}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  checkInAppointment(appointmentId) {
    return roleApiFetch('RECEPTIONIST', `/api/v1/appointments/${encodeURIComponent(appointmentId)}/check-in`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  listAdmissions(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('RECEPTIONIST', path(`/ipd/admissions?${qs}`));
  },
  listBeds(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('RECEPTIONIST', path(`/ipd/beds?${qs}`));
  },
  listDoctors() {
    return roleApiFetch('RECEPTIONIST', path('/doctors'));
  },
  getDoctorSchedules(doctorId) {
    return roleApiFetch('RECEPTIONIST', path(`/doctors/${encodeURIComponent(doctorId)}/schedules`));
  },
  getDoctorAdvice(patientId) {
    return roleApiFetch('RECEPTIONIST', path(`/doctor-advice/patient/${encodeURIComponent(patientId)}`));
  },
  listDischargeClearances(admissionId) {
    return roleApiFetch('RECEPTIONIST', path(`/discharge-clearances/admission/${encodeURIComponent(admissionId)}`));
  },
  clearDischarge(admissionId, payload) {
    return roleApiFetch('RECEPTIONIST', path(`/discharge-clearances/admission/${encodeURIComponent(admissionId)}/clear`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listWorklist() {
    return roleApiFetch('RECEPTIONIST', path('/worklist'));
  },
  createAdmissionRequest(payload) {
    return roleApiFetch('RECEPTIONIST', '/api/v1/admission-requests', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Idempotency-Key': crypto.randomUUID() },
      body: JSON.stringify(payload),
    });
  },
  listAdmissionRequests() {
    return roleApiFetch('RECEPTIONIST', '/api/v1/admission-requests');
  },
  submitAdmissionRequest(requestId) {
    return roleApiFetch('RECEPTIONIST', `/api/v1/admission-requests/${encodeURIComponent(requestId)}/submit`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  createBedTransferRequest(payload) {
    return roleApiFetch('RECEPTIONIST', '/api/v1/bed-transfer-requests', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listBedTransferRequests() {
    return roleApiFetch('RECEPTIONIST', '/api/v1/bed-transfer-requests');
  },
  listTasks() {
    return roleApiFetch('RECEPTIONIST', '/api/v1/receptionist-tasks');
  },
  createTask(payload) {
    return roleApiFetch('RECEPTIONIST', '/api/v1/receptionist-tasks', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  completeTask(taskId) {
    return roleApiFetch('RECEPTIONIST', `/api/v1/receptionist-tasks/${encodeURIComponent(taskId)}/complete`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  listShiftHandovers(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('RECEPTIONIST', path(`/shift-handovers?${qs}`));
  },
  createShiftHandover(payload) {
    return roleApiFetch('RECEPTIONIST', '/api/v1/shift-handovers', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listAttendantPasses() {
    return roleApiFetch('RECEPTIONIST', '/api/v1/attendant-passes');
  },
  issueAttendantPass(payload) {
    return roleApiFetch('RECEPTIONIST', '/api/v1/attendant-passes', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
};
