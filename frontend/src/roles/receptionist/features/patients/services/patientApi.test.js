import { it, vi, expect, describe, beforeEach } from 'vitest';

import {
  registerPatient,
  fetchGenderMasters,
  fetchPatientProfile,
  fetchPatientDirectory,
} from './patientApi';

const { apiFetchMock } = vi.hoisted(() => ({ apiFetchMock: vi.fn() }));

vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: () => ({ apiFetch: apiFetchMock }),
}));

function response(data, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => ({ success: status < 400, data }),
  };
}

function errorResponse(status, error) {
  return {
    ok: false,
    status,
    json: async () => ({ success: false, error }),
  };
}

describe('patientApi', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads the receptionist patient directory with paging parameters', async () => {
    apiFetchMock.mockResolvedValueOnce(response({ content: [], totalElements: 0 }));
    await expect(fetchPatientDirectory({ query: 'asha', status: 'ACTIVE', size: 50 })).resolves.toEqual(
      { content: [], totalElements: 0 }
    );
    expect(apiFetchMock).toHaveBeenCalledWith(
      '/api/v1/patients?page=0&size=50&q=asha&status=ACTIVE',
      { method: 'GET' }
    );
  });

  it('forwards an abort signal to patient directory requests', async () => {
    const controller = new AbortController();
    apiFetchMock.mockResolvedValueOnce(response({ content: [], totalElements: 0 }));

    await fetchPatientDirectory({ signal: controller.signal });

    expect(apiFetchMock).toHaveBeenCalledWith(
      '/api/v1/patients?page=0&size=100',
      { method: 'GET', signal: controller.signal }
    );
  });

  it('returns gender master content', async () => {
    apiFetchMock.mockResolvedValueOnce(response({ content: [{ id: 'g1', code: 'MALE' }] }));
    await expect(fetchGenderMasters()).resolves.toEqual([{ id: 'g1', code: 'MALE' }]);
  });

  it('loads patient details and linked registration records for the profile', async () => {
    apiFetchMock
      .mockResolvedValueOnce(response({ id: 'p1', uhid: 'UH-1' }))
      .mockResolvedValueOnce(response({ content: [{ id: 'c1', contactType: 'MOBILE' }] }))
      .mockResolvedValueOnce(response({ content: [{ id: 'i1', identifierType: 'Other Government ID' }] }))
      .mockResolvedValueOnce(response({ content: [{ id: 'g1', name: 'Female' }] }))
      .mockResolvedValueOnce(response({ content: [{ id: 'b1', name: 'O+' }] }));

    await expect(fetchPatientProfile('p1')).resolves.toMatchObject({
      patient: { id: 'p1', uhid: 'UH-1' },
      contacts: [{ id: 'c1', contactType: 'MOBILE' }],
      identifiers: [{ id: 'i1', identifierType: 'Other Government ID' }],
      genders: [{ id: 'g1', name: 'Female' }],
      bloodGroups: [{ id: 'b1', name: 'O+' }],
    });
    expect(apiFetchMock).toHaveBeenNthCalledWith(1, '/api/v1/patients/p1', { method: 'GET' });
    expect(apiFetchMock).toHaveBeenNthCalledWith(
      2,
      '/api/v1/patients/p1/contacts?page=0&size=100',
      { method: 'GET' }
    );
    expect(apiFetchMock).toHaveBeenNthCalledWith(
      3,
      '/api/v1/patients/p1/identifiers?page=0&size=100',
      { method: 'GET' }
    );
  });

  it('creates a patient using the backend patient endpoint', async () => {
    apiFetchMock.mockResolvedValueOnce(response({ id: 'p1', uhid: 'UH-1' }, 201));
    await expect(registerPatient({ firstName: 'Asha' })).resolves.toEqual({
      id: 'p1',
      uhid: 'UH-1',
      registrationWarnings: [],
    });
    expect(apiFetchMock).toHaveBeenCalledWith('/api/v1/patients', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ firstName: 'Asha' }),
    });
  });

  it('uploads each ID proof independently and lists partial failures by file name', async () => {
    const failedFile = new File(['%PDF-1.7'], 'failed-proof.pdf', { type: 'application/pdf' });
    const uploadedFile = new File(['%PDF-1.7'], 'uploaded-proof.pdf', { type: 'application/pdf' });
    apiFetchMock
      .mockResolvedValueOnce(response({ id: 'p1', uhid: 'UH-1' }, 201))
      .mockResolvedValueOnce(response(null, 413))
      .mockResolvedValueOnce(response({ id: 'd2' }, 201));

    const result = await registerPatient({
      firstName: 'Asha',
      idProofType: 'PAN Card',
      idProofDocuments: [failedFile, uploadedFile],
    }, 'registration-attempt');

    expect(apiFetchMock).toHaveBeenCalledTimes(3);
    expect(apiFetchMock.mock.calls[0][1].headers['Idempotency-Key']).toBe('registration-attempt');
    const uploadRequests = apiFetchMock.mock.calls.slice(1);
    uploadRequests.forEach(([path, options]) => {
      expect(path).toBe('/api/v1/patients/p1/documents');
      expect(options.body).toBeInstanceOf(FormData);
      expect(options.body.get('documentType')).toBe('PAN Card');
      expect(options.headers).toBeUndefined();
    });
    expect(uploadRequests.map(([, options]) => options.body.get('file').name)).toEqual([
      'failed-proof.pdf',
      'uploaded-proof.pdf',
    ]);
    expect(result.registrationWarnings).toEqual([
      'ID proof document "failed-proof.pdf" could not be uploaded. Please re-upload it.',
    ]);
  });

  it('surfaces backend validation details', async () => {
    apiFetchMock.mockResolvedValueOnce(
      errorResponse(400, {
        code: 'VALIDATION_ERROR',
        message: 'Request validation failed',
        details: ['mobileNumber: must match'],
      })
    );
    await expect(registerPatient({ firstName: 'Asha' })).rejects.toThrow(
      'Request validation failed: mobileNumber: must match'
    );
  });
});
