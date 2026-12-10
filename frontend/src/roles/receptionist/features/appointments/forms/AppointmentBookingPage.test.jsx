import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { AppointmentBookingPage } from './AppointmentBookingPage';

const mocks = vi.hoisted(() => ({
  navigate: vi.fn(),
  fetchDepartments: vi.fn(),
  fetchAppointmentTypes: vi.fn(),
  fetchBookingDoctors: vi.fn(),
  fetchAvailableSlots: vi.fn(),
  fetchAppointmentList: vi.fn(),
  fetchConsultationFee: vi.fn(),
  fetchPatientDirectory: vi.fn(),
  getReceptionistContext: vi.fn(),
  fetchGenderMasters: vi.fn(),
  createAppointment: vi.fn(),
}));

vi.mock('react-router-dom', () => ({ useNavigate: () => mocks.navigate }));
vi.mock('../../appointments/services/appointmentApi', () => ({
  fetchDepartments: mocks.fetchDepartments,
  fetchAppointmentTypes: mocks.fetchAppointmentTypes,
  fetchBookingDoctors: mocks.fetchBookingDoctors,
  fetchAvailableSlots: mocks.fetchAvailableSlots,
  fetchAppointmentList: mocks.fetchAppointmentList,
  fetchConsultationFee: mocks.fetchConsultationFee,
  fetchPatientDirectory: mocks.fetchPatientDirectory,
  getReceptionistContext: mocks.getReceptionistContext,
  createAppointment: mocks.createAppointment,
}));
vi.mock('../../patients/services/patientApi', () => ({
  fetchGenderMasters: mocks.fetchGenderMasters,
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
          aria-label="Available time slot"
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
              hour: () => hour,
              minute: () => minute,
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

function slotsForDate(date) {
  const [year, month, day] = date.split('-').map(Number);
  const now = new Date();
  const start = new Date(year, month - 1, day, now.getHours(), now.getMinutes(), 0, 0);
  return [0, 30].map((offset) => {
    const slotStart = new Date(start.getTime() + offset * 60_000);
    return {
      startAt: slotStart.toISOString(),
      endAt: new Date(slotStart.getTime() + 30 * 60_000).toISOString(),
    };
  });
}

async function choosePatient() {
  fireEvent.change(screen.getByLabelText(/Select patient/), { target: { value: 'Asha' } });
  fireEvent.click(await screen.findByRole('option', { name: /Asha Verma/ }));
}

async function chooseDoctor(department = CARDIOLOGY_ID) {
  fireEvent.change(screen.getByLabelText('Department *'), {
    target: { value: department },
  });
  await waitFor(() => expect(mocks.fetchBookingDoctors).toHaveBeenCalledWith(department));
  const doctorSelect = screen.getByLabelText('Doctor *');
  await waitFor(() => expect(doctorSelect.disabled).toBe(false));
  fireEvent.change(doctorSelect, { target: { value: department === CARDIOLOGY_ID ? 'doctor-cardio' : 'doctor-ortho' } });
  await waitFor(() => expect(mocks.fetchAvailableSlots).toHaveBeenCalled());
}

describe('AppointmentBookingPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.getReceptionistContext.mockResolvedValue({ branchId: 'branch-1', branchName: 'Main branch' });
    mocks.fetchDepartments.mockResolvedValue([
      { id: CARDIOLOGY_ID, name: 'Cardiology', activeDoctorCount: 4, inactiveDoctorCount: 2 },
      { id: ORTHOPEDICS_ID, name: 'Orthopedics', activeDoctorCount: 1, inactiveDoctorCount: 0 },
    ]);
    mocks.fetchAppointmentTypes.mockResolvedValue({
      content: [{ id: 'type-new', name: 'New consultation', code: 'NEW' }],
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
    mocks.fetchAvailableSlots.mockImplementation(async ({ date }) => slotsForDate(date));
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
    mocks.createAppointment.mockResolvedValue({
      id: 'appointment-1',
      bookedAt: '2026-12-10T12:00:00Z',
    });
  });

  afterEach(cleanup);

  it('allows selecting new or follow-up consultation type', async () => {
    render(<AppointmentBookingPage />);
    const consultationTypeSelect = await screen.findByLabelText('Consultation type *');

    expect([...consultationTypeSelect.options].map((option) => option.textContent)).toEqual([
      'New consultation',
      'Follow-up consultation',
    ]);
    fireEvent.change(consultationTypeSelect, { target: { value: 'FOLLOW_UP' } });
    expect(consultationTypeSelect.value).toBe('FOLLOW_UP');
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

    expect(await screen.findByRole('option', { name: /Asha Verma/ })).toBeTruthy();
    expect(mocks.fetchPatientDirectory).toHaveBeenCalledWith({ query: '', size: 8 });
  });

  it('defaults the date and time locally and reports missing required selections by field', async () => {
    render(<AppointmentBookingPage />);

    const dateInput = await screen.findByLabelText('Appointment date');
    const timeInput = screen.getByLabelText('Available time slot');
    expect(dateInput.value).toBe(localDate());
    expect(timeInput.value).toMatch(/^\d{2}:\d{2} (AM|PM)$/);

    fireEvent.click(screen.getByRole('button', { name: /Review appointment/ }));
    expect(await screen.findByText('Select a patient.')).toBeTruthy();
    expect(screen.getByText('Select a department.')).toBeTruthy();
    expect(screen.getByText('Select a doctor.')).toBeTruthy();
  });

  it('reports missing appointment date, available time, and consultation mode by field', async () => {
    render(<AppointmentBookingPage />);
    await screen.findByLabelText('Department *');
    await chooseDoctor();

    fireEvent.change(screen.getByLabelText('Available time slot'), { target: { value: '' } });
    fireEvent.change(screen.getByLabelText('Appointment date'), { target: { value: '' } });
    fireEvent.change(screen.getByLabelText('Consultation mode *'), { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: /Review appointment/ }));

    expect(await screen.findByText('Select an appointment date.')).toBeTruthy();
    expect(screen.getByText('Select an available time.')).toBeTruthy();
    expect(screen.getByText('Select a consultation mode.')).toBeTruthy();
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
    await waitFor(() => expect(mocks.fetchBookingDoctors).toHaveBeenCalledWith(ORTHOPEDICS_ID));
    await waitFor(() => expect(doctorSelect.value).toBe(''));
    expect([...doctorSelect.options].map((option) => option.value)).toContain('doctor-ortho');
    expect([...doctorSelect.options].map((option) => option.value)).not.toContain('doctor-cardio');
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

  it('requires an available selected time and persists the appointment details with the server booking time', async () => {
    render(<AppointmentBookingPage />);
    await screen.findByLabelText(/Select patient/);
    await choosePatient();
    await chooseDoctor();

    const dateInput = screen.getByLabelText('Appointment date');
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    const nextDate = localDate(tomorrow);
    fireEvent.change(dateInput, { target: { value: nextDate } });
    await waitFor(() => expect(mocks.fetchAvailableSlots).toHaveBeenLastCalledWith({
      doctorId: 'doctor-cardio',
      departmentId: CARDIOLOGY_ID,
      date: nextDate,
    }));

    const selectedSlot = slotsForDate(nextDate)[1];
    const selectedTime = new Date(selectedSlot.startAt).toLocaleTimeString('en-US', {
      hour: '2-digit',
      minute: '2-digit',
      hour12: true,
    });
    fireEvent.change(screen.getByLabelText('Available time slot'), { target: { value: selectedTime } });
    fireEvent.change(screen.getByLabelText(/Appointment reason/), { target: { value: 'Follow-up' } });
    fireEvent.click(screen.getByRole('button', { name: /Review appointment/ }));
    expect(await screen.findByRole('heading', { name: 'Review appointment' })).toBeTruthy();
    expect(screen.getByText('Follow-up')).toBeTruthy();
    expect(screen.getByText('Hospital Visit')).toBeTruthy();

    fireEvent.click(screen.getByRole('button', { name: 'Confirm booking' }));
    expect(await screen.findByText(/Appointment created successfully/)).toBeTruthy();
    expect(screen.getByText(/Booking date & time:/)).toBeTruthy();
    expect(mocks.createAppointment).toHaveBeenCalledWith(expect.objectContaining({
      patientId: 'patient-1',
      departmentId: CARDIOLOGY_ID,
      doctorId: 'doctor-cardio',
      consultationMode: 'Hospital Visit',
      reason: 'Follow-up',
      scheduledStartAt: selectedSlot.startAt,
      scheduledEndAt: selectedSlot.endAt,
    }));
  });
});
