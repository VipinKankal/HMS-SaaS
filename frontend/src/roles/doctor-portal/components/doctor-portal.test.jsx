import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';
import { Route, Routes, useLocation, useNavigate, MemoryRouter } from 'react-router-dom';

import DoctorPortal from './doctor-portal';

const mocks = vi.hoisted(() => ({
  fetchDoctorAppointments: vi.fn(),
  startDoctorConsultation: vi.fn(),
}));

vi.mock('../../../services/sessionManager', () => ({
  getSessionManager: () => ({ getAuth: () => ({ accessToken: 'doctor-token' }) }),
}));
vi.mock('../services/doctorAppointmentApi', () => mocks);
vi.mock('./patient-profile', () => ({ default: () => null }));
vi.mock('./consultation-workspace', () => ({
  default: ({ appointmentId }) => <div>Consultation appointment: {appointmentId}</div>,
}));

function CurrentPath() {
  const { pathname, search } = useLocation();
  const navigate = useNavigate();
  return (
    <>
      <output aria-label="Current path">{pathname}{search}</output>
      <button onClick={() => navigate(-1)}>Back</button>
      <button onClick={() => navigate(1)}>Forward</button>
    </>
  );
}

function renderPortal(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/doctor/*" element={<DoctorPortal />} />
      </Routes>
      <CurrentPath />
    </MemoryRouter>,
  );
}

describe('DoctorPortal route state', () => {
  beforeEach(() => {
    mocks.fetchDoctorAppointments.mockResolvedValue([{
      id: 'appointment-1',
      appointmentId: 'appointment-1',
      patientId: 'patient-1',
      patientMrn: 'MRN-1',
      patientName: 'Test Patient',
      type: 'New consultation',
      status: 'Waiting',
      reason: 'Checkup',
    }]);
  });

  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('restores a consultation section and appointment ID from a direct URL', async () => {
    renderPortal('/doctor/consultations?appointmentId=appointment-1');

    expect(await screen.findByText('Consultation appointment: appointment-1')).toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent(
      '/doctor/consultations?appointmentId=appointment-1',
    );
  });

  it('updates the URL when navigating to another doctor workspace section', async () => {
    renderPortal('/doctor/consultations?appointmentId=appointment-1');
    await screen.findByText('Consultation appointment: appointment-1');

    fireEvent.click(screen.getByRole('button', { name: /^Appointments/ }));

    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent('/doctor/appointments');
    });
    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent(
        '/doctor/consultations?appointmentId=appointment-1',
      );
    });
    fireEvent.click(screen.getByRole('button', { name: 'Forward' }));
    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent('/doctor/appointments');
    });
  });

  it('does not show Browser Recovery in doctor navigation', () => {
    renderPortal('/doctor/dashboard');

    expect(screen.queryByRole('link', { name: 'Browser Recovery' })).toBeNull();
  });
});
