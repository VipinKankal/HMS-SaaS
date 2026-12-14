import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';
import { Route, Routes, useLocation, useNavigate, MemoryRouter } from 'react-router-dom';

import { ReceptionWorkspace } from './ReceptionWorkspace';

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
});
