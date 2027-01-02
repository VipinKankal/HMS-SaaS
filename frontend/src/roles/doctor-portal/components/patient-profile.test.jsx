import '@testing-library/jest-dom/vitest';

import { useLocation, MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { screen, within, cleanup, fireEvent, render as renderComponent } from '@testing-library/react';

import PatientProfile from './patient-profile';

function CurrentPath() {
  const { pathname } = useLocation();
  return <span aria-label="Current path">{pathname}</span>;
}

function TestRouter({ children }) {
  return (
    <MemoryRouter initialEntries={['/doctor/patient-history']}>
      <CurrentPath />
      {children}
    </MemoryRouter>
  );
}

const render = (ui, options) => renderComponent(ui, { wrapper: TestRouter, ...options });

const mocks = vi.hoisted(() => ({ fetchDoctorPatientHistory: vi.fn() }));
vi.mock('../services/doctorPatientHistoryApi.js', () => mocks);
vi.mock('../../../pdftemplate/PrescriptionPdfDocument', () => ({
  default: ({ patient, clinicalData }) => (
    <div data-testid="prescription-document">
      {patient.name} {patient.uhid} {clinicalData.medications[0]?.name}
      <span className="pdf-rx-entry-qty">{clinicalData.medications[0]?.qty}</span>
    </div>
  ),
}));
vi.mock('../../../pdftemplate/LabReportDocument', () => ({
  default: ({ reportData }) => (
    <div data-testid="lab-report-document">
      {reportData.panels[0]?.parameters[0]?.name}
      {reportData.panels[0]?.parameters[0]?.value}
      {reportData.panels[0]?.parameters[0]?.refRange}
      {reportData.panels[0]?.parameters[0]?.flag}
    </div>
  ),
}));

afterEach(cleanup);

const patient = {
  id: 'patient-1',
  displayId: 'UHID-2025-0012',
  name: 'Priya Sharma',
  age: 34,
  gender: 'Female',
  department: 'General Medicine',
  phone: '555-0100',
};

const visit = (id, date, chiefComplaint, visitTypeName = 'New consultation') => ({
  id,
  appointmentId: `appointment-${id}`,
  visitNumber: `OPD-${id}`,
  visitTypeName,
  completedAt: date,
  createdAt: date,
  status: 'COMPLETED',
  doctorName: 'Dr. Rao',
  departmentName: 'General Medicine',
  consultation: {
    chiefComplaint,
    assessment: 'Viral fever',
    examinationNotes: '<p>Vitals stable</p>',
    status: 'COMPLETED',
    medicines: [],
    advice: 'Rest and hydrate',
  },
  prescriptions: [{
    id: `prescription-${id}`,
    prescriptionNumber: `RX-${id}`,
    items: [{
      medicineName: 'Paracetamol',
      dosage: '500 mg',
      frequency: '1-0-1',
      durationValue: 3,
      durationUnit: 'Days',
      quantity: 6,
    }],
  }],
  vitals: [{ systolicBp: 120, diastolicBp: 80, pulseRate: 72 }],
  labReports: [{
    report: { reportNumber: `RPT-${id}`, status: 'FINALIZED' },
    order: {
      id: `order-${id}`,
      orderNumber: `LAB-${id}`,
      items: [{ id: `item-${id}`, testNameSnapshot: 'Complete Blood Count' }],
    },
    results: [{
      labOrderItemId: `item-${id}`,
      resultSummary: 'CBC released',
      values: [{
        parameterName: 'Hemoglobin',
        resultValue: '11.2',
        unit: 'g/dL',
        referenceRange: '12.0 - 16.0',
        flag: 'L',
      }],
    }],
  }],
});

describe('PatientProfile history journey', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders an empty state when no patient is available', () => {
    render(<PatientProfile onStartConsultation={vi.fn()} />);
    expect(screen.getByText('No patient history is available yet.')).toBeInTheDocument();
  });

  it('shows the scoped empty state only after visits load successfully with no results', async () => {
    mocks.fetchDoctorPatientHistory.mockResolvedValue({
      visits: [
        visit('report', '2025-04-26T10:30:00Z', 'Report visit', 'Report'),
        visit('opd', '2025-04-25T10:30:00Z', 'Plain OPD visit', ''),
      ],
      labReportsError: '',
    });
    render(<PatientProfile patient={patient} />);

    expect(await screen.findByText(
      'No new consultation or follow-up visits are available for this patient in the current branch.',
    ))
      .toBeInTheDocument();
    expect(within(screen.getByRole('list', { name: 'Patient visit history' }))
      .queryAllByRole('listitem')).toHaveLength(0);
  });
  it('navigates back to appointments when there is no prior browser history', () => {
    render(<PatientProfile patient={patient} />);
    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    expect(screen.getByLabelText('Current path')).toHaveTextContent('/doctor/appointments');
  });

  it('only shows new consultation and follow-up visits, with the latest qualifying visit selected', async () => {
    const appointmentTypeVisit = {
      ...visit('appointment', '2025-04-28T10:30:00Z', 'Appointment type visit', 'OPD'),
      appointmentType: 'New-consultation',
    };
    const followUpVisit = {
      ...visit('follow-up', '2025-04-27T10:30:00Z', 'Follow-up visit', ''),
      visitType: 'FOLLOW_UP',
      status: 'REGISTERED',
    };
    const visits = [
      visit('report', '2025-04-30T10:30:00Z', 'Report visit', 'Report'),
      followUpVisit,
      visit('review', '2025-04-29T10:30:00Z', 'Review visit', 'Review'),
      appointmentTypeVisit,
      visit('new', '2025-04-26T10:30:00Z', 'New consultation visit', 'NEW_CONSULTATION'),
      visit('opd', '2025-04-25T10:30:00Z', 'Plain OPD visit', ''),
    ];
    mocks.fetchDoctorPatientHistory.mockResolvedValue({ visits, labReportsError: '' });
    render(<PatientProfile patient={patient} />);

    expect(await screen.findByRole('button', { name: /New consultation visit/ })).toBeInTheDocument();
    expect(within(screen.getByRole('list', { name: 'Patient visit history' }))
      .getAllByRole('listitem')).toHaveLength(3);
    const followUpRow = screen.getByRole('button', { name: /Follow-up visit/ });
    const newConsultationRow = screen.getByRole('button', { name: /Appointment type visit/ });
    expect(within(followUpRow).getByText('Follow up')).toBeInTheDocument();
    expect(within(followUpRow).getByText('Follow up')).toHaveStyle({ whiteSpace: 'nowrap' });
    expect(within(followUpRow).queryByText('REGISTERED')).not.toBeInTheDocument();
    expect(within(newConsultationRow).getByText('New consultation')).toBeInTheDocument();
    expect(within(newConsultationRow).queryByText('COMPLETED')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Report visit|Review visit|Plain OPD visit/ }))
      .not.toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Visit date: 28 Apr 2025' })).toBeInTheDocument();
    expect(newConsultationRow).toHaveAttribute('aria-pressed', 'true');
  });

  it('starts consultation for the selected latest history visit appointment', async () => {
    const onStartConsultation = vi.fn();
    mocks.fetchDoctorPatientHistory.mockResolvedValue({
      visits: [
        visit('older', '2025-04-26T10:30:00Z', 'Older visit'),
        visit('latest', '2025-04-28T10:30:00Z', 'Latest visit'),
      ],
      labReportsError: '',
    });
    render(
      <PatientProfile patient={patient} onStartConsultation={onStartConsultation} />,
    );

    await screen.findByRole('heading', { name: 'Visit date: 28 Apr 2025' });
    fireEvent.click(screen.getByRole('button', { name: 'Start consultation' }));

    expect(onStartConsultation).toHaveBeenCalledWith('appointment-latest');
  });

  it('removes a concatenated chief complaint label from the displayed complaint', async () => {
    mocks.fetchDoctorPatientHistory.mockResolvedValue({
      visits: [visit('1', '2025-04-26T10:30:00Z', 'Chief complaintChief')],
      labReportsError: '',
    });
    render(<PatientProfile patient={patient} />);

    const visitRow = await screen.findByRole('button', { name: /Chief/ });
    expect(within(visitRow).getByText('Chief')).toBeInTheDocument();
    expect(within(visitRow).queryByText('Chief complaintChief')).not.toBeInTheDocument();
    expect(await screen.findByText('C/o: Chief')).toBeInTheDocument();
  });

  it('loads the patient visit, selects a visit date, and opens its prescription and lab report previews', async () => {
    mocks.fetchDoctorPatientHistory.mockResolvedValue({
      visits: [
        visit('1', '2025-04-26T10:30:00Z', 'Fever and cold'),
        visit('2', '2025-04-15T09:15:00Z', 'General check-up'),
      ],
      labReportsError: '',
    });

    render(<PatientProfile patient={patient} doctorProfile={{ fullName: 'Dr. Rao' }} />);

    const journey = screen.getByRole('region', { name: 'Patient files and journey' });
    expect(await within(journey).findByRole('heading', { name: 'Visit date: 26 Apr 2025' }))
      .toBeInTheDocument();
    expect(within(journey).getByText('C/o: Fever and cold')).toHaveAttribute('title', 'C/o: Fever and cold');
    expect(within(journey).getByText('C/o: Fever and cold')).toHaveStyle({
      whiteSpace: 'nowrap',
      overflow: 'hidden',
      textOverflow: 'ellipsis',
    });
    expect(journey).not.toHaveTextContent('Complete Visit Journey');
    expect(journey).not.toHaveTextContent('Chief complaint:');
    expect(journey).not.toHaveTextContent('Assessment:');
    expect(journey).not.toHaveTextContent('Clinical note:');
    expect(journey).not.toHaveTextContent('Diagnosis:');
    expect(journey).not.toHaveTextContent('Doctor / department:');
    expect(journey).not.toHaveTextContent('Status:');
    const visitRow = screen.getByRole('button', { name: /Fever and cold/ });
    const rowComplaint = within(visitRow).getByText('Fever and cold');
    expect(rowComplaint).toHaveAttribute('title', 'Fever and cold');
    expect(rowComplaint).toHaveStyle({
      whiteSpace: 'nowrap',
      overflow: 'hidden',
      textOverflow: 'ellipsis',
    });
    expect(within(visitRow).getByText('New consultation')).toHaveStyle({ whiteSpace: 'nowrap' });
    expect(screen.getByRole('button', { name: /View prescription RX-1/ })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /View report RPT-1/ })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /General check-up/ }));
    expect(await within(journey).findByRole('heading', { name: 'Visit date: 15 Apr 2025' }))
      .toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /View prescription RX-2/ }));
    const prescriptionDialog = await screen.findByRole('dialog', { name: 'Prescription Preview' });
    expect(await within(prescriptionDialog).findByTestId('prescription-document')).toHaveTextContent('Priya Sharma');
    expect(prescriptionDialog).toHaveTextContent('UHID-2025-0012');
    expect(prescriptionDialog).toHaveTextContent('Paracetamol');
    expect(prescriptionDialog.querySelector('.pdf-rx-entry-qty')).toHaveTextContent('6');
    fireEvent.click(within(prescriptionDialog).getByRole('button', { name: 'Close document preview' }));

    fireEvent.click(screen.getByRole('button', { name: /View report RPT-2/ }));
    const labDialog = await screen.findByRole('dialog', { name: 'Lab Report' });
    await within(labDialog).findByTestId('lab-report-document');
    expect(labDialog).toHaveTextContent('Hemoglobin');
    expect(labDialog).toHaveTextContent('11.2');
    expect(labDialog).toHaveTextContent('12.0 - 16.0');
    expect(labDialog).toHaveTextContent('L');
  });

  it('shows no documents when the selected visit has no prescriptions or lab reports', async () => {
    mocks.fetchDoctorPatientHistory.mockResolvedValue({
      visits: [{
        ...visit('1', '2025-04-26T10:30:00Z', 'Fever and cold'),
        prescriptions: [],
        labReports: [],
      }],
      labReportsError: '',
    });
    render(<PatientProfile patient={patient} />);

    const journey = screen.getByRole('region', { name: 'Patient files and journey' });
    expect(await within(journey).findByRole('heading', { name: 'Visit date: 26 Apr 2025' }))
      .toBeInTheDocument();
    expect(within(journey).getByText('No documents for this visit')).toBeInTheDocument();
  });

  it('shows a price-free Lab workflow timeline and referring Doctor attribution', async () => {
    const labOrder = {
      id: 'lab-order-1',
      orderNumber: 'LAB-001',
      tokenNumber: 'TOKEN-001',
      workflowStatus: 'SAMPLE_COLLECTED',
      orderedByDoctorName: 'Dr. Rao',
      items: [{ id: 'lab-item-1', testNameSnapshot: 'CBC' }],
    };
    mocks.fetchDoctorPatientHistory.mockResolvedValue({
      visits: [{
        ...visit('lab', '2025-04-26T10:30:00Z', 'Fever and cold'),
        labOrders: [labOrder],
        labReports: [],
        prescriptions: [],
      }],
      labReportsError: '',
    });

    render(<PatientProfile patient={patient} />);

    expect(await screen.findByText('TOKEN-001')).toBeInTheDocument();
    expect(screen.getByText('Referred by Dr. Rao')).toBeInTheDocument();
    const timeline = screen.getByRole('list', { name: 'Laboratory workflow timeline' });
    expect(within(timeline).getByText('SAMPLE_COLLECTED')).toHaveAttribute('aria-current', 'step');
    expect(timeline).not.toHaveTextContent(/₹|Price pending/i);
  });

  it('paginates the loaded visit list', async () => {
    mocks.fetchDoctorPatientHistory
      .mockResolvedValueOnce({
      visits: Array.from({ length: 6 }, (_, index) =>
        visit(String(index + 1), `2025-04-${String(26 - index).padStart(2, '0')}`, `Visit ${index + 1}`)),
      labReportsError: '',
      })
      .mockResolvedValueOnce({
        visits: [visit('new', '2025-05-02T10:30:00Z', 'New patient visit')],
        labReportsError: '',
      });
    const { rerender } = render(<PatientProfile patient={patient} />);
    expect(await screen.findByText('Showing 1–5 of 6 visits')).toBeInTheDocument();
    expect(screen.getByText('Page 1 of 2')).toBeInTheDocument();
    expect(within(screen.getByRole('list')).getAllByRole('listitem')).toHaveLength(5);
    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    expect(screen.getByText('Showing 6–6 of 6 visits')).toBeInTheDocument();
    expect(screen.getByText('Page 2 of 2')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Visit 6/ })).toBeInTheDocument();

    rerender(<PatientProfile patient={{ ...patient, id: 'patient-2' }} />);
    expect(await screen.findByText('Showing 1–1 of 1 visits')).toBeInTheDocument();
    expect(screen.getByText('Page 1 of 1')).toBeInTheDocument();
  });

  it('keeps the visit timeline and prescription preview when lab results return 403', async () => {
    mocks.fetchDoctorPatientHistory.mockResolvedValue({
      visits: [visit('1', '2025-04-26T10:30:00Z', 'Fever and cold')],
      labReportsError: 'permission',
    });
    render(<PatientProfile patient={patient} />);

    expect(await screen.findByRole('button', { name: /Fever and cold/ })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Visit date: 26 Apr 2025' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /View prescription RX-1/ })).toBeInTheDocument();
    expect(screen.getByText(
      'Lab reports are unavailable because your account is missing the LAB_RESULT_VIEW permission.',
    )).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});
