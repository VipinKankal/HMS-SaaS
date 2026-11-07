import { roleApiFetch } from '../../../services/roleApiClient.js';

const path = (p) => `/api/v1${p}`;

export const doctorApi = {
  listAppointments(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('DOCTOR', path(`/appointments?${qs}`));
  },
  getAppointment(appointmentId) {
    return roleApiFetch('DOCTOR', path(`/appointments/${encodeURIComponent(appointmentId)}`));
  },
  listPatients(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('DOCTOR', path(`/patients?${qs}`));
  },
  getPatient(patientId) {
    return roleApiFetch('DOCTOR', path(`/patients/${encodeURIComponent(patientId)}`));
  },
  listConsultations(visitId) {
    return roleApiFetch('DOCTOR', path(`/${encodeURIComponent(visitId)}/consultations`));
  },
  createConsultation(visitId, payload) {
    return roleApiFetch('DOCTOR', path(`/${encodeURIComponent(visitId)}/consultations`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  getConsultation(consultationId) {
    return roleApiFetch('DOCTOR', path(`/consultations/${encodeURIComponent(consultationId)}`));
  },
  updateConsultation(consultationId, payload) {
    return roleApiFetch('DOCTOR', path(`/consultations/${encodeURIComponent(consultationId)}`), {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  completeConsultation(consultationId) {
    return roleApiFetch('DOCTOR', path(`/consultations/${encodeURIComponent(consultationId)}/complete`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  amendConsultation(consultationId, payload) {
    return roleApiFetch('DOCTOR', path(`/consultations/${encodeURIComponent(consultationId)}/amend`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listDiagnoses(visitId) {
    return roleApiFetch('DOCTOR', path(`/${encodeURIComponent(visitId)}/diagnoses`));
  },
  createDiagnosis(visitId, payload) {
    return roleApiFetch('DOCTOR', path(`/${encodeURIComponent(visitId)}/diagnoses`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listPrescriptions(visitId) {
    return roleApiFetch('DOCTOR', path(`/${encodeURIComponent(visitId)}/prescriptions`));
  },
  createPrescription(visitId, payload) {
    return roleApiFetch('DOCTOR', path(`/${encodeURIComponent(visitId)}/prescriptions`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listClinicalNotes(visitId) {
    return roleApiFetch('DOCTOR', path(`/opd/visits/${encodeURIComponent(visitId)}/clinical-notes`));
  },
  createClinicalNote(visitId, payload) {
    return roleApiFetch('DOCTOR', path(`/consultations/${encodeURIComponent(visitId)}/notes`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listDoctors() {
    return roleApiFetch('DOCTOR', '/api/v1/doctors');
  },
  getDoctor(doctorId) {
    return roleApiFetch('DOCTOR', `/api/v1/doctors/${encodeURIComponent(doctorId)}`);
  },
  listDoctorSchedules(doctorId) {
    return roleApiFetch('DOCTOR', `/api/v1/doctors/${encodeURIComponent(doctorId)}/schedules`);
  },
  listDoctorLeaves(doctorId) {
    return roleApiFetch('DOCTOR', `/api/v1/doctors/${encodeURIComponent(doctorId)}/leaves`);
  },
  listDoctorFees(doctorId) {
    return roleApiFetch('DOCTOR', `/api/v1/doctors/${encodeURIComponent(doctorId)}/fees`);
  },
  listOpdVisits(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('DOCTOR', path(`/opd-visits?${qs}`));
  },
  getOpdVisit(visitId) {
    return roleApiFetch('DOCTOR', path(`/opd-visits/${encodeURIComponent(visitId)}`));
  },
  createOpdVisit(payload) {
    return roleApiFetch('DOCTOR', '/api/v1/opd-visits', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listLaboratoryOrders() {
    return roleApiFetch('DOCTOR', '/api/v1/lab-orders');
  },
  listRadiologyStudies() {
    return roleApiFetch('DOCTOR', '/api/v1/radiology/studies');
  },
  listDepartments() {
    return roleApiFetch('DOCTOR', '/api/v1/departments');
  },
};
