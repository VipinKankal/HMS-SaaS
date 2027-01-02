import '@testing-library/jest-dom/vitest';

import { useState } from 'react';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { Route, Routes, useLocation, useNavigate, MemoryRouter } from 'react-router-dom';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import DoctorPortal from './doctor-portal';

const mocks = vi.hoisted(() => ({
  fetchDoctorAppointments: vi.fn(),
  fetchDoctorAppointmentsPage: vi.fn(),
  fetchDoctorPatientsPage: vi.fn(),
  fetchDoctorDiagnosticsPage: vi.fn(),
  fetchDoctorDashboardSummary: vi.fn(),
  recordDoctorDiagnosticView: vi.fn(),
  fetchDoctorConsultation: vi.fn(),
  fetchDoctorProfile: vi.fn(),
  startDoctorConsultation: vi.fn(),
  fetchDoctorCareTemplates: vi.fn(),
  createDoctorCareTemplate: vi.fn(),
  updateDoctorCareTemplate: vi.fn(),
  updateDoctorCareTemplateFavorite: vi.fn(),
  deleteDoctorCareTemplate: vi.fn(),
}));

vi.mock('../../../services/sessionManager', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    getSessionManager: () => ({ getAuth: () => ({ accessToken: 'doctor-token' }) }),
  };
});
vi.mock('../services/doctorAppointmentApi', () => mocks);
vi.mock('../services/doctorPortalApi', async (importOriginal) => ({
  ...(await importOriginal()),
  fetchDoctorProfile: mocks.fetchDoctorProfile,
  fetchDoctorDashboardSummary: mocks.fetchDoctorDashboardSummary,
  fetchDoctorPatientsPage: mocks.fetchDoctorPatientsPage,
  fetchDoctorDiagnosticsPage: mocks.fetchDoctorDiagnosticsPage,
  recordDoctorDiagnosticView: mocks.recordDoctorDiagnosticView,
}));
vi.mock('../services/doctorCareTemplateApi', () => mocks);
vi.mock('./patient-profile', () => ({
  default: ({ patient, onStartConsultation }) => (
    <div>
      <h1>Patient history</h1>
      <span>History patient: {patient?.name || 'none'}</span>
      <button onClick={() => onStartConsultation('history-appointment')}>
        Start history consultation
      </button>
    </div>
  ),
}));
vi.mock('./consultation-workspace', () => {
  function MockConsultationWorkspace({ appointmentId, patient, onCompleted, onNavigate }) {
    const [completed, setCompleted] = useState(false);
    return (
      <div>
        Consultation appointment: {appointmentId}
        <span>Consultation patient: {patient?.name || 'none'}</span>
        <button onClick={() => {
          onCompleted?.({ appointment: { id: appointmentId } });
          setCompleted(true);
        }}>
          Complete mocked consultation
        </button>
        {completed && (
          <div role="dialog" aria-label="Prescription">
            <button onClick={() => onNavigate?.('Appointments')}>
              Close / Back to Appointments
            </button>
          </div>
        )}
      </div>
    );
  }
  return { default: MockConsultationWorkspace };
});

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
        <Route path="/404" element={<h1>404 Not Found</h1>} />
      </Routes>
      <CurrentPath />
    </MemoryRouter>,
  );
}

function makeAppointments(count) {
  return Array.from({ length: count }, (_, index) => ({
    id: `appointment-${index + 1}`,
    appointmentId: `appointment-${index + 1}`,
    appointmentNumber: `APT-${String(index + 1).padStart(3, '0')}`,
    patientId: `patient-${index + 1}`,
    patientMrn: `MRN-${index + 1}`,
    patientPhone: `+91 98765 4321${index}`,
    patientName: `Test Patient ${index + 1}`,
    patientAge: 30,
    patientGender: null,
    department: 'General Medicine',
    type: 'New consultation',
    status: 'Waiting',
    reason: 'Checkup',
  }));
}

function serverPage(items, page = 1, size = 7) {
  return {
    content: items.slice((page - 1) * size, page * size),
    page: page - 1,
    size,
    totalElements: items.length,
    totalPages: Math.max(1, Math.ceil(items.length / size)),
  };
}

