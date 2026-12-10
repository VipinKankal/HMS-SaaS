import { render, screen, cleanup } from '@testing-library/react';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

import { AppointmentManagement } from './AppointmentManagement';

const mocks = vi.hoisted(() => ({
  fetchAppointmentList: vi.fn(),
  cancelAppointment: vi.fn(),
  checkInAppointment: vi.fn(),
  confirmAppointment: vi.fn(),
}));

vi.mock('../services/appointmentApi', () => ({
  fetchAppointmentList: mocks.fetchAppointmentList,
  cancelAppointment: mocks.cancelAppointment,
  checkInAppointment: mocks.checkInAppointment,
  confirmAppointment: mocks.confirmAppointment,
}));

describe('AppointmentManagement', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.fetchAppointmentList.mockResolvedValue({
      content: [{
        id: 'appointment-1',
        appointmentNumber: 'APT-001',
        scheduledStartAt: '2026-12-10T12:00:00Z',
        bookedAt: '2026-12-10T11:15:00Z',
        patientName: 'Asha Verma',
        doctorDisplayName: 'Dr Cardio',
        departmentName: 'Cardiology',
        status: 'BOOKED',
      }],
    });
  });

  afterEach(cleanup);

  it('shows the server booking timestamp in the existing appointment record', async () => {
    render(<AppointmentManagement />);

    expect(await screen.findByText(/Booked/)).toBeTruthy();
    expect(screen.getByText('APT-001')).toBeTruthy();
    expect(mocks.fetchAppointmentList).toHaveBeenCalledWith({ size: 100 });
  });
});
