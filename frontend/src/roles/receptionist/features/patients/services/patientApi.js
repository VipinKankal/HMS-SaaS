import { getSessionManager } from '../../../../../services/sessionManager';

async function readApiResponse(response, label) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const message = body?.message || body?.error?.message;
    const details = Array.isArray(body?.error?.details) ? body.error.details : [];
    const summary = details.length > 0 ? `${message || 'Request failed'}: ${details.join('; ')}` : message;
    throw new Error(summary || `${label} request failed (${response.status}).`);
  }
  return body?.data ?? body;
}

function receptionistFetch(path, options) {
  return getSessionManager('RECEPTIONIST').apiFetch(path, options);
}

export async function fetchPatientDirectory({
  query = '', status = '', dateOfBirth = '', registrationMode = '', page = 0, size = 100,
  sort = ['createdAt,desc', 'id,desc'], signal,
} = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  (Array.isArray(sort) ? sort : [sort]).filter(Boolean).forEach((value) => params.append('sort', value));
  if (query) params.set('q', query);
  if (status) params.set('status', status);
  if (dateOfBirth) params.set('dateOfBirth', dateOfBirth);
  if (registrationMode) params.set('registrationMode', registrationMode);
  const response = await receptionistFetch(
    `/api/v1/patients?${params.toString()}`,
    { method: 'GET', ...(signal ? { signal } : {}) }
  );
  return readApiResponse(response, 'Patient directory');
}

export async function fetchPatientRegistrationContext({ signal } = {}) {
  const response = await receptionistFetch('/api/v1/patients/registration-context', {
    method: 'GET',
    ...(signal ? { signal } : {}),
  });
  return readApiResponse(response, 'Patient registration context');
}

