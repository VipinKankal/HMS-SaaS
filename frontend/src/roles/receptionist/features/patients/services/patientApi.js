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
  query = '', status = '', page = 0, size = 100, signal,
} = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (query) params.set('q', query);
  if (status) params.set('status', status);
  const response = await receptionistFetch(
    `/api/v1/patients?${params.toString()}`,
    { method: 'GET', ...(signal ? { signal } : {}) }
  );
  return readApiResponse(response, 'Patient directory');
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

export async function registerPatient(payload, idempotencyKey) {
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
    ...contacts.map((contact) => ({
      request: () => receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/contacts`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(contact),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient contact registration')),
    })),
    ...identifiers.map((identifier) => ({
      request: () => receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/identifiers`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(identifier),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient identifier registration')),
    })),
    ...consents.map((consent) => ({
      request: () => receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/consents`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(consent),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient consent registration')),
    })),
    ...idProofDocuments.map((file) => ({
      file,
      request: () => {
        const formData = new FormData();
        formData.append('file', file, file.name);
        formData.append('documentType', idProofType);
        return receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/documents`, {
          method: 'POST',
          body: formData,
        }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient ID proof upload'));
      },
    })),
  ];
  const linkedResults = await Promise.allSettled(
    linkedOperations.map(({ request }) => Promise.resolve().then(request))
  );
  return {
    ...patient,
    registrationWarnings: linkedResults.flatMap((result, index) => {
      if (result.status !== 'rejected') return [];
      const { file } = linkedOperations[index];
      return [file
        ? `ID proof document "${file.name}" could not be uploaded. Please re-upload it.`
        : result.reason?.message || 'A linked patient detail was not saved.'];
    }),
  };
}
