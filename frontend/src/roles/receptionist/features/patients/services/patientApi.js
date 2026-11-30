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

export async function fetchPatientDirectory({ query = '', status = '', page = 0, size = 100 } = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (query) params.set('q', query);
  if (status) params.set('status', status);
  const response = await receptionistFetch(
    `/api/v1/patients?${params.toString()}`,
    { method: 'GET' }
  );
  return readApiResponse(response, 'Patient directory');
}

export async function fetchGenderMasters() {
  const response = await receptionistFetch('/api/v1/gender-masters?status=ACTIVE&page=0&size=50', {
    method: 'GET',
  });
  const payload = await readApiResponse(response, 'Gender masters');
  return payload?.content ?? [];
}

export async function fetchBloodGroupMasters() {
  const response = await receptionistFetch(
    '/api/v1/blood-group-masters?status=ACTIVE&page=0&size=50',
    { method: 'GET' }
  );
  const payload = await readApiResponse(response, 'Blood group masters');
  return payload?.content ?? [];
}

export async function fetchPatientProfile(patientId) {
  const encodedId = encodeURIComponent(patientId);
  const [patientResponse, contactsResponse, identifiersResponse] = await Promise.all([
    receptionistFetch(`/api/v1/patients/${encodedId}`, { method: 'GET' }),
    receptionistFetch(`/api/v1/patients/${encodedId}/contacts?page=0&size=100`, { method: 'GET' }),
    receptionistFetch(`/api/v1/patients/${encodedId}/identifiers?page=0&size=100`, { method: 'GET' }),
  ]);
  const [patient, contacts, identifiers, genders, bloodGroups] = await Promise.all([
    readApiResponse(patientResponse, 'Patient profile'),
    readApiResponse(contactsResponse, 'Patient contacts'),
    readApiResponse(identifiersResponse, 'Patient identifiers'),
    fetchGenderMasters(),
    fetchBloodGroupMasters(),
  ]);
  return {
    patient,
    contacts: contacts?.content ?? [],
    identifiers: identifiers?.content ?? [],
    genders,
    bloodGroups,
  };
}

export async function registerPatient(payload) {
  const { contacts = [], identifiers = [], consents = [], ...patientRequest } = payload;
  const response = await receptionistFetch('/api/v1/patients', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(patientRequest),
  });
  const patient = await readApiResponse(response, 'Patient registration');
  const linkedResults = await Promise.allSettled([
    ...contacts.map((contact) =>
      receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/contacts`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(contact),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient contact registration'))
    ),
    ...identifiers.map((identifier) =>
      receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/identifiers`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(identifier),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient identifier registration'))
    ),
    ...consents.map((consent) =>
      receptionistFetch(`/api/v1/patients/${encodeURIComponent(patient.id)}/consents`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(consent),
      }).then((linkedResponse) => readApiResponse(linkedResponse, 'Patient consent registration'))
    ),
  ]);
  const failures = linkedResults.filter((result) => result.status === 'rejected');
  return {
    ...patient,
    registrationWarnings: failures.map((result) => result.reason?.message || 'A linked patient detail was not saved.'),
  };
}
