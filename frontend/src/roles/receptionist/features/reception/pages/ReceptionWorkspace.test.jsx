import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { Route, Routes, useLocation, useNavigate, MemoryRouter } from 'react-router-dom';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { ReceptionWorkspace } from './ReceptionWorkspace';
import { fetchAdmissionsPage } from '../../ipd/services/ipdApi';
import { fetchAllPatientBills } from '../../billing/services/billingApi';
import { fetchPatientDirectory } from '../../patients/services/patientApi';
import {
  checkInAppointment,
  fetchAppointmentList,
  fetchAppointmentBookingContext,
} from '../../appointments/services/appointmentApi';

vi.mock('../../ipd/services/ipdApi', () => ({
  fetchAdmissionsPage: vi.fn(),
}));
vi.mock('../../appointments/services/appointmentApi', () => ({
  cancelAppointment: vi.fn(),
  checkInAppointment: vi.fn(),
  confirmAppointment: vi.fn(),
  fetchAppointmentList: vi.fn(),
  fetchAppointmentBookingContext: vi.fn(),
}));
vi.mock('../../billing/services/billingApi', () => ({
  fetchAllPatientBills: vi.fn(),
}));
vi.mock('../../patients/services/patientApi', () => ({
  fetchPatientDirectory: vi.fn(),
}));

