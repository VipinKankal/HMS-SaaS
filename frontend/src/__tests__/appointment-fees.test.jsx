import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import AppointmentsPage from '../roles/receptionist/appointments/AppointmentsPage';
import { appointmentService } from '../api/appointment.api';
vi.mock('../api/appointment.api', () => ({ appointmentService: { list: vi.fn(), getConsultationFee: vi.fn(), getAvailableSlots: vi.fn(), create: vi.fn() } }));
vi.mock('../api/patient.api', () => ({ patientService: { list: vi.fn().mockResolvedValue([]) } }));
vi.mock('../api/doctor.api', () => ({ doctorService: { list: vi.fn().mockResolvedValue([{ id: 'doctor', name: 'Dr Test' }]) } }));
vi.mock('../api/master.api', () => ({ masterService: { departments: vi.fn().mockResolvedValue([]), appointmentTypes: vi.fn().mockResolvedValue([{ id: 'type', name: 'Consultation' }]) } }));
function show() {
  return render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}><MemoryRouter initialEntries={['/receptionist/appointments/book-appointment']}><AppointmentsPage /></MemoryRouter></QueryClientProvider>);
}
async function chooseDoctorAndType() {
  await screen.findByRole('option', { name: 'Dr Test' });
  fireEvent.change(screen.getByRole('combobox', { name: 'Doctor *' }), { target: { value: 'doctor' } });
  fireEvent.change(screen.getByRole('combobox', { name: 'Appointment type *' }), { target: { value: 'type' } });
}
beforeEach(() => { vi.clearAllMocks(); appointmentService.list.mockResolvedValue([]); });
describe('Receptionist backend fee integration', () => {
  it('keeps unpriced doctors visible and blocks booking on missing fee', async () => {
    appointmentService.getConsultationFee.mockRejectedValue(new Error('Fees pending owner setup'));
    show(); await chooseDoctorAndType();
    expect(await screen.findByText(/Fee Pending \/ Not Configured/)).toBeInTheDocument();
    expect(screen.getByRole('option', { name: 'Dr Test' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Confirm booking' })).toBeDisabled();
    expect(appointmentService.create).not.toHaveBeenCalled();
  });
  it('shows server follow-up eligibility and its original-window expiry', async () => {
    appointmentService.getConsultationFee.mockResolvedValue({ fee: 300, currencyCode: 'INR', eligibility: { eligible: true, reason: 'WITHIN_7_DAYS', eligibilityExpiresOn: '2026-11-01' } });
    show(); await chooseDoctorAndType();
    expect(await screen.findByText(/Follow-up consultation.*2026-11-01/)).toBeInTheDocument();
    expect(screen.getByText(/Consultation fee: INR 300/)).toBeInTheDocument();
  });
  it('uses the backend new-consultation amount after the eligibility window expires', async () => {
    appointmentService.getConsultationFee.mockResolvedValue({ fee: 500, currencyCode: 'INR', eligibility: { eligible: false, reason: 'FOLLOW_UP_WINDOW_EXPIRED', eligibilityExpiresOn: '2026-10-01' } });
    show(); await chooseDoctorAndType();
    expect(await screen.findByText(/New consultation.*FOLLOW UP WINDOW EXPIRED/)).toBeInTheDocument();
    expect(screen.getByText(/Consultation fee: INR 500/)).toBeInTheDocument();
  });
});
