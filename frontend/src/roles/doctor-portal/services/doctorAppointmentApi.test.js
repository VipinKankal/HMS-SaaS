import { it, vi, expect, describe, beforeEach } from 'vitest';

vi.mock('../../../services/roleApiClient.js', () => ({
  roleApiFetch: vi.fn(),
}));

import { roleApiFetch } from '../../../services/roleApiClient.js';
import {
  fetchDoctorAppointments,
  fetchDoctorConsultation,
  startDoctorConsultation,
  completeDoctorConsultation,
  searchDoctorInvestigations,
  fetchDoctorAppointmentsPage,
  saveDoctorConsultationDraft,
} from './doctorAppointmentApi.js';

describe('fetchDoctorAppointments', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('uses the doctor-scoped endpoint and returns an immutable fee snapshot', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          content: [
            {
              id: 'appointment-1',
              appointmentNumber: 'APT-001',
              patientGender: 'Not recorded',
              patientId: 'patient-1',
              patientMrn: 'MRN-001',
              patientName: 'Patient One',
              scheduledStartAt: '2025-09-27T03:30:00Z',
              checkedInAt: '2025-09-27T03:35:00Z',
              autoCheckedIn: true,
              consultationType: 'FOLLOW_UP',
              consultationFee: 650,
              currency: 'INR',
              status: 'CONFIRMED',
            },
          ],
        },
      }),
    });

    await expect(fetchDoctorAppointments()).resolves.toMatchObject([
      {
        id: 'appointment-1',
        appointmentNumber: 'APT-001',
        type: 'Follow-up',
        consultationFee: 650,
        currency: 'INR',
        status: 'Upcoming',
        checkedInAt: '2025-09-27T03:35:00Z',
        autoCheckedIn: true,
        readOnlyFee: true,
      },
    ]);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/appointments?page=0&size=100',
    );
  });

  it('surfaces a missing appointments endpoint', async () => {
    roleApiFetch.mockResolvedValue({
      ok: false,
      status: 404,
      json: async () => ({ message: 'The requested resource was not found.' }),
    });
    await expect(fetchDoctorAppointments()).rejects.toMatchObject({
      status: 404,
      message: 'The requested resource was not found.',
    });
  });

  it('preserves raw NO_SHOW status for consultation action guards', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: { content: [{
          id: 'appointment-no-show',
          status: 'NO_SHOW',
        }] },
      }),
    });

    await expect(fetchDoctorAppointments()).resolves.toMatchObject([
      { rawStatus: 'NO_SHOW', status: 'Cancelled' },
    ]);
  });

  it('requests one server page and preserves the backend page metadata', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          content: [{
            id: 'appointment-8',
            patientId: 'patient-8',
            patientName: 'Patient Eight',
            consultationType: 'CONSULTATION',
            status: 'WAITING',
          }],
          page: 1,
          size: 7,
          totalElements: 15,
          totalPages: 3,
        },
      }),
    });

    const result = await fetchDoctorAppointmentsPage({
      page: 1,
      size: 7,
      status: 'WAITING',
      type: 'FOLLOW_UP',
      query: 'Rohan Suresh Patil',
    });

    expect(result).toMatchObject({
      page: 1,
      size: 7,
      totalElements: 15,
      totalPages: 3,
      content: [{ id: 'appointment-8', status: 'Waiting' }],
    });
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/portal/appointments?page=1&size=7&status=WAITING&type=FOLLOW_UP&q=Rohan+Suresh+Patil',
    );
  });

  it('uses zero-based server pages and surfaces endpoint errors without client-side fallback', async () => {
    roleApiFetch.mockResolvedValue({
      ok: false,
      status: 404,
      json: async () => ({ message: 'Doctor appointments endpoint unavailable.' }),
    });

    await expect(fetchDoctorAppointmentsPage({ page: 0 })).rejects.toMatchObject({
      status: 404,
      message: 'Doctor appointments endpoint unavailable.',
    });
    expect(roleApiFetch).toHaveBeenCalledTimes(1);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/portal/appointments?page=0&size=7',
    );
  });

  it('uses the doctor-scoped lifecycle endpoints and persists consultation drafts', async () => {
    const workspace = { appointment: { id: 'appointment-1' }, consultation: { status: 'DRAFT' } };
    const request = {
      chiefComplaint: 'Pain',
      investigations: [{
        name: 'Outside MRI',
        modality: 'RADIOLOGY',
        source: 'EXTERNAL',
        catalogItemId: null,
        notes: 'Bring prior images',
        catalogRequested: true,
      }],
    };
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: workspace }),
    });

    await expect(fetchDoctorConsultation('appointment-1')).resolves.toEqual(workspace);
    await expect(startDoctorConsultation('appointment-1')).resolves.toEqual(workspace);
    await expect(saveDoctorConsultationDraft('appointment-1', request))
      .resolves.toEqual(workspace);
    await expect(completeDoctorConsultation('appointment-1', request))
      .resolves.toEqual(workspace);

    expect(roleApiFetch).toHaveBeenNthCalledWith(
      1, 'DOCTOR', '/api/v1/doctor/appointments/appointment-1/consultation'
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      2, 'DOCTOR', '/api/v1/doctor/appointments/appointment-1/start', { method: 'POST' }
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      3, 'DOCTOR', '/api/v1/doctor/appointments/appointment-1/consultation',
      { method: 'PUT', body: JSON.stringify(request) }
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      4, 'DOCTOR', '/api/v1/doctor/appointments/appointment-1/complete',
      { method: 'POST', body: JSON.stringify(request) }
    );
  });

  it('deduplicates consultation reads across a StrictMode effect replay', async () => {
    const workspace = { appointment: { id: 'appointment-1' }, consultation: { status: 'DRAFT' } };
    const body = { success: true, data: workspace };
    const response = {
      ok: true,
      clone: vi.fn(() => ({ ok: true, json: async () => body })),
      json: async () => body,
    };
    roleApiFetch.mockResolvedValue(response);
    const firstController = new AbortController();
    const secondController = new AbortController();

    const [firstResult, secondResult] = await Promise.all([
      fetchDoctorConsultation('appointment-1', { signal: firstController.signal }),
      fetchDoctorConsultation('appointment-1', { signal: secondController.signal }),
    ]);

    expect(firstResult).toEqual(workspace);
    expect(secondResult).toEqual(workspace);
    expect(roleApiFetch).toHaveBeenCalledTimes(1);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/appointments/appointment-1/consultation',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
  });

  it('searches the doctor-scoped in-house investigation catalog', async () => {
    const response = {
      items: [{ id: 'catalog-1', name: 'CBC', price: 250 }],
      returnedCount: 1,
      totalCount: 5,
      hasMore: true,
    };
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: response }),
    });

    await expect(searchDoctorInvestigations(' CBC '))
      .resolves.toEqual(response);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/investigations/search?q=CBC&page=1&size=5',
    );
  });

  it('keeps unpriced catalog items and server pagination metadata', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          items: [
            { id: 'priced', name: 'CBC' },
            { id: 'null-price', name: 'Panel' },
            { id: 'missing-price', name: 'Scan' },
            { id: 'zero-price', name: 'Zero' },
          ],
          returnedCount: 4,
          totalCount: 7,
          hasMore: true,
        },
      }),
    });

    await expect(searchDoctorInvestigations('')).resolves.toEqual({
      items: [
        { id: 'priced', name: 'CBC' },
        { id: 'null-price', name: 'Panel' },
        { id: 'missing-price', name: 'Scan' },
        { id: 'zero-price', name: 'Zero' },
      ],
      returnedCount: 4,
      totalCount: 7,
      hasMore: true,
    });
  });

  it('requests the default five-item catalog page and supports page and modality parameters', async () => {
    const response = { items: [], returnedCount: 0, totalCount: 0, hasMore: false };
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: response }),
    });

    await expect(searchDoctorInvestigations('')).resolves.toEqual(response);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/investigations/search?page=1&size=5',
    );
    await expect(searchDoctorInvestigations('CBC', {
      modality: 'LAB',
      page: 3,
      size: 5,
    })).resolves.toEqual(response);
    expect(roleApiFetch).toHaveBeenLastCalledWith(
      'DOCTOR',
      '/api/v1/doctor/investigations/search?q=CBC&modality=LAB&page=3&size=5',
    );
  });
});