export async function fetchPatientMobileDuplicate(mobileNumber) {
  const params = new URLSearchParams({ mobileNumber });
  const response = await receptionistFetch(
    `/api/v1/patients/duplicate-mobile?${params.toString()}`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Patient mobile duplicate check');
}

export async function fetchGenderMasters({ signal } = {}) {
  const response = await receptionistFetch('/api/v1/gender-masters?status=ACTIVE&page=0&size=50', {
    method: 'GET',
    ...(signal ? { signal } : {}),
  });
  const payload = await readApiResponse(response, 'Gender masters');
  return payload?.content ?? [];
}

export async function fetchBloodGroupMasters({ signal } = {}) {
  const response = await receptionistFetch(
    '/api/v1/blood-group-masters?status=ACTIVE&page=0&size=50',
    { method: 'GET', ...(signal ? { signal } : {}) }
  );
  const payload = await readApiResponse(response, 'Blood group masters');
  return payload?.content ?? [];
}

export async function fetchPatientProfile(patientId, { signal } = {}) {
  const encodedId = encodeURIComponent(patientId);
  const options = { method: 'GET', ...(signal ? { signal } : {}) };
  const [patientResponse, contactsResponse, identifiersResponse] = await Promise.all([
    receptionistFetch(`/api/v1/patients/${encodedId}`, options),
    receptionistFetch(`/api/v1/patients/${encodedId}/contacts?page=0&size=100`, options),
    receptionistFetch(`/api/v1/patients/${encodedId}/identifiers?page=0&size=100`, options),
  ]);
  const [patient, contacts, identifiers, genders, bloodGroups] = await Promise.all([
    readApiResponse(patientResponse, 'Patient profile'),
    readApiResponse(contactsResponse, 'Patient contacts'),
    readApiResponse(identifiersResponse, 'Patient identifiers'),
    fetchGenderMasters({ signal }),
    fetchBloodGroupMasters({ signal }),
  ]);
  return {
    patient,
    contacts: contacts?.content ?? [],
    identifiers: identifiers?.content ?? [],
    genders,
    bloodGroups,
  };
}

export async function fetchPatientIdentifiers(patientId, { reveal = false, signal } = {}) {
  const query = new URLSearchParams({ page: '0', size: '100' });
  if (reveal) query.set('reveal', 'true');
  const response = await receptionistFetch(
    `/api/v1/patients/${encodeURIComponent(patientId)}/identifiers?${query}`,
    { method: 'GET', ...(signal ? { signal } : {}) }
  );
  const payload = await readApiResponse(response, 'Patient identifiers');
  return payload?.content ?? [];
}

export async function fetchPatientDocuments(patientId, { signal } = {}) {
  const response = await receptionistFetch(
    `/api/v1/patients/${encodeURIComponent(patientId)}/documents`,
    { method: 'GET', ...(signal ? { signal } : {}) }
  );
  return readApiResponse(response, 'Patient documents');
}

export async function updatePatient(patientId, patientRequest) {
  const response = await receptionistFetch(`/api/v1/patients/${encodeURIComponent(patientId)}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(patientRequest),
  });
  if (response.status === 401) {
    throw new Error('Your session has expired. Please sign in again.');
  }
  return readApiResponse(response, 'Patient update');
}

export async function registerPatient(
  payload,
  idempotencyKey,
  retryOperationIds = null,
  uploadedDocumentCount = 0
) {
  const {
    contacts = [],
    identifiers = [],
    consents = [],
    idProofDocuments = [],
    idProofType = '',
    ...patientRequest
  } = payload;
  const response = await receptionistFetch('/api/v1/patients', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {}),
    },
    body: JSON.stringify(patientRequest),
  });
  const patient = await readApiResponse(response, 'Patient registration');
  const linkedOperations = [
    ...contacts.map((contact, index) => ({
      id: `contact:${index}`,
      label: 'Patient contact',
      request: (operationKey) => receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/contacts`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(operationKey ? { 'Idempotency-Key': operationKey } : {}),
        },
        body: JSON.stringify(contact),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient contact registration')),
    })),
    ...identifiers.map((identifier, index) => ({
      id: `identifier:${index}`,
      label: 'Patient identifier',
      request: (operationKey) => receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/identifiers`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(operationKey ? { 'Idempotency-Key': operationKey } : {}),
        },
        body: JSON.stringify(identifier),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient identifier registration')),
    })),
    ...consents.map((consent, index) => ({
      id: `consent:${index}`,
      label: 'Patient consent',
      request: (operationKey) => receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/consents`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(operationKey ? { 'Idempotency-Key': operationKey } : {}),
        },
        body: JSON.stringify(consent),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient consent registration')),
    })),
    ...idProofDocuments.map((file, index) => ({
      id: `document:${index}`,
      label: `ID proof document "${file.name}"`,
      file,
      request: (operationKey) => {
        const formData = new FormData();
        formData.append('file', file, file.name);
        formData.append('documentType', idProofType);
        return receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/documents`, {
          method: 'POST',
          headers: operationKey ? { 'Idempotency-Key': operationKey } : undefined,
          body: formData,
        }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient ID proof upload'));
      },
    })),
  ];
  const operations = retryOperationIds
    ? linkedOperations.filter(({ id }) => retryOperationIds.includes(id))
    : linkedOperations;
  const linkedResults = await Promise.allSettled(
    operations.map(({ id, request }) =>
      Promise.resolve().then(() => request(idempotencyKey ? `${idempotencyKey}:${id}` : ''))
    )
  );
  const failedOperations = linkedResults.flatMap((result, index) =>
    result.status === 'rejected' ? [{ ...operations[index], error: result.reason }] : []
  );
  const uploadedCount = uploadedDocumentCount + linkedResults.reduce(
    (count, result, index) => count + (result.status === 'fulfilled' && operations[index].file ? 1 : 0),
    0
  );
  const result = {
    ...patient,
    registrationComplete: failedOperations.length === 0,
    uploadedDocumentCount: uploadedCount,
    registrationWarnings: failedOperations.map(({ label, error }) =>
      `${label} could not be saved: ${error?.message || 'Please retry.'}`
    ),
  };
  if (failedOperations.length > 0) {
    result.retryFailedOperations = () => registerPatient(
      payload,
      idempotencyKey,
      failedOperations.map(({ id }) => id),
      uploadedCount
    );
  }
  return result;
}