vi.mock('../../patients/pages/PatientManagement', () => ({
  PatientManagement: ({ initialProfilePatientId, onProfileOpened }) => (
    <div>
      <output>Patient profile: {initialProfilePatientId || 'closed'}</output>
      <button onClick={() => onProfileOpened('patient-2')}>Open patient 2</button>
    </div>
  ),
}));
vi.mock('../../appointments/pages/AppointmentManagement', () => ({
  AppointmentManagement: () => <div>Appointment management page</div>,
}));
vi.mock('../../ipd/pages/IPDManagement', () => ({
  IPDManagement: () => <div>IPD management page</div>,
}));
vi.mock('../../../../../services/sessionManager', async (importOriginal) => ({
  ...await importOriginal(),
  hasSessionPermission: () => false,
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

function renderWorkspace(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/receptionist/*" element={<ReceptionWorkspace />} />
      </Routes>
      <CurrentPath />
    </MemoryRouter>,
  );
}

describe('ReceptionWorkspace route state', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchAdmissionsPage.mockResolvedValue({ content: [], totalElements: 0, totalPages: 0 });
    fetchAppointmentBookingContext.mockResolvedValue({ timezone: 'Asia/Kolkata' });
    fetchAppointmentList.mockResolvedValue({ content: [], totalElements: 0 });
    fetchAllPatientBills.mockResolvedValue({ content: [], totalElements: 0 });
    fetchPatientDirectory.mockResolvedValue({ content: [], totalElements: 0 });
  });

  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('restores appointments from the current URL after a direct navigation or refresh', () => {
    renderWorkspace('/receptionist/appointments');

    expect(screen.getByText('Appointment management page')).toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent('/receptionist/appointments');
  });

  it('restores patient profiles from the URL and reflects profile navigation', async () => {
    renderWorkspace('/receptionist/patients?patientId=patient-1');

    expect(screen.getByText('Patient profile: patient-1')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Open patient 2' }));

    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent(
        '/receptionist/patients?patientId=patient-2',
      );
    });
    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent(
        '/receptionist/patients?patientId=patient-1',
      );
    });
    fireEvent.click(screen.getByRole('button', { name: 'Forward' }));
    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent(
        '/receptionist/patients?patientId=patient-2',
      );
    });
  });

  it('updates the route when choosing a receptionist workspace section', async () => {
    renderWorkspace('/receptionist/patients');
    fireEvent.click(screen.getByRole('button', { name: 'Appointments' }));

    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent('/receptionist/appointments');
    });
  });

  it('does not show Browser Recovery in receptionist navigation', () => {
    renderWorkspace('/receptionist/appointments');

    expect(screen.queryByRole('link', { name: 'Browser Recovery' })).toBeNull();
  });

  it('shows IPD Management without sidebar submenu items', () => {
    renderWorkspace('/receptionist/ipd');

    expect(screen.getByRole('button', { name: 'IPD Management' })).toBeInTheDocument();
    expect(screen.getByText('IPD management page')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Ward & bed availability' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Admissions' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Discharges' })).toBeNull();
  });

  it('uses the backend admission pagination total instead of the returned page size', async () => {
    fetchAdmissionsPage.mockResolvedValue({
      content: [{ id: 'admission-one' }],
      totalElements: 143,
      totalPages: 143,
    });
    renderWorkspace('/receptionist/dashboard');

    await waitFor(() => {
      const card = screen.getByText('Inpatient services').closest('.stat-card');
      expect(within(card).getByText('143')).toBeInTheDocument();
    });
    expect(fetchAdmissionsPage).toHaveBeenCalledWith(
      { status: 'ADMITTED', page: 0, size: 1 },
      undefined,
      { signal: expect.any(AbortSignal) },
    );
  });

  it('prefers the filtered patient total for the patient-record dashboard count', async () => {
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-one' }],
      filteredTotalElements: 24,
      totalCount: 30,
      totalElements: 1,
    });
    renderWorkspace('/receptionist/dashboard');

    await waitFor(() => {
      const card = screen.getByText('Patient records').closest('.stat-card');
      expect(within(card).getByText('24')).toBeInTheDocument();
    });
    expect(fetchPatientDirectory).toHaveBeenCalledWith({
      page: 0,
      size: 1,
      signal: expect.any(AbortSignal),
    });
  });

  it('falls back to totalCount when the filtered patient total is absent', async () => {
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-one' }],
      totalCount: 24,
      totalElements: 1,
    });
    renderWorkspace('/receptionist/dashboard');

    await waitFor(() => {
      const card = screen.getByText('Patient records').closest('.stat-card');
      expect(within(card).getByText('24')).toBeInTheDocument();
    });
  });

  it('shows an unavailable IPD total when the census request fails', async () => {
    fetchAdmissionsPage.mockRejectedValue(new Error('Admissions unavailable'));
    renderWorkspace('/receptionist/dashboard');

    await waitFor(() => {
      const card = screen.getByText('Inpatient services').closest('.stat-card');
      expect(within(card).getByText('—')).toBeInTheDocument();
    });
  });

  it('matches the appointment management table and actions on the dashboard', async () => {
    fetchAppointmentList.mockResolvedValue({
      content: [{
        id: 'appointment-1',
        appointmentNumber: 'APT-000001',
        patientName: 'Asha Verma',
        doctorDisplayName: 'Dr. Rao',
        departmentName: 'Cardiology',
        status: 'BOOKED',
        scheduledStartAt: '2026-12-28T10:00:00+05:30',
      }],
      totalElements: 1,
    });
    renderWorkspace('/receptionist/dashboard');

    const table = await screen.findByRole('table');
    expect(within(table).getAllByRole('columnheader').map((header) => header.textContent)).toEqual([
      'TIME',
      'APPOINTMENT',
      'PATIENT',
      'DOCTOR',
      'DEPARTMENT',
      'STATUS',
      'ACTIONS',
    ]);
    expect(within(table).getByText('Cardiology')).toBeInTheDocument();

    expect(within(table).getByRole('button', { name: 'Confirm' })).toBeInTheDocument();
    expect(within(table).getByRole('button', { name: 'Check in' })).toBeInTheDocument();
    expect(within(table).getByRole('button', { name: 'Cancel' })).toBeInTheDocument();
    fireEvent.click(within(table).getByRole('button', { name: 'Check in' }));

    await waitFor(() => expect(checkInAppointment).toHaveBeenCalledWith('appointment-1'));
  });

  it('aborts dashboard list requests when navigating away from the overview', async () => {
    renderWorkspace('/receptionist/dashboard');
    await waitFor(() => expect(fetchAppointmentList).toHaveBeenCalled());
    const signal = fetchAppointmentList.mock.calls[0][0].signal;

    fireEvent.click(screen.getByRole('button', { name: 'Appointments' }));

    await waitFor(() => expect(signal.aborted).toBe(true));
  });
});
