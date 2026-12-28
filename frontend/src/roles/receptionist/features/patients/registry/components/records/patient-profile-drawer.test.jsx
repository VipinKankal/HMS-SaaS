import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, waitFor, cleanup, fireEvent } from '@testing-library/react';

import { PatientProfileDrawer } from './patient-profile-drawer';
import { fetchAppointmentList, fetchAppointmentPaymentHistory } from '../../../../appointments/services/appointmentApi';
import {
  updatePatient,
  fetchPatientProfile,
  fetchPatientDocuments,
  fetchPatientIdentifiers,
} from '../../lib/patients/service';

vi.mock('../../lib/patients/service', () => ({
  fetchPatientProfile: vi.fn(),
  fetchPatientIdentifiers: vi.fn(),
  fetchPatientDocuments: vi.fn(),
  updatePatient: vi.fn(),
}));
vi.mock('../../../../appointments/services/appointmentApi', () => ({
  fetchAppointmentList: vi.fn(),
  fetchAppointmentPaymentHistory: vi.fn(),
}));

const profile = {
  patient: {
    id: 'p1',
    uhid: 'UHID000012',
    firstName: 'Asha',
    lastName: 'Verma',
    dateOfBirth: '1990-04-12',
    genderId: 'female',
    registrationMode: 'STANDARD',
    status: 'ACTIVE',
  },
  contacts: [{ id: 'c1', contactType: 'MOBILE', contactValue: '9876543210', countryCode: 'IN' }],
  identifiers: [{ id: 'i1', identifierType: 'PAN Card', identifierValue: '**********9012' }],
  genders: [{ id: 'female', name: 'Female' }],
  bloodGroups: [],
};

describe('PatientProfileDrawer', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchPatientProfile.mockResolvedValue(profile);
    updatePatient.mockResolvedValue(profile.patient);
    fetchPatientDocuments.mockResolvedValue([]);
    fetchAppointmentList.mockResolvedValue({
      content: [{
        id: 'appointment-1',
        appointmentNumber: 'APT-000034',
        departmentName: 'Cardiology',
        doctorDisplayName: 'Aniket Kankal',
        scheduledStartAt: '2026-12-28T12:45:00Z',
        status: 'CONFIRMED',
      }],
    });
    fetchAppointmentPaymentHistory.mockResolvedValue([{
      id: 'payment-1',
      receiptNumber: 'RCP-000034',
      paymentMethod: 'UPI',
      status: 'PAID',
    }]);
  });

  afterEach(() => cleanup());

  it('renders appointments, payment history, last visit, and documents', async () => {
    fetchPatientProfile.mockResolvedValue({
      ...profile,
      patient: {
        ...profile.patient,
        lastVisitAt: '2026-12-28T12:45:00Z',
      },
    });
    fetchPatientDocuments.mockResolvedValue([{
      id: 'document-1',
      fileName: 'identity.pdf',
      documentType: 'Aadhaar Card',
    }]);

    render(<PatientProfileDrawer patientId="p1" timeZone="Asia/Kolkata" onClose={vi.fn()} />);

    expect(await screen.findByText('Appointments')).toBeInTheDocument();
    expect(screen.getByText('APT-000034')).toBeInTheDocument();
    expect(screen.getByText(/Cardiology · Aniket Kankal/)).toBeInTheDocument();
    expect(await screen.findByText('RCP-000034')).toBeInTheDocument();
    expect(await screen.findByText(/UPI · PAID/)).toBeInTheDocument();
    expect(screen.getByText('identity.pdf')).toBeInTheDocument();
  });

  it('updates patient identity through the authorized backend API', async () => {
    render(<PatientProfileDrawer patientId="p1" timeZone="Asia/Kolkata" onClose={vi.fn()} />);
    await screen.findByText('Asha Verma');
    expect(screen.getByText('UHID000012')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Edit identity/ }));
    fireEvent.change(screen.getByLabelText('First name'), { target: { value: 'Asha Devi' } });
    fireEvent.click(screen.getByRole('button', { name: /Save identity/ }));

    await waitFor(() => expect(updatePatient).toHaveBeenCalledWith('p1', expect.objectContaining({
      firstName: 'Asha Devi',
      dateOfBirth: '1990-04-12',
      genderId: 'female',
      registrationMode: 'STANDARD',
      mobileNumber: '9876543210',
      phoneCountryCode: 'IN',
    })));
  });

  it('renders an emergency patient UHID without a TMP prefix', async () => {
    fetchPatientProfile.mockResolvedValue({
      ...profile,
      patient: {
        ...profile.patient,
        uhid: 'UHID000012',
        registrationMode: 'EMERGENCY',
      },
    });
    render(<PatientProfileDrawer patientId="p1" timeZone="Asia/Kolkata" onClose={vi.fn()} />);

    expect(await screen.findByText('UHID000012')).toBeInTheDocument();
  });

  it('books an emergency patient with UNKNOWN gender through the shared handoff', async () => {
    fetchPatientProfile.mockResolvedValue({
      ...profile,
      patient: {
        ...profile.patient,
        uhid: 'UHID000013',
        firstName: 'Unknown',
        middleName: 'Emergency',
        lastName: 'Patient',
        genderId: 'unknown',
        registrationMode: 'EMERGENCY',
      },
      genders: [{ id: 'unknown', code: 'UNKNOWN', name: 'Unknown' }],
    });
    const onBookAppointment = vi.fn();
    render(
      <PatientProfileDrawer
        patientId="p1"
        timeZone="Asia/Kolkata"
        onClose={vi.fn()}
        onBookAppointment={onBookAppointment}
      />
    );

    expect(await screen.findByText('Unknown Emergency Patient')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Book appointment' }));
    expect(onBookAppointment).toHaveBeenCalledWith({
      patient: expect.objectContaining({
        backendId: 'p1',
        id: 'UHID000013',
        uhid: 'UHID000013',
        name: 'Unknown Emergency Patient',
        gender: 'Unknown',
      }),
      registration: { registrationMode: 'EMERGENCY' },
    });
  });

  it('keeps identifiers masked until an audited reveal request succeeds', async () => {
    fetchPatientIdentifiers.mockResolvedValue([
      { id: 'i1', identifierType: 'PAN Card', identifierValue: 'ABCDE1234F' },
    ]);
    render(<PatientProfileDrawer patientId="p1" timeZone="Asia/Kolkata" onClose={vi.fn()} />);

    expect(await screen.findByText('**********9012')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reveal values' }));
    expect(await screen.findByText('ABCDE1234F')).toBeInTheDocument();
    expect(fetchPatientIdentifiers).toHaveBeenCalledWith('p1', { reveal: true });

    fireEvent.click(screen.getByRole('button', { name: 'Hide values' }));
    expect(screen.getByText('**********9012')).toBeInTheDocument();
  });
});