describe('DoctorPortal route state', () => {
  beforeEach(() => {
    sessionStorage.clear();
    mocks.fetchDoctorProfile.mockResolvedValue({
      fullName: 'Dr. Aniket Kankal',
      department: 'Cardiology',
      hospitalName: 'General Hospital',
      branchName: 'East Wing',
    });
    mocks.fetchDoctorDashboardSummary.mockResolvedValue({
      assignedPatients: 12,
      appointments: 140,
      pendingConsults: 4,
      completedToday: 3,
      timeZone: 'Asia/Kolkata',
    });
    mocks.fetchDoctorCareTemplates.mockResolvedValue([]);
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
    mocks.fetchDoctorAppointmentsPage.mockImplementation(async ({ page, size }) =>
      serverPage(await mocks.fetchDoctorAppointments(), page + 1, size));
    mocks.fetchDoctorPatientsPage.mockImplementation(async ({ page, size }) => {
      const appointments = await mocks.fetchDoctorAppointments();
      const patients = appointments.map((item) => ({
        id: item.patientMrn,
        patientId: item.patientId,
        name: item.patientName,
        age: item.patientAge,
        gender: item.patientGender,
        phone: '',
        department: item.department,
        lastVisit: null,
        status: 'ACTIVE',
      }));
      return serverPage(patients, page, size);
    });
    mocks.fetchDoctorDiagnosticsPage.mockResolvedValue(serverPage(
      Array.from({ length: 5 }, (_, index) => ({
        id: `patient-${index + 1}`,
        patientId: `patient-${index + 1}`,
        name: `Test Patient ${index + 1}`,
        latestTest: ['Complete Blood Count', 'Chest X-Ray', 'Thyroid Profile', 'Lipid Profile', 'MRI Brain'][index],
        department: index % 2 ? 'RADIOLOGY' : 'PATHOLOGY',
        result: index === 0 ? 'Normal' : 'No acute findings',
        status: 'Completed',
        date: `${26 - index} Apr 2025`,
        recordCount: index + 1,
        reportCount: index + 1,
        patient: {
          id: `UHID-${index + 1}`,
          name: `Test Patient ${index + 1}`,
          age: 30 + index,
          gender: index % 2 ? 'Male' : 'Female',
        },
      })),
    ));
    mocks.recordDoctorDiagnosticView.mockResolvedValue(undefined);
    mocks.fetchDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1', status: 'IN_CONSULTATION' },
      consultation: { id: 'consultation-1', status: 'DRAFT', plan: 'Existing plan' },
    });
    mocks.startDoctorConsultation.mockResolvedValue({
      appointment: { id: 'appointment-1', status: 'IN_CONSULTATION' },
      consultation: { id: 'consultation-1', status: 'DRAFT' },
    });
  });

  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('keeps the bare doctor route on Dashboard', async () => {
    renderPortal('/doctor');

    expect(await screen.findByRole('heading', { name: 'Doctor Dashboard' })).toBeInTheDocument();
  });

  it('sends unknown doctor sections to the global 404 route', async () => {
    renderPortal('/doctor/not-a-section');

    expect(await screen.findByRole('heading', { name: '404 Not Found' })).toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent('/404');
  });

  it('shows the authenticated doctor identity and logout action', async () => {
    renderPortal('/doctor/dashboard');

    expect(await screen.findByText('Dr. Aniket Kankal')).toBeInTheDocument();
    expect(screen.getByText('Cardiology')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Account options' }));
    expect(screen.getByRole('button', { name: 'Logout' })).toBeInTheDocument();
  });

  it('shows the titled dashboard, server counts, and summary errors', async () => {
    renderPortal('/doctor/dashboard');

    expect(await screen.findByRole('heading', { name: 'Doctor Dashboard' })).toBeInTheDocument();
    expect(screen.getAllByText('140')).toHaveLength(2);
    expect(document.querySelector('.portal-nav-count')).toHaveTextContent('140');
    expect(screen.getAllByText('General Hospital · East Wing')).toHaveLength(2);

    cleanup();
    mocks.fetchDoctorDashboardSummary.mockRejectedValueOnce(new Error('Summary unavailable'));
    renderPortal('/doctor/dashboard');
    expect(await screen.findByRole('alert')).toHaveTextContent('Summary unavailable');
  });

  it('restores a consultation section and appointment ID from a direct URL', async () => {
    renderPortal('/doctor/consultations?appointmentId=appointment-1');

    expect(await screen.findByText('Consultation appointment: appointment-1')).toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent(
      '/doctor/consultations?appointmentId=appointment-1',
    );
  });

  it('keeps the completed consultation preview open before returning to refreshed appointments', async () => {
    mocks.fetchDoctorAppointmentsPage.mockResolvedValue(serverPage([{
      ...makeAppointments(1)[0],
      status: 'Completed',
      rawStatus: 'COMPLETED',
    }]));
    renderPortal('/doctor/consultations?appointmentId=appointment-1');

    fireEvent.click(await screen.findByRole('button', { name: 'Complete mocked consultation' }));

    expect(await screen.findByRole('dialog', { name: 'Prescription' })).toBeInTheDocument();
    await waitFor(() => {
      expect(mocks.fetchDoctorDashboardSummary).toHaveBeenCalledTimes(2);
    });
    expect(screen.getByLabelText('Current path')).toHaveTextContent(
      '/doctor/consultations?appointmentId=appointment-1',
    );
    fireEvent.click(screen.getByRole('button', { name: 'Close / Back to Appointments' }));
    expect(screen.getByLabelText('Current path')).toHaveTextContent('/doctor/appointments');
    expect(await screen.findByText('Completed')).toBeInTheDocument();
    expect(mocks.fetchDoctorAppointmentsPage).toHaveBeenCalled();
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

  it('starts the clicked appointment and opens its consultation route', async () => {
    mocks.fetchDoctorAppointments.mockResolvedValue(makeAppointments(2));
    mocks.startDoctorConsultation.mockResolvedValueOnce({
      appointment: { id: 'appointment-2', status: 'IN_CONSULTATION' },
      consultation: { id: 'consultation-2', status: 'DRAFT' },
    });
    renderPortal('/doctor/appointments');

    const startButton = await screen.findByRole('button', {
      name: 'Start consultation for Test Patient 2',
    });
    const appointmentRequestsBeforeStart = mocks.fetchDoctorAppointments.mock.calls.length;
    fireEvent.click(startButton);

    await waitFor(() => {
      expect(mocks.startDoctorConsultation).toHaveBeenCalledWith(
        'appointment-2',
        expect.objectContaining({ signal: expect.any(AbortSignal) }),
      );
      expect(screen.getByLabelText('Current path')).toHaveTextContent(
        '/doctor/consultations?appointmentId=appointment-2',
      );
      expect(mocks.fetchDoctorAppointments.mock.calls.length)
        .toBeGreaterThan(appointmentRequestsBeforeStart);
    });
    expect(await screen.findByText('Consultation appointment: appointment-2')).toBeInTheDocument();
  });

  it('labels an in-consultation appointment as resume', async () => {
    const appointment = {
      ...makeAppointments(1)[0],
      status: 'In Consultation',
      rawStatus: 'IN_CONSULTATION',
    };
    mocks.fetchDoctorAppointments.mockResolvedValue([appointment]);
    mocks.fetchDoctorAppointmentsPage.mockResolvedValue(serverPage([appointment]));
    mocks.startDoctorConsultation.mockResolvedValue({
      appointment: { id: appointment.id, status: 'IN_CONSULTATION' },
      consultation: { id: 'consultation-1', status: 'DRAFT' },
    });
    renderPortal('/doctor/appointments');

    expect(await screen.findByRole('button', { name: 'Resume consultation for Test Patient 1' }))
      .toHaveTextContent('Resume consultation');
    fireEvent.click(screen.getByRole('button', { name: 'Resume consultation for Test Patient 1' }));
    await waitFor(() => {
      expect(mocks.startDoctorConsultation).toHaveBeenCalledWith(
        appointment.appointmentId,
        expect.objectContaining({ signal: expect.any(AbortSignal) }),
      );
    });
  });

  it('surfaces a forbidden start without navigating to a stale consultation', async () => {
    mocks.startDoctorConsultation.mockRejectedValueOnce(
      Object.assign(new Error('Missing required permission: CONSULTATION_CREATE'), { status: 403 }),
    );
    renderPortal('/doctor/appointments');

    fireEvent.click(await screen.findByRole('button', {
      name: 'Start consultation for Test Patient',
    }));

    expect(await screen.findByText('Missing required permission: CONSULTATION_CREATE'))
      .toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent('/doctor/appointments');
    expect(screen.queryByText(/Consultation appointment:/)).not.toBeInTheDocument();
  });

  it('keeps Start consultation enabled unless an appointment is cancelled or completed', async () => {
    mocks.fetchDoctorAppointments.mockResolvedValue([{
      ...makeAppointments(1)[0],
      rawStatus: 'NO_SHOW',
      status: 'Cancelled',
    }]);

    renderPortal('/doctor/appointments');

    expect(await screen.findByRole('button', {
      name: 'Start consultation for Test Patient 1',
    })).toBeEnabled();
  });

  it('does not render a start action for cancelled or completed appointments', async () => {
    const appointments = ['CANCELLED', 'COMPLETED'].map((rawStatus, index) => ({
      ...makeAppointments(1)[0],
      id: `terminal-${index}`,
      appointmentId: `terminal-${index}`,
      appointmentNumber: rawStatus === 'COMPLETED' ? 'APT-COMPLETED' : 'APT-CANCELLED',
      patientName: `Terminal Patient ${index}`,
      rawStatus,
      status: rawStatus === 'COMPLETED' ? 'Completed' : 'Cancelled',
    }));
    mocks.fetchDoctorAppointmentsPage.mockResolvedValue(serverPage(appointments));

    renderPortal('/doctor/appointments');

    await screen.findByText('APT-CANCELLED');
    expect(screen.queryByRole('button', {
      name: /Start consultation for Terminal Patient/,
    })).not.toBeInTheDocument();
  });

  it('keeps the paginated row patient during the consultation handoff', async () => {
    const pagedAppointment = {
      ...makeAppointments(1)[0],
      id: 'appointment-999',
      appointmentId: 'appointment-999',
      appointmentNumber: 'APT-999',
      patientId: 'patient-999',
      patientMrn: 'MRN-999',
      patientName: 'Paginated Patient',
    };
    mocks.fetchDoctorAppointmentsPage.mockResolvedValue(serverPage([pagedAppointment]));
    mocks.startDoctorConsultation.mockResolvedValueOnce({
      appointment: { id: 'appointment-999', status: 'IN_CONSULTATION' },
      consultation: { id: 'consultation-999', status: 'DRAFT' },
    });
    renderPortal('/doctor/appointments');

    fireEvent.click(await screen.findByRole('button', {
      name: 'Start consultation for Paginated Patient',
    }));

    expect(await screen.findByText('Consultation appointment: appointment-999'))
      .toBeInTheDocument();
    expect(screen.getByText('Consultation patient: Paginated Patient')).toBeInTheDocument();
  });

  it('shows seven appointments per page with page totals', async () => {
    mocks.fetchDoctorAppointments.mockResolvedValue(makeAppointments(11));
    renderPortal('/doctor/appointments');

    expect(await screen.findByRole('columnheader', { name: 'Appointment ID' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Patient ID' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Mobile' })).toBeInTheDocument();
    expect(screen.queryByRole('columnheader', { name: 'Consultation fee' })).not.toBeInTheDocument();
    expect(screen.getByText('MRN-1')).toBeInTheDocument();
    expect(screen.getByText('+91 98765 43210')).toBeInTheDocument();
    expect(screen.getByText('APT-001')).toBeInTheDocument();
    expect(await screen.findByText('Showing 1–7 of 11 appointments · Page 1 of 2'))
      .toBeInTheDocument();
    expect(screen.getAllByRole('row')).toHaveLength(8);
    fireEvent.click(screen.getByRole('button', { name: 'Go to page 2' }));

    expect(await screen.findByText('Showing 8–11 of 11 appointments · Page 2 of 2'))
      .toBeInTheDocument();
    expect(screen.getAllByRole('row')).toHaveLength(5);
  });

  it('renders the hospital and branch kicker once on the appointments page', async () => {
    renderPortal('/doctor/appointments');

    await screen.findByRole('heading', { name: 'Appointments' });
    expect(screen.getAllByText('General Hospital · East Wing')).toHaveLength(1);
  });

  it('deduplicates identical hospital and branch branding', async () => {
    mocks.fetchDoctorProfile.mockResolvedValueOnce({
      fullName: 'Dr. Aniket Kankal',
      hospitalName: 'Gajanan Hospital',
      branchName: 'Gajanan Hospital',
    });
    renderPortal('/doctor/dashboard');

    expect(await screen.findAllByText('Gajanan Hospital', { exact: true })).toHaveLength(2);
    expect(screen.queryByText('Gajanan Hospital · Gajanan Hospital')).not.toBeInTheDocument();
  });

  it('highlights the newest non-cancelled appointment, using ID as a timestamp tie-breaker', async () => {
    const appointments = [
      {
        ...makeAppointments(1)[0],
        id: 'appointment-a',
        appointmentId: 'appointment-a',
        rawStatus: 'BOOKED',
        scheduledStartAt: '2026-03-01T10:00:00Z',
      },
      {
        ...makeAppointments(1)[0],
        id: 'appointment-z',
        appointmentId: 'appointment-z',
        appointmentNumber: 'APT-Z',
        rawStatus: 'CANCELLED',
        status: 'Cancelled',
        scheduledStartAt: '2026-03-02T10:00:00Z',
      },
      {
        ...makeAppointments(1)[0],
        id: 'appointment-b',
        appointmentId: 'appointment-b',
        appointmentNumber: 'APT-B',
        rawStatus: 'WAITING',
        scheduledStartAt: '2026-03-01T10:00:00Z',
      },
    ];
    mocks.fetchDoctorAppointmentsPage.mockResolvedValue(serverPage(appointments));

    renderPortal('/doctor/appointments');

    const row = (await screen.findByText('APT-B')).closest('tr');
    expect(within(row).getByText('Recent')).toBeInTheDocument();
    expect(row).toHaveClass('portal-recent-appointment');
    expect(screen.queryByText('Recent', { selector: 'td' })).not.toBeInTheDocument();
  });

  it('sends appointment filter and search to the server and resets its page to zero', async () => {
    mocks.fetchDoctorAppointmentsPage.mockResolvedValue({
      ...serverPage(makeAppointments(1)),
      page: 1,
      totalElements: 8,
      totalPages: 2,
      content: makeAppointments(1),
    });
    renderPortal('/doctor/appointments');
    await screen.findByText('APT-001');
    fireEvent.click(screen.getByRole('button', { name: 'Go to page 2' }));
    await waitFor(() => {
      expect(mocks.fetchDoctorAppointmentsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 1 }),
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'Follow-up' }));
    await waitFor(() => {
      expect(mocks.fetchDoctorAppointmentsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 0, type: 'FOLLOW_UP' }),
      );
    });
    fireEvent.change(screen.getByPlaceholderText('Search patient or reason'), {
      target: { value: 'headache' },
    });
    await waitFor(() => {
      expect(mocks.fetchDoctorAppointmentsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 0, type: 'FOLLOW_UP', query: 'headache' }),
      );
    });
    fireEvent.click(screen.getByRole('button', { name: 'Consultation' }));
    await waitFor(() => {
      expect(mocks.fetchDoctorAppointmentsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 0, type: 'CONSULTATION' }),
      );
    });
    fireEvent.click(screen.getByRole('button', { name: 'Waiting' }));
    await waitFor(() => {
      expect(mocks.fetchDoctorAppointmentsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 0, status: 'WAITING' }),
      );
    });
    fireEvent.click(screen.getByRole('button', { name: 'Completed' }));
    await waitFor(() => {
      expect(mocks.fetchDoctorAppointmentsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 0, status: 'COMPLETED' }),
      );
    });
  });

  it('offers Reset filters for an empty server result', async () => {
    mocks.fetchDoctorAppointmentsPage.mockResolvedValue(serverPage([]));
    renderPortal('/doctor/appointments');
    await screen.findByText('No appointments match your filters.');

    fireEvent.click(screen.getByRole('button', { name: 'Reset filters' }));

    expect(screen.getByRole('button', { name: 'All' })).toHaveClass('selected');
    expect(screen.getByPlaceholderText('Search patient or reason')).toHaveValue('');
  });

  it('uses the paginated appointment patient instead of another patient in the local list', async () => {
    const pagedAppointment = {
      ...makeAppointments(1)[0],
      id: 'appointment-999',
      appointmentId: 'appointment-999',
      appointmentNumber: 'APT-999',
      patientId: 'patient-999',
      patientMrn: 'MRN-999',
      patientName: 'Paginated Patient',
    };
    mocks.fetchDoctorAppointmentsPage.mockResolvedValue(serverPage([pagedAppointment]));

    renderPortal('/doctor/appointments');

    const row = (await screen.findByText('APT-999')).closest('tr');
    expect(within(row).getByText('Paginated Patient')).toBeInTheDocument();
    expect(within(row).queryByText('Test Patient')).not.toBeInTheDocument();
  });

  it('shows seven patients per page with page totals', async () => {
    mocks.fetchDoctorAppointments.mockResolvedValue(makeAppointments(11));
    renderPortal('/doctor/patients');

    expect(await screen.findByText('Showing 1–7 of 11 patients · Page 1 of 2'))
      .toBeInTheDocument();
    expect(screen.getAllByRole('row')).toHaveLength(8);
    fireEvent.click(screen.getByRole('button', { name: 'Go to page 2' }));

    expect(await screen.findByText('Showing 8–11 of 11 patients · Page 2 of 2'))
      .toBeInTheDocument();
    expect(screen.getAllByRole('row')).toHaveLength(5);
  });

  it('sends the selected patient filter and uses its server page results', async () => {
    renderPortal('/doctor/my-patients');
    const filter = screen.getByRole('button', { name: 'Follow-up Due' });
    fireEvent.click(filter);

    await waitFor(() => {
      expect(mocks.fetchDoctorPatientsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ status: 'FOLLOW_UP_DUE', page: 1 }),
      );
    });
  });

  it('opens the selected patient history from the patient directory View action', async () => {
    mocks.fetchDoctorAppointments.mockResolvedValue(makeAppointments(2));
    renderPortal('/doctor/patients');

    await screen.findByText('Test Patient 1');
    fireEvent.click(screen.getAllByRole('button', { name: 'View' })[1]);

    expect(await screen.findByRole('heading', { name: 'Patient history' })).toBeInTheDocument();
    expect(screen.getByText('History patient: Test Patient 2')).toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent('/doctor/patient-history');
    expect(screen.getByLabelText('Current path')).toHaveTextContent('patientId=patient-2');
  });

  it('restores the requested patient when loading a patient-history URL directly', async () => {
    mocks.fetchDoctorAppointments.mockResolvedValue(makeAppointments(2));
    renderPortal('/doctor/patient-history?patientId=patient-2');

    expect(await screen.findByText('History patient: Test Patient 2')).toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent('patientId=patient-2');
  });

  it('passes the history appointment into the consultation route', async () => {
    renderPortal('/doctor/patient-history?patientId=patient-1');
    fireEvent.click(await screen.findByRole('button', { name: 'Start history consultation' }));

    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent(
        '/doctor/consultations?appointmentId=history-appointment',
      );
    });
  });

  it('shows the report count and page total', async () => {
    renderPortal('/doctor/lab-radiology');

    expect(await screen.findByText('Showing 1–5 of 5 patients · Page 1 of 1'))
      .toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Patient' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Latest Report Date' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Tests' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Department' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Status' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Actions' })).toBeInTheDocument();
    expect(screen.getByText('UHID-1 · 30 / Female')).toBeInTheDocument();
    expect(screen.getByText('1 record · 1 finalized report')).toBeInTheDocument();
    expect(screen.getByPlaceholderText('Search patient, test, or result...')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'All' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: 'Pathology' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Radiology' })).toBeInTheDocument();
    expect(within(screen.getByRole('group', { name: 'Diagnostic report scope' }))
      .getByRole('button', { name: 'My Patients' })).toHaveAttribute('aria-pressed', 'true');
    expect(mocks.fetchDoctorDiagnosticsPage).toHaveBeenCalledWith(
      expect.objectContaining({ scope: 'MY_PATIENTS' }),
    );
    expect(screen.getAllByRole('button', { name: /View Reports/ })).toHaveLength(5);
    expect(screen.getAllByRole('row')).toHaveLength(6);
  });

  it('switches from My Patients to branch-wide diagnostic reports', async () => {
    renderPortal('/doctor/lab-radiology');
    const scope = screen.getByRole('group', { name: 'Diagnostic report scope' });

    fireEvent.click(within(scope).getByRole('button', { name: 'All Branch' }));

    await waitFor(() => {
      expect(mocks.fetchDoctorDiagnosticsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ scope: 'ALL_BRANCH', page: 1 }),
      );
    });
    expect(within(scope).getByRole('button', { name: 'All Branch' }))
      .toHaveAttribute('aria-pressed', 'true');

    fireEvent.click(within(scope).getByRole('button', { name: 'My Patients' }));
    await waitFor(() => {
      expect(mocks.fetchDoctorDiagnosticsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ scope: 'MY_PATIENTS', page: 1 }),
      );
    });
  });

  it('shows and audits an unknown external radiology order once per UI session', async () => {
    mocks.fetchDoctorDiagnosticsPage.mockResolvedValue({
      ...serverPage([{
        id: 'patient-x',
        patientId: 'patient-x',
        name: 'Chest X-Ray',
        latestTest: 'Chest X-Ray',
        department: 'RADIOLOGY',
        result: 'Pending validation',
        status: 'Pending',
        date: '26 Apr 2025',
        recordCount: 1,
        reportCount: 0,
        reportId: null,
        orderId: 'order-x',
        crossDoctor: true,
        orderingDoctorId: null,
        orderingDoctorName: 'Unknown/external',
        resultPermissionGranted: true,
        patient: { id: 'UHID-X', name: 'Patient X', age: 42, gender: 'Male' },
      }]),
      resultPermissionGranted: true,
    });
    renderPortal('/doctor/lab-radiology');
    fireEvent.click(within(screen.getByRole('group', { name: 'Diagnostic report scope' }))
      .getByRole('button', { name: 'All Branch' }));
    await waitFor(() => {
      expect(mocks.fetchDoctorDiagnosticsPage).toHaveBeenLastCalledWith(
        expect.objectContaining({ scope: 'ALL_BRANCH' }),
      );
    });
    expect(await screen.findByText('Ordered by Unknown/external')).toBeInTheDocument();

    fireEvent.click(await screen.findByRole('button', { name: /View Reports/ }));
    expect(await screen.findByText('Ordered by Unknown/external · read-only')).toBeInTheDocument();
    expect(screen.getByText('Pending validation')).toBeInTheDocument();
    expect(mocks.recordDoctorDiagnosticView).toHaveBeenCalledTimes(1);
    expect(mocks.recordDoctorDiagnosticView).toHaveBeenCalledWith(
      expect.objectContaining({ patientId: 'patient-x', reportId: null, orderId: 'order-x' }),
    );

    fireEvent.click(screen.getByRole('button', { name: 'Close report' }));
    fireEvent.click(screen.getByRole('button', { name: /View Reports/ }));
    await screen.findByRole('dialog');
    expect(mocks.recordDoctorDiagnosticView).toHaveBeenCalledTimes(1);
  });

  it('shows a diagnostic loading skeleton and a retry action after failure', async () => {
    mocks.fetchDoctorDiagnosticsPage.mockReturnValueOnce(new Promise(() => {}));
    renderPortal('/doctor/lab-radiology');

    expect(await screen.findByText('Loading diagnostic reports…')).toBeInTheDocument();
    expect(document.querySelectorAll('.portal-diagnostic-skeleton')).toHaveLength(5);
    cleanup();

    mocks.fetchDoctorDiagnosticsPage.mockRejectedValueOnce(new Error('Diagnostic records could not be loaded.'));
    renderPortal('/doctor/lab-radiology');
    expect(await screen.findByRole('alert')).toHaveTextContent('Diagnostic records could not be loaded.');

    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));

    expect(await screen.findByText('Complete Blood Count')).toBeInTheDocument();
  });

  it('shows a clean empty state for a completed empty diagnostic search', async () => {
    mocks.fetchDoctorDiagnosticsPage.mockResolvedValueOnce(serverPage([]));
    renderPortal('/doctor/lab-radiology');

    expect(await screen.findByText('No in-house Lab & Radiology reports match your search.'))
      .toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Retry' })).not.toBeInTheDocument();
  });

  it('shows a clear message when lab result permission is absent', async () => {
    mocks.fetchDoctorDiagnosticsPage.mockResolvedValueOnce({
      ...serverPage([]),
      resultPermissionGranted: false,
    });
    renderPortal('/doctor/lab-radiology');

    expect(await screen.findByRole('alert'))
      .toHaveTextContent('missing the LAB_RESULT_VIEW permission');
  });

  it('does not show Browser Recovery in doctor navigation', () => {
    renderPortal('/doctor/dashboard');

    expect(screen.queryByRole('link', { name: 'Browser Recovery' })).toBeNull();
  });

  it('shows only the category in the care-template card badge', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'Seasonal',
      description: 'Review next week',
      favorite: false,
      medicines: [{ medicineName: 'Cetirizine' }, { medicineName: 'Saline spray' }],
      updatedAt: '2025-01-01T00:00:00.000Z',
    }]);
    renderPortal('/doctor/templates');

    const card = (await screen.findByRole('heading', { name: 'Seasonal care' })).closest('article');
    expect(within(card).getByText('Seasonal', { exact: true })).toBeInTheDocument();
    expect(within(card).queryByText(/v\d+\.\d+/)).not.toBeInTheDocument();
    expect(within(card).getByText(/2 medicines · Updated .+ ago/)).toBeInTheDocument();
    expect(within(card).getByTitle('Reusable draft · no patient identity')).toBeInTheDocument();
  });

  it('uses the creation time when update time is absent and omits unavailable dates', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([
      {
        id: 'template-with-created-time',
        name: 'Created template',
        category: 'Seasonal',
        description: '',
        medicines: [],
        createdAt: '2025-01-01T00:00:00.000Z',
      },
      {
        id: 'template-without-time',
        name: 'Undated template',
        category: 'Seasonal',
        description: '',
        medicines: [],
      },
    ]);
    renderPortal('/doctor/templates');

    const createdCard = (await screen.findByRole('heading', { name: 'Created template' }))
      .closest('article');
    expect(within(createdCard).getByText(/0 medicines · Updated .+ ago/)).toBeInTheDocument();
    const undatedCard = screen.getByRole('heading', { name: 'Undated template' }).closest('article');
    expect(within(undatedCard).getByText('0 medicines')).toBeInTheDocument();
  });

  it('searches template details and paginates filtered and favorite results', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue(Array.from({ length: 14 }, (_, index) => ({
      id: `template-${index + 1}`,
      name: `Template ${index + 1}`,
      category: 'General Medicine',
      customCategoryLabel: index === 13 ? 'Custom winter' : '',
      description: index === 13 ? 'Review in one week' : 'Routine care',
      favorite: index % 2 === 0,
      medicines: [{ medicineName: `Medicine ${index + 1}` }],
    })));
    renderPortal('/doctor/templates');

    expect(await screen.findByText('Showing 1–9 of 14 templates · Page 1 of 2'))
      .toBeInTheDocument();
    expect(screen.getAllByRole('article')).toHaveLength(9);
    fireEvent.click(screen.getByRole('button', { name: 'Go to page 2' }));
    expect(await screen.findByRole('heading', { name: 'Template 14' })).toBeInTheDocument();
    expect(screen.getAllByRole('article')).toHaveLength(5);

    const searchInput = screen.getByRole('textbox', { name: 'Search templates' });
    fireEvent.change(searchInput, { target: { value: 'Medicine 14' } });
    expect(await screen.findByRole('heading', { name: 'Template 14' })).toBeInTheDocument();
    expect(screen.getByText('Showing 1–1 of 1 templates · Page 1 of 1')).toBeInTheDocument();
    fireEvent.change(searchInput, { target: { value: 'no matching template' } });
    await screen.findByRole('button', { name: 'Clear search' });
    fireEvent.change(searchInput, { target: { value: 'Custom winter' } });
    expect(await screen.findByRole('heading', { name: 'Template 14' })).toBeInTheDocument();
    fireEvent.change(searchInput, { target: { value: 'no matching template' } });
    await screen.findByRole('button', { name: 'Clear search' });
    fireEvent.change(searchInput, { target: { value: 'Review in one week' } });
    expect(await screen.findByRole('heading', { name: 'Template 14' })).toBeInTheDocument();
    fireEvent.change(searchInput, { target: { value: 'no matching template' } });
    fireEvent.click(await screen.findByRole('button', { name: 'Clear search' }));
    expect(await screen.findByText('Showing 1–9 of 14 templates · Page 1 of 2'))
      .toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Go to page 2' }));
    fireEvent.mouseDown(screen.getByRole('combobox', { name: 'Templates per page' }));
    fireEvent.click(await screen.findByRole('option', { name: '12' }));
    expect(screen.getByText('Showing 1–12 of 14 templates · Page 1 of 2')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Favorites' }));
    expect(screen.getByText('Showing 1–7 of 7 templates · Page 1 of 1')).toBeInTheDocument();
  });

  it('only shows and validates custom category when Other / Custom is selected', async () => {
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));

    expect(screen.queryByLabelText('Custom category')).not.toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });
    expect(screen.getByLabelText('Custom category')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Template name'), { target: { value: 'Seasonal care' } });
    fireEvent.change(screen.getByLabelText('Instructions'), { target: { value: 'Review in one week' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));

    expect(await screen.findByText('Custom category name is required')).toBeInTheDocument();
    expect(mocks.createDoctorCareTemplate).not.toHaveBeenCalled();
  });

  it('trims and submits custom category name, and clears it when category changes', async () => {
    mocks.createDoctorCareTemplate.mockResolvedValue({
      id: 'template-1',
      name: 'Seasonal care',
      category: 'Seasonal',
      description: 'Review in one week',
      favorite: false,
    });
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });
    fireEvent.change(screen.getByLabelText('Custom category'), { target: { value: '  Seasonal  ' } });
    fireEvent.change(screen.getByLabelText('Template name'), { target: { value: 'Seasonal care' } });
    fireEvent.change(screen.getByLabelText('Instructions'), { target: { value: 'Review in one week' } });
    fireEvent.change(screen.getByLabelText('Medicine name'), { target: { value: ' Cetirizine ' } });
    fireEvent.change(screen.getByLabelText('Dose'), { target: { value: ' 1 tablet ' } });
    fireEvent.change(screen.getByLabelText('Frequency'), { target: { value: ' 1-0-0 ' } });
    fireEvent.change(screen.getByLabelText('Qty'), { target: { value: '12' } });
    fireEvent.click(screen.getByRole('button', { name: /Add medicine to template/ }));
    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
    expect(screen.getByText('Medicines (1)')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'GENERAL_MEDICINE' } });
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });
    expect(screen.getByLabelText('Custom category')).toHaveValue('');
    fireEvent.change(screen.getByLabelText('Custom category'), { target: { value: '  Seasonal  ' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));

    await waitFor(() => {
      expect(mocks.createDoctorCareTemplate).toHaveBeenCalledWith({
        templateName: 'Seasonal care',
        category: 'OTHER',
        customCategoryName: 'Seasonal',
        instructions: 'Review in one week',
        medicines: [{
          id: expect.any(String),
          medicineName: 'Cetirizine',
          dose: '1 tablet',
          frequency: '1-0-0',
          durationValue: '',
          durationUnit: '',
          foodTiming: '',
          quantity: '12',
          sortOrder: 0,
        }],
      });
    });
  });

  it('resets custom category when the modal is closed and reopened', async () => {
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });
    fireEvent.change(screen.getByLabelText('Custom category'), { target: { value: 'Seasonal' } });
    fireEvent.click(screen.getByRole('button', { name: 'Close template form' }));
    fireEvent.click(screen.getByRole('button', { name: 'Create template' }));
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'OTHER' } });

    expect(screen.getByLabelText('Custom category')).toHaveValue('');
  });

  it('rejects blank medicine rows and non-positive durations', async () => {
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));

    fireEvent.click(screen.getByRole('button', { name: /Add medicine to template/ }));
    expect(await screen.findByText('Medicine name is required.')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Medicine name'), { target: { value: 'Cetirizine' } });
    fireEvent.change(screen.getByLabelText('Duration'), { target: { value: '0' } });
    fireEvent.click(screen.getByRole('button', { name: /Add medicine to template/ }));
    expect(screen.getByText('Duration must be a positive whole number.')).toBeInTheDocument();
  });

  it('updates and highlights dose, frequency, and duration presets', async () => {
    renderPortal('/doctor/templates');
    fireEvent.click(await screen.findByRole('button', { name: 'Create template' }));

    fireEvent.click(screen.getByRole('button', { name: '2 tablets' }));
    fireEvent.click(screen.getByRole('button', { name: '1-1-0' }));
    fireEvent.click(screen.getByRole('button', { name: '3M' }));

    expect(screen.getByLabelText('Dose')).toHaveValue('2 tablets');
    expect(screen.getByRole('button', { name: '2 tablets' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByLabelText('Frequency')).toHaveValue('1-1-0');
    expect(screen.getByRole('button', { name: '1-1-0' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByLabelText('Duration')).toHaveValue(3);
    expect(screen.getByLabelText('Unit')).toHaveValue('MONTHS');
    expect(screen.getByRole('button', { name: '3M' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('keeps template application in the Consultation care-template preview flow', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'General Medicine',
      description: 'Review next week',
      medicines: [{ medicineName: 'Cetirizine' }],
    }]);
    renderPortal('/doctor/templates');
    await screen.findByText('Seasonal care');
    expect(screen.queryByRole('button', { name: 'Apply to draft' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'View details' }).querySelector('svg'))
      .toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Edit Seasonal care' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Delete Seasonal care' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'View details' }));
    expect(screen.queryByRole('button', { name: 'Apply to draft' })).not.toBeInTheDocument();
  });

  it('sorts favorites first and optimistically persists a favorite toggle', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([
      { id: 'routine', name: 'Routine care', category: 'General Medicine', favorite: false },
      { id: 'chronic', name: 'Chronic care', category: 'Chronic Care', favorite: true },
    ]);
    let resolveFavoriteUpdate;
    mocks.updateDoctorCareTemplateFavorite.mockImplementation(() =>
      new Promise((resolve) => { resolveFavoriteUpdate = resolve }),
    );
    renderPortal('/doctor/templates');
    await screen.findByText('Routine care');

    const getCardNames = () => screen.getAllByRole('heading', { level: 2 })
      .map((heading) => heading.textContent);
    expect(getCardNames().slice(0, 2)).toEqual(['Chronic care', 'Routine care']);

    fireEvent.click(screen.getByRole('button', { name: 'Add Routine care favorite' }));
    expect(screen.getByRole('button', { name: 'Remove Routine care favorite' }))
      .toHaveAttribute('aria-pressed', 'true');
    expect(getCardNames().slice(0, 2)).toEqual(['Routine care', 'Chronic care']);
    expect(mocks.updateDoctorCareTemplateFavorite).toHaveBeenCalledWith('routine', true);

    resolveFavoriteUpdate();
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Remove Routine care favorite' }))
        .not.toBeDisabled();
    });
  });

  it('reverts a failed favorite update and notifies the doctor', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([
      { id: 'routine', name: 'Routine care', category: 'General Medicine', favorite: false },
    ]);
    mocks.updateDoctorCareTemplateFavorite.mockRejectedValue(new Error('Favorite update failed'));
    renderPortal('/doctor/templates');
    await screen.findByText('Routine care');

    fireEvent.click(screen.getByRole('button', { name: 'Add Routine care favorite' }));
    await screen.findByText('Favorite update failed');

    expect(screen.getByRole('button', { name: 'Add Routine care favorite' }))
      .toHaveAttribute('aria-pressed', 'false');
  });

  it('opens the edit modal directly from a template card', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'General Medicine',
      description: 'Review next week',
      medicines: [],
    }]);
    renderPortal('/doctor/templates');
    await screen.findByText('Seasonal care');

    fireEvent.click(screen.getByRole('button', { name: 'Edit Seasonal care' }));

    expect(screen.getByRole('dialog', { name: 'Edit care template' })).toBeInTheDocument();
    expect(screen.getByLabelText('Template name')).toHaveValue('Seasonal care');
  });

  it('confirms template deletion and removes the card after success', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'General Medicine',
      description: 'Review next week',
      medicines: [],
    }]);
    mocks.deleteDoctorCareTemplate.mockResolvedValue(undefined);
    renderPortal('/doctor/templates');
    await screen.findByText('Seasonal care');

    fireEvent.click(screen.getByRole('button', { name: 'Delete Seasonal care' }));

    const confirmation = screen.getByRole('alertdialog', { name: 'Delete care template?' });
    expect(within(confirmation).getByText(
      'Delete "Seasonal care"? This cannot be undone.',
    )).toBeInTheDocument();
    fireEvent.click(within(confirmation).getByRole('button', { name: 'Cancel' }));
    expect(mocks.deleteDoctorCareTemplate).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Delete Seasonal care' }));
    fireEvent.click(screen.getByRole('button', { name: 'Delete', exact: true }));

    await waitFor(() => {
      expect(mocks.deleteDoctorCareTemplate).toHaveBeenCalledWith('template-1');
      expect(screen.queryByRole('heading', { name: 'Seasonal care', exact: true }))
        .not.toBeInTheDocument();
    });
    expect(screen.getByText('Care template deleted')).toBeInTheDocument();
  });

  it('shows full template details and opens the edit modal prefilled', async () => {
    mocks.fetchDoctorCareTemplates.mockResolvedValue([{
      id: 'template-1',
      name: 'Seasonal care',
      category: 'Seasonal',
      categoryCode: 'OTHER',
      customCategoryName: 'Seasonal',
      description: 'Review next week',
      instructions: 'Review next week',
      medicines: [{
        id: 'medicine-1',
        medicineName: 'Cetirizine',
        dose: '1 tablet',
        frequency: '1-0-0',
        durationValue: 3,
        durationUnit: 'DAYS',
        foodTiming: 'After food',
        sortOrder: 0,
      }],
    }]);
    renderPortal('/doctor/templates');
    await screen.findByText('Seasonal care');
    fireEvent.click(screen.getByRole('button', { name: 'View details' }));

    const details = screen.getByRole('dialog', { name: 'Seasonal care' });
    expect(details).toHaveTextContent('DOCTOR-PRIVATE');
    expect(details).toHaveTextContent('Review next week');
    expect(details).toHaveTextContent('3 Days');
    expect(details).toHaveTextContent('After food');
    expect(screen.queryByRole('button', { name: 'Apply to draft' })).not.toBeInTheDocument();
    expect(within(details).getByRole('button', { name: 'Delete template' })).toBeInTheDocument();
    fireEvent.click(within(details).getByRole('button', { name: 'Edit' }));

    expect(screen.getByRole('dialog', { name: 'Edit care template' })).toBeInTheDocument();
    expect(screen.getByLabelText('Template name')).toHaveValue('Seasonal care');
    expect(screen.getByLabelText('Custom category')).toHaveValue('Seasonal');
    expect(screen.getByText('Cetirizine')).toBeInTheDocument();
  });
});
