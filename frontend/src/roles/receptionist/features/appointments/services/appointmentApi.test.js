import { it, vi, expect, describe, beforeEach } from 'vitest';

import { roleApiFetch } from '../../../../../services/roleApiClient';
import { fetchDepartments, createAppointment, fetchBookingDoctors } from './appointmentApi';

vi.mock('../../../../../services/roleApiClient', () => ({
  roleApiFetch: vi.fn(),
}));

describe('appointment API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('submits appointment data through the receptionist role API without a client booking timestamp', async () => {
    const payload = {
      patientId: 'patient-1',
      departmentId: 'department-1',
      doctorId: 'doctor-1',
      appointmentTypeId: 'type-1',
      scheduledStartAt: '2026-12-11T04:00:00Z',
      scheduledEndAt: '2026-12-11T04:30:00Z',
      consultationMode: 'Hospital Visit',
      reason: null,
      notes: null,
    };
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => ({ data: { id: 'appointment-1' } }),
    });

    await createAppointment(payload);

    expect(roleApiFetch).toHaveBeenCalledWith('RECEPTIONIST', '/api/v1/appointments', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    expect(JSON.parse(roleApiFetch.mock.calls[0][2].body)).not.toHaveProperty('bookedAt');
  });

  it('loads appointment departments from the backend doctor-assignment directory', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: [{
        departmentId: '4c4a0000-0000-4000-8000-000000000001',
        departmentName: 'Cardiology',
      }] }),
    });

    await expect(fetchDepartments()).resolves.toEqual([{
        departmentId: '4c4a0000-0000-4000-8000-000000000001',
        departmentName: 'Cardiology',
        id: '4c4a0000-0000-4000-8000-000000000001',
        name: 'Cardiology',
      }]);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/departments/booking-options',
      { method: 'GET' }
    );
  });

  it('loads booking doctors only for the selected department through the receptionist API', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: [{ doctorId: 'doctor-1', firstName: 'Aniket' }] }),
    });

    await expect(fetchBookingDoctors('4c4a0000-0000-4000-8000-000000000001')).resolves.toEqual([
      { doctorId: 'doctor-1', firstName: 'Aniket' },
    ]);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/doctors/booking-options?departmentId=4c4a0000-0000-4000-8000-000000000001',
      { method: 'GET' }
    );
  });

  it('rejects doctor lookup without a department instead of issuing an unfiltered request', async () => {
    await expect(fetchBookingDoctors('')).rejects.toThrow(
      'Select a valid department before loading doctors.'
    );
    expect(roleApiFetch).not.toHaveBeenCalled();
  });

  it('rejects a department name or malformed id before calling the doctor API', async () => {
    await expect(fetchBookingDoctors('Cardiology')).rejects.toThrow(
      'Select a valid department before loading doctors.'
    );
    expect(roleApiFetch).not.toHaveBeenCalled();
  });

  it('surfaces doctor directory request failures', async () => {
    roleApiFetch.mockResolvedValue({
      ok: false,
      status: 503,
      json: async () => ({ message: 'Doctor directory unavailable' }),
    });

    await expect(fetchBookingDoctors('4c4a0000-0000-4000-8000-000000000001')).rejects.toThrow(
      'Doctor directory unavailable'
    );
  });

  it('rejects Department Master rows without a valid backend UUID', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: { content: [{ name: 'Cardiology' }] } }),
    });

    await expect(fetchDepartments()).rejects.toThrow(
      'Department list contains an invalid department record.'
    );
  });
});
