import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { AppointmentBookingPage } from './AppointmentBookingPage';

const mocks = vi.hoisted(() => ({
  navigate: vi.fn(),
  location: { pathname: '/receptionist/appointments', search: '', state: null },
  fetchDepartments: vi.fn(),
  fetchAppointmentTypes: vi.fn(),
  fetchBookingDoctors: vi.fn(),
  fetchAppointmentList: vi.fn(),
  fetchAppointmentBookingContext: vi.fn(),
  fetchConsultationFee: vi.fn(),
  fetchPatientDirectory: vi.fn(),
  getReceptionistContext: vi.fn(),
  fetchGenderMasters: vi.fn(),
  fetchPaymentMethods: vi.fn(),
  createAppointment: vi.fn(),
  confirmAppointment: vi.fn(),
}));

vi.mock('react-router-dom', () => ({
  useNavigate: () => mocks.navigate,
  useLocation: () => mocks.location,
}));
vi.mock('../../appointments/services/appointmentApi', () => ({
  fetchDepartments: mocks.fetchDepartments,
  fetchAppointmentTypes: mocks.fetchAppointmentTypes,
  fetchBookingDoctors: mocks.fetchBookingDoctors,
  fetchAppointmentList: mocks.fetchAppointmentList,
  fetchAppointmentBookingContext: mocks.fetchAppointmentBookingContext,
  fetchConsultationFee: mocks.fetchConsultationFee,
  fetchPatientDirectory: mocks.fetchPatientDirectory,
  getReceptionistContext: mocks.getReceptionistContext,
  createAppointment: mocks.createAppointment,
  confirmAppointment: mocks.confirmAppointment,
}));
vi.mock('../../patients/services/patientApi', () => ({
  fetchGenderMasters: mocks.fetchGenderMasters,
}));
vi.mock('../../billing/services/billingApi', () => ({
  fetchPaymentMethods: mocks.fetchPaymentMethods,
}));
vi.mock('@mui/x-date-pickers/LocalizationProvider', () => ({
  LocalizationProvider: ({ children }) => children,
}));
vi.mock('@mui/x-date-pickers/DesktopDatePicker', () => ({
  DesktopDatePicker: ({ value, onChange, slotProps }) => {
    const props = slotProps.textField;
    return (
      <>
        <input
          id={props.id}
          aria-label="Appointment date"
          type="date"
          value={value?.format('YYYY-MM-DD') ?? ''}
          required={props.required}
          onChange={(event) => {
            if (!event.target.value) {
              onChange(null);
              return;
            }
            const [year, month, day] = event.target.value.split('-').map(Number);
            const date = new Date(year, month - 1, day);
            onChange({
              isValid: () => !Number.isNaN(date.getTime()),
              format: () => event.target.value,
            });
          }}
        />
        {props.helperText && <span role={props.error ? 'alert' : undefined}>{props.helperText}</span>}
      </>
    );
  },
}));
vi.mock('@mui/x-date-pickers/DesktopTimePicker', () => ({
  DesktopTimePicker: ({ value, onChange, disabled, slotProps }) => {
    const props = slotProps.textField;
    return (
      <>
        <input
          id={props.id}
          aria-label="Appointment time"
          type="text"
          value={value?.format('hh:mm A') ?? ''}
          disabled={disabled}
          required={props.required}
          onChange={(event) => {
            const match = event.target.value.match(/^(\d{1,2}):(\d{2})\s*(AM|PM)$/i);
            if (!match) {
              onChange(null);
              return;
            }
            const hour = Number(match[1]) % 12 + (match[3].toUpperCase() === 'PM' ? 12 : 0);
            const minute = Number(match[2]);
            onChange({
              isValid: () => true,
              format: (pattern) => pattern === 'HH:mm'
                ? `${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}`
                : `${String(hour % 12 || 12).padStart(2, '0')}:${String(minute).padStart(2, '0')} ${hour >= 12 ? 'PM' : 'AM'}`,
            });
          }}
        />
        {props.helperText && <span role={props.error ? 'alert' : undefined}>{props.helperText}</span>}
      </>
    );
  },
}));

