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
              patientId: 'patient-1',
              patientMrn: 'MRN-001',
              patientName: 'Patient One',
              scheduledStartAt: '2025-09-27T03:30:00Z',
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
        type: 'Follow-up',
        consultationFee: 650,
        currency: 'INR',
        status: 'Upcoming',
        readOnlyFee: true,
      },
    ]);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/appointments?page=0&size=100',
    );
  });

  it('treats a missing optional appointment collection as empty', async () => {
    roleApiFetch.mockResolvedValue({
      ok: false,
      status: 404,
      json: async () => ({ message: 'The requested resource was not found.' }),
    });

    await expect(fetchDoctorAppointments()).resolves.toEqual([]);
  });

  it('uses the doctor-scoped lifecycle endpoints and persists consultation drafts', async () => {
    const workspace = { appointment: { id: 'appointment-1' }, consultation: { status: 'DRAFT' } };
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: workspace }),
    });

    await expect(fetchDoctorConsultation('appointment-1')).resolves.toEqual(workspace);
    await expect(startDoctorConsultation('appointment-1')).resolves.toEqual(workspace);
    await expect(saveDoctorConsultationDraft('appointment-1', { chiefComplaint: 'Pain' }))
      .resolves.toEqual(workspace);
    await expect(completeDoctorConsultation('appointment-1')).resolves.toEqual(workspace);

    expect(roleApiFetch).toHaveBeenNthCalledWith(
      1, 'DOCTOR', '/api/v1/doctor/appointments/appointment-1/consultation'
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      2, 'DOCTOR', '/api/v1/doctor/appointments/appointment-1/start', { method: 'POST' }
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      3, 'DOCTOR', '/api/v1/doctor/appointments/appointment-1/consultation',
      { method: 'PUT', body: JSON.stringify({ chiefComplaint: 'Pain' }) }
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      4, 'DOCTOR', '/api/v1/doctor/appointments/appointment-1/complete', { method: 'POST' }
    );
  });
});
