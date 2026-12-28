import {
  updatePatient as updateApiPatient,
  registerPatient as registerApiPatient,
  fetchGenderMasters as fetchApiGenderMasters,
  fetchPatientProfile as fetchApiPatientProfile,
  fetchPatientDirectory as fetchApiPatientDirectory,
  fetchPatientDocuments as fetchApiPatientDocuments,
  fetchBloodGroupMasters as fetchApiBloodGroupMasters,
  fetchPatientIdentifiers as fetchApiPatientIdentifiers,
  fetchPatientMobileDuplicate as fetchApiPatientMobileDuplicate,
  fetchPatientRegistrationContext as fetchApiPatientRegistrationContext,
} from '../../../services/patientApi';

export function fetchPatientDirectory(options) {
  return fetchApiPatientDirectory(options);
}

export function fetchPatientMobileDuplicate(mobileNumber, options) {
  return fetchApiPatientMobileDuplicate(mobileNumber, options);
}

export function fetchPatientRegistrationContext(options) {
  return fetchApiPatientRegistrationContext(options);
}

export function fetchGenderMasters(options) {
  return fetchApiGenderMasters(options);
}

export function fetchBloodGroupMasters(options) {
  return fetchApiBloodGroupMasters(options);
}

export function fetchPatientProfile(patientId, options) {
  return fetchApiPatientProfile(patientId, options);
}

export function fetchPatientIdentifiers(patientId, options) {
  return fetchApiPatientIdentifiers(patientId, options);
}

export function fetchPatientDocuments(patientId, options) {
  return fetchApiPatientDocuments(patientId, options);
}

export function updatePatient(patientId, request) {
  return updateApiPatient(patientId, request);
}

export function registerPatient(payload, documents, idempotencyKey) {
  return registerApiPatient(
    { ...payload, idProofDocuments: documents, idProofType: payload.idProofType },
    idempotencyKey
  );
}