function localDate(value = new Date()) {
  return `${value.getFullYear()}-${String(value.getMonth() + 1).padStart(2, '0')}-${String(value.getDate()).padStart(2, '0')}`;
}

const CARDIOLOGY_ID = '4c4a0000-0000-4000-8000-000000000001';
const ORTHOPEDICS_ID = '4c4a0000-0000-4000-8000-000000000002';

async function choosePatient() {
  fireEvent.change(screen.getByLabelText(/Select patient/), { target: { value: 'Asha' } });
  fireEvent.click(await screen.findByRole('option', { name: /Asha Verma/ }));
}

async function chooseDoctor(department = CARDIOLOGY_ID) {
  fireEvent.change(screen.getByLabelText('Department *'), {
    target: { value: department },
  });
  await waitFor(() =>
    expect(mocks.fetchBookingDoctors).toHaveBeenCalledWith(
      department,
      expect.objectContaining({ signal: expect.any(AbortSignal) })
    )
  );
  const doctorSelect = screen.getByLabelText('Doctor *');
  await waitFor(() => expect(doctorSelect.disabled).toBe(false));
  fireEvent.change(doctorSelect, { target: { value: department === CARDIOLOGY_ID ? 'doctor-cardio' : 'doctor-ortho' } });
}

describe('AppointmentBookingPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.location.pathname = '/receptionist/appointments';
    mocks.location.search = '';
    mocks.location.state = null;
    mocks.getReceptionistContext.mockResolvedValue({ branchId: 'branch-1', branchName: 'Main branch' });
    mocks.fetchAppointmentBookingContext.mockResolvedValue({
      timezone: 'Asia/Kolkata',
      currentDate: localDate(),
      currentTime: '10:30:00',
    });
    mocks.fetchDepartments.mockResolvedValue([
      { id: CARDIOLOGY_ID, name: 'Cardiology', activeDoctorCount: 4, inactiveDoctorCount: 2 },
      { id: ORTHOPEDICS_ID, name: 'Orthopedics', activeDoctorCount: 1, inactiveDoctorCount: 0 },
    ]);
    mocks.fetchAppointmentTypes.mockResolvedValue({
      content: [
        { id: 'type-new', name: 'New consultation', code: 'NEW', branchId: 'branch-1' },
        { id: 'type-follow-up', name: 'Follow-up consultation', code: 'FOLLOW_UP', branchId: 'branch-1' },
      ],
    });
    mocks.fetchBookingDoctors.mockImplementation(async (departmentId) => (
      departmentId === CARDIOLOGY_ID
        ? [{
          doctorId: 'doctor-cardio',
          firstName: 'Aniket',
          middleName: 'Rajesh',
          lastName: 'Kankal',
          qualification: 'MBBS, MD (General Medicine), DM (Cardiology)',
          specialization: 'Internal Medicine',
        }]
        : [{
          doctorId: 'doctor-ortho',
          firstName: 'Aarav',
          lastName: 'Deshmukh',
          qualification: 'MBBS, MS (Orthopedics)',
          specialization: 'Joint Replacement',
        }]
    ));
    mocks.fetchAppointmentList.mockResolvedValue({ content: [] });
    mocks.fetchConsultationFee.mockResolvedValue({
      fee: 500,
      currencyCode: 'INR',
      consultationType: 'NEW',
    });
    mocks.fetchPatientDirectory.mockResolvedValue({
      content: [{
        id: 'patient-1',
        uhid: 'UH-001',
        firstName: 'Asha',
        lastName: 'Verma',
        phone: '+911234567890',
        status: 'ACTIVE',
      }],
    });
    mocks.fetchGenderMasters.mockResolvedValue([]);
    mocks.fetchPaymentMethods.mockResolvedValue([
      { id: 'payment-cash', name: 'Cash' },
      { id: 'payment-upi', name: 'UPI' },
    ]);
    mocks.createAppointment.mockResolvedValue({
      id: 'appointment-1',
      appointmentNumber: 'APT-000001',
      bookedAt: '2026-12-10T12:00:00Z',
      scheduledStartAt: '2026-12-10T14:45:00Z',
      paymentStatus: 'UNPAID',
      billNumber: 'BL-000001',
    });
    mocks.confirmAppointment.mockResolvedValue({
      status: 'CONFIRMED',
    });
  });

  afterEach(cleanup);

  it('pre-fills the patient from router state', async () => {
    mocks.location.state = {
      patient: {
        backendId: 'patient-state',
        id: 'UHID000012',
        uhid: 'UHID000012',
        name: 'Unknown Emergency Patient',
        status: 'Active',
        gender: 'Unknown',
      },
    };
    render(<AppointmentBookingPage />);

    expect(await screen.findByText(/Unknown Emergency Patient · UHID000012/)).toBeInTheDocument();
  });

  it('falls back to UHID lookup on reload and keeps emergency UNKNOWN gender selectable', async () => {
    mocks.location.search = '?booking=new&patientId=patient-emergency&uhid=UHID000013';
    mocks.fetchPatientDirectory.mockResolvedValue({
      content: [{
        id: 'patient-emergency',
        uhid: 'UHID000013',
        firstName: 'Unknown',
        middleName: 'Emergency',
        lastName: 'Patient',
        genderId: 'unknown',
        registrationMode: 'EMERGENCY',
        status: 'ACTIVE',
      }],
    });
    mocks.fetchGenderMasters.mockResolvedValue([
      { id: 'unknown', code: 'UNKNOWN', name: 'Unknown', status: 'ACTIVE' },
    ]);

    render(<AppointmentBookingPage />);

    expect(await screen.findByText(/Unknown Emergency Patient · UHID000013/)).toBeInTheDocument();
    expect(mocks.fetchPatientDirectory).toHaveBeenCalledWith(expect.objectContaining({
      query: 'UHID000013',
      size: 8,
    }));
  });

  it('aborts mount-time requests when the booking page unmounts', async () => {
    const { unmount } = render(<AppointmentBookingPage />);
    await waitFor(() => expect(mocks.fetchAppointmentList).toHaveBeenCalledOnce());

    const { signal } = mocks.fetchAppointmentList.mock.calls[0][0];
    expect(signal).toBeInstanceOf(AbortSignal);
    unmount();
    expect(signal.aborted).toBe(true);
  });

  it('shows the current branch consultation types and hides the default branch field', async () => {
    mocks.fetchAppointmentTypes.mockResolvedValueOnce({
      content: [
        { id: 'type-new', name: 'New consultation', code: 'NEW', branchId: 'branch-1' },
        { id: 'type-new-duplicate', name: 'New Consultation', code: 'NEW', branchId: 'branch-1' },
        {
          id: 'type-follow-up',
          name: 'Follow-up consultation',
          code: 'FOLLOW_UP',
          branchId: 'branch-1',
        },
        {
          id: 'type-follow-up-duplicate',
          name: 'Follow-up Consultation',
          code: 'FOLLOW_UP',
          branchId: 'branch-1',
        },
      ],
    });
    render(<AppointmentBookingPage />);
    await screen.findByRole('radio', { name: /New consultation/ });
    expect(screen.getByRole('heading', { name: /Appointment summary/i })).toBeTruthy();
    expect(screen.getByRole('radio', { name: /In person/ })).toBeTruthy();
    expect(screen.getByRole('radio', { name: /Video call/ })).toBeTruthy();
    expect(screen.getAllByRole('radio', { name: /^(New|Follow-up) consultation/i })).toHaveLength(2);
    expect(screen.queryByLabelText('Branch')).toBeNull();
    const followUpRadio = screen.getByRole('radio', { name: /Follow-up consultation/ });
    fireEvent.click(followUpRadio);
    expect(followUpRadio.checked).toBe(true);
  });

  it('shows department doctor counts with active and inactive indicators', async () => {
    render(<AppointmentBookingPage />);
    const departmentSelect = await screen.findByLabelText('Department *');
    const cardiologyOption = [...departmentSelect.options].find((option) => option.value === CARDIOLOGY_ID);

    expect(cardiologyOption.textContent).toContain('Cardiology');
    expect(cardiologyOption.textContent).toContain('4 Active');
    expect(cardiologyOption.textContent).toContain('2 Inactive');
    expect(cardiologyOption.textContent.indexOf('Cardiology')).toBeLessThan(
      cardiologyOption.textContent.indexOf('Active')
    );
  });

  it('shows the registered patient list when the patient search is focused', async () => {
    render(<AppointmentBookingPage />);
    const patientSearch = await screen.findByLabelText(/Select patient/);

    fireEvent.focus(patientSearch);

    const patientOption = await screen.findByRole('option', { name: /Asha Verma/ });
    expect(patientOption).toBeTruthy();
    fireEvent.click(patientOption);

    expect(screen.getByText('Patient search')).toBeTruthy();
    expect(screen.getByText('Selected patient')).toBeTruthy();
    expect(patientSearch.value).toBe('Asha Verma');
    expect(screen.getByText(/Asha Verma ·/)).toBeTruthy();
    expect(mocks.fetchPatientDirectory).toHaveBeenCalledWith({ query: '', size: 8 });
  });

  it('defaults the date and time from the branch timezone and reports missing required selections', async () => {
    render(<AppointmentBookingPage />);

    const dateInput = await screen.findByLabelText('Appointment date');
    const timeInput = screen.getByLabelText('Appointment time');
    expect(dateInput.value).toBe(localDate());
    expect(timeInput.value).toBe('10:30 AM');

    fireEvent.click(screen.getByRole('button', { name: 'Review appointment from summary' }));
    expect(await screen.findByText('Select a patient.')).toBeTruthy();
    expect(screen.getByText('Select a department.')).toBeTruthy();
    expect(screen.getByText('Select a doctor.')).toBeTruthy();
  });

  it('reports missing appointment date, time, and consultation mode by field', async () => {
    render(<AppointmentBookingPage />);
    await screen.findByLabelText('Department *');
    await chooseDoctor();

    fireEvent.change(screen.getByLabelText('Appointment time'), { target: { value: '' } });
    fireEvent.change(screen.getByLabelText('Appointment date'), { target: { value: '' } });
    fireEvent.change(screen.getByLabelText('Consultation mode *'), { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: 'Review appointment from summary' }));

    expect(await screen.findByText('Select an appointment date.')).toBeTruthy();
    expect(screen.getByText('Select a valid appointment time.')).toBeTruthy();
    expect(screen.getByText('Select a consultation mode.')).toBeTruthy();
    expect(screen.getByText('Select a payment choice.')).toBeTruthy();
  });

  it('rejects a date earlier than the branch-local current date', async () => {
    render(<AppointmentBookingPage />);
    const appointmentDate = await screen.findByLabelText('Appointment date');
    const yesterday = new Date();
    yesterday.setDate(yesterday.getDate() - 1);
    fireEvent.change(appointmentDate, { target: { value: localDate(yesterday) } });
    fireEvent.click(screen.getByRole('button', { name: 'Review appointment from summary' }));

    expect(await screen.findByText('Appointment date cannot be in the past.')).toBeTruthy();
  });

  it('filters doctors by department and clears the selected doctor when department changes', async () => {
    render(<AppointmentBookingPage />);
    await screen.findByLabelText('Department *');
    await chooseDoctor(CARDIOLOGY_ID);

    const doctorSelect = screen.getByLabelText('Doctor *');
    expect([...doctorSelect.options].map((option) => option.value)).toContain('doctor-cardio');
    expect([...doctorSelect.options].map((option) => option.value)).not.toContain('doctor-ortho');
    expect([...doctorSelect.options].map((option) => option.textContent).join(' '))
      .toContain('Aniket Rajesh Kankal · MBBS, MD (General Medicine), DM (Cardiology)');
    expect([...doctorSelect.options].map((option) => option.textContent).join(' '))
      .not.toContain('Internal Medicine');

    fireEvent.change(screen.getByLabelText('Department *'), { target: { value: ORTHOPEDICS_ID } });
    await waitFor(() =>
      expect(mocks.fetchBookingDoctors).toHaveBeenCalledWith(
        ORTHOPEDICS_ID,
        expect.objectContaining({ signal: expect.any(AbortSignal) })
      )
    );
    await waitFor(() => expect(doctorSelect.value).toBe(''));
    expect([...doctorSelect.options].map((option) => option.value)).toContain('doctor-ortho');
    expect([...doctorSelect.options].map((option) => option.value)).not.toContain('doctor-cardio');
  });

  it('refreshes the consultation fee when the selected consultation type changes', async () => {
    mocks.fetchConsultationFee.mockImplementation(async ({ appointmentTypeId }) => ({
    fee: appointmentTypeId === 'type-follow-up' ? 300 : 500,
    currencyCode: 'INR',
    consultationType: appointmentTypeId === 'type-follow-up' ? 'FOLLOW_UP' : 'NEW',
    eligibility: { eligible: true },
    }));
    render(<AppointmentBookingPage />);
    await choosePatient();
    await chooseDoctor();

    const summary = within(screen.getByRole('complementary', { name: 'Appointment summary' }));
    await waitFor(() => expect(summary.getByText('INR 500')).toBeTruthy());
    fireEvent.click(screen.getByRole('radio', { name: /Follow-up consultation/ }));

    await waitFor(() => expect(summary.getByText('INR 300')).toBeTruthy());
    expect(mocks.fetchConsultationFee).toHaveBeenLastCalledWith(expect.objectContaining({
    appointmentTypeId: 'type-follow-up',
    }));
  });

  it('shows a toast when the patient is not eligible for the selected follow-up type', async () => {
    mocks.fetchConsultationFee.mockImplementation(async ({ appointmentTypeId }) => {
      if (appointmentTypeId === 'type-follow-up') {
        throw new Error(
          'This patient is not eligible for a follow-up consultation; choose a new consultation'
        );
      }
      return { fee: 500, currencyCode: 'INR', consultationType: 'NEW' };
    });
    render(<AppointmentBookingPage />);
    await choosePatient();
    await chooseDoctor();

    fireEvent.click(screen.getByRole('radio', { name: /Follow-up consultation/ }));

    expect((await screen.findByRole('status')).textContent).toContain(
      'This patient is not eligible for a follow-up consultation; choose a new consultation'
    );
  });

  it('shows the follow-up toast when fee lookup fails with a generic API error', async () => {
    mocks.fetchConsultationFee.mockRejectedValue(new Error('A request parameter has an invalid format'));
    render(<AppointmentBookingPage />);
    await choosePatient();
    await chooseDoctor();

    fireEvent.click(screen.getByRole('radio', { name: /Follow-up consultation/ }));

    expect(await screen.findByRole('status')).toBeTruthy();
    expect(screen.getByRole('status').textContent).toContain(
      'A request parameter has an invalid format'
    );
  });

  it('shows an ineligibility toast and does not display a New fee from a successful response', async () => {
    mocks.fetchConsultationFee.mockImplementation(async ({ appointmentTypeId }) => ({
      fee: 600,
      currencyCode: 'INR',
      consultationType: 'NEW',
      eligibility: appointmentTypeId === 'type-follow-up'
        ? { eligible: false, reason: 'NO_QUALIFYING_COMPLETED_CONSULTATION', feeType: 'NEW' }
        : { eligible: false, feeType: 'NEW' },
    }));
    render(<AppointmentBookingPage />);
    await choosePatient();
    await chooseDoctor();

    fireEvent.click(screen.getByRole('radio', { name: /Follow-up consultation/ }));

    expect((await screen.findByRole('status')).textContent).toContain(
      'This patient is not eligible for a follow-up consultation; choose a new consultation'
    );
    expect(
      within(screen.getByRole('complementary', { name: 'Appointment summary' }))
        .getByText('Not configured')
    ).toBeTruthy();
    expect(screen.getAllByText(
      'This patient is not eligible for a follow-up consultation; choose a new consultation'
    )).toHaveLength(1);
  });

  it('shows doctor API failures without falling back to other doctors', async () => {
    mocks.fetchBookingDoctors.mockRejectedValueOnce(new Error('Doctors request failed (503).'));
    render(<AppointmentBookingPage />);
    await screen.findByLabelText('Department *');
    fireEvent.change(screen.getByLabelText('Department *'), { target: { value: CARDIOLOGY_ID } });

    expect(await screen.findByText('Doctors request failed (503).')).toBeTruthy();
    expect(screen.getByLabelText('Doctor *').disabled).toBe(true);
    expect([...screen.getByLabelText('Doctor *').options].map((option) => option.value))
      .not.toContain('doctor-ortho');
  });

  it('allows submitting a doctor time already used by another patient', async () => {
    const futureDate = new Date();
    futureDate.setDate(futureDate.getDate() + 1);
    const appointmentDate = [
      futureDate.getFullYear(),
      String(futureDate.getMonth() + 1).padStart(2, '0'),
      String(futureDate.getDate()).padStart(2, '0'),
    ].join('-');
    mocks.fetchAppointmentList.mockResolvedValue({
      content: [{
        id: 'existing-appointment',
        scheduledStartAt: `${appointmentDate}T11:00:00+05:30`,
        status: 'BOOKED',
        doctorId: 'doctor-cardio',
      }],
    });
    render(<AppointmentBookingPage />);
    await choosePatient();
    await chooseDoctor();

    fireEvent.change(screen.getByLabelText('Appointment date'), {
      target: { value: appointmentDate },
    });
    fireEvent.change(screen.getByLabelText('Appointment time'), {
      target: { value: '11:00 AM' },
    });
    fireEvent.click(screen.getByRole('radio', { name: /Pay later/ }));
    fireEvent.click(screen.getByRole('button', { name: 'Review appointment from summary' }));

    expect(await screen.findByText(/Appointment created successfully/)).toBeTruthy();
    expect(mocks.createAppointment).toHaveBeenCalledWith(expect.objectContaining({
      patientId: 'patient-1',
      doctorId: 'doctor-cardio',
      appointmentDate,
      appointmentTime: '11:00',
    }));
  });

  it('returns creation errors to booking details and preserves the selected patient', async () => {
    mocks.createAppointment.mockRejectedValueOnce(new Error('Temporary booking error'));
    render(<AppointmentBookingPage />);
    await choosePatient();
    await chooseDoctor();

    const dateInput = screen.getByLabelText('Appointment date');
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    fireEvent.change(dateInput, { target: { value: localDate(tomorrow) } });
    fireEvent.change(screen.getByLabelText('Appointment time'), {
      target: { value: '08:15 PM' },
    });
    fireEvent.click(screen.getByRole('radio', { name: /Pay later/ }));
    fireEvent.click(screen.getByRole('button', { name: 'Review appointment from summary' }));

    expect(await screen.findByText('Temporary booking error')).toBeTruthy();
    expect(screen.getByText(/Asha Verma ·/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Review appointment from summary' })).toBeInTheDocument();
  });

  it('accepts a manually selected future time and submits the date and time without slot lookups', async () => {
    render(<AppointmentBookingPage />);
    await screen.findByLabelText(/Select patient/);
    await choosePatient();
    await chooseDoctor();

    const dateInput = screen.getByLabelText('Appointment date');
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    const nextDate = localDate(tomorrow);
    fireEvent.change(dateInput, { target: { value: nextDate } });
    fireEvent.change(screen.getByLabelText('Appointment time'), { target: { value: '08:15 PM' } });
    fireEvent.change(screen.getByLabelText(/Appointment reason/), { target: { value: 'Follow-up' } });
    fireEvent.click(screen.getByRole('radio', { name: /Pay later/ }));
    fireEvent.click(screen.getByRole('button', { name: 'Review appointment from summary' }));
    expect(await screen.findByText(/Appointment created successfully/)).toBeTruthy();
    expect(screen.getByRole('heading', { name: 'Appointment token: APT-000001' })).toBeTruthy();
    expect(screen.getByText('Follow-up')).toBeTruthy();
    expect(screen.getByText('Hospital Visit')).toBeTruthy();
    expect(screen.getByText(/Booking date & time:/)).toBeTruthy();
    expect(screen.queryByText(/12:00/)).not.toBeInTheDocument();
    expect(mocks.createAppointment).toHaveBeenCalledWith(expect.objectContaining({
      patientId: 'patient-1',
      departmentId: CARDIOLOGY_ID,
      doctorId: 'doctor-cardio',
      consultationMode: 'Hospital Visit',
      reason: 'Follow-up',
      appointmentDate: nextDate,
      appointmentTime: '20:15',
      paymentChoice: 'PAY_LATER',
      paymentMethodId: null,
      amountReceived: null,
    }));
    expect(mocks.confirmAppointment).toHaveBeenCalledWith('appointment-1');
    expect(mocks.fetchConsultationFee).toHaveBeenCalledWith(expect.objectContaining({
      appointmentDate: nextDate,
      appointmentTime: '20:15',
    }));
    expect(mocks.fetchAppointmentBookingContext).toHaveBeenCalledTimes(1);
  });

  it('records a partial Pay Now choice with the active method and shows its receipt', async () => {
    mocks.createAppointment.mockResolvedValueOnce({
      id: 'appointment-paid',
      bookedAt: '2026-12-10T12:00:00Z',
      paymentStatus: 'PARTIALLY_PAID',
      billNumber: 'BL-000002',
      receiptNumber: 'RCP-000002',
    });
    render(<AppointmentBookingPage />);
    await screen.findByLabelText(/Select patient/);
    await choosePatient();
    await chooseDoctor();

    fireEvent.click(screen.getByRole('radio', { name: /Pay now/ }));
    expect(await screen.findByRole('dialog', { name: 'Collect consultation payment' })).toBeTruthy();
    await waitFor(() => expect(screen.getByLabelText('Payment method *').disabled).toBe(false));
    await waitFor(() => expect(screen.getByLabelText('Amount *').value).toBe('500'));
    fireEvent.change(screen.getByLabelText('Payment method *'), { target: { value: 'payment-upi' } });
    fireEvent.change(screen.getByLabelText('Amount *'), { target: { value: '125' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save payment details' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    const appointmentSummary = within(
      screen.getByRole('complementary', { name: 'Appointment summary' })
    );
    expect(appointmentSummary.getByText('Payment')).toBeTruthy();
    expect(appointmentSummary.getByText('UPI')).toBeTruthy();
    expect(appointmentSummary.getByRole('button', { name: 'Edit payment details' })).toBeTruthy();
    expect(appointmentSummary.getByRole('button', { name: 'Cancel Pay Now payment' })).toBeTruthy();
    fireEvent.click(appointmentSummary.getByRole('button', { name: 'Edit payment details' }));
    expect(await screen.findByRole('dialog', { name: 'Collect consultation payment' })).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Save payment details' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    fireEvent.click(screen.getByRole('button', { name: 'Review appointment from summary' }));

    expect(await screen.findByText(/Appointment created successfully/)).toBeTruthy();
    expect(screen.getByText('UPI')).toBeTruthy();
    expect(screen.getByText(/125/)).toBeTruthy();

    expect(await screen.findByText(/Receipt: RCP-000002/)).toBeTruthy();
    expect(mocks.createAppointment).toHaveBeenCalledWith(expect.objectContaining({
      paymentChoice: 'PAY_NOW',
      paymentMethodId: 'payment-upi',
      amountReceived: 125,
    }));
  });

  it('cancels the Pay Now dialog and clears the payment choice', async () => {
    render(<AppointmentBookingPage />);
    await screen.findByLabelText(/Select patient/);

    fireEvent.click(screen.getByRole('radio', { name: /Pay now/ }));
    expect(await screen.findByRole('dialog', { name: 'Collect consultation payment' })).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
    expect(screen.getByRole('radio', { name: /Pay later/ }).checked).toBe(false);
  });

  it('provides a Review appointment action in the appointment summary', async () => {
    render(<AppointmentBookingPage />);
    await screen.findByLabelText(/Select patient/);

    const summary = within(screen.getByRole('complementary', { name: 'Appointment summary' }));
    expect(screen.queryByRole('button', { name: '← Back to appointments' })).toBeNull();
    expect(
      summary.getByRole('button', { name: 'Back to appointments from summary' })
    ).toBeTruthy();
    expect(
      summary.getByRole('button', { name: 'Cancel appointment booking from summary' })
    ).toBeTruthy();
    fireEvent.click(summary.getByRole('button', { name: 'Review appointment from summary' }));

    expect(await screen.findByText('Select a patient.')).toBeTruthy();
  });
});
