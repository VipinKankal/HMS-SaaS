import {
  registerPatient as registerApiPatient,
  fetchGenderMasters as fetchApiGenderMasters,
  fetchPatientProfile as fetchApiPatientProfile,
  fetchPatientDirectory as fetchApiPatientDirectory,
  fetchBloodGroupMasters as fetchApiBloodGroupMasters,
  fetchPatientMobileDuplicate as fetchApiPatientMobileDuplicate,
} from '../../../services/patientApi';

export function fetchPatientDirectory(options) {
  return fetchApiPatientDirectory(options);
}

export function fetchPatientMobileDuplicate(mobileNumber, options) {
  return fetchApiPatientMobileDuplicate(mobileNumber, options);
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

export function registerPatient(payload, documents, idempotencyKey) {
  return registerApiPatient(
    { ...payload, idProofDocuments: documents, idProofType: payload.idProofType },
    idempotencyKey
  );
}
