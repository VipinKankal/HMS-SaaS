import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, waitFor, cleanup, fireEvent } from '@testing-library/react';

import { RegistrationWorkspace } from './registration-workspace';
import {
  registerPatient,
  fetchGenderMasters,
  fetchPatientDirectory,
  fetchBloodGroupMasters,
  fetchPatientMobileDuplicate,
  fetchPatientRegistrationContext,
} from '../../lib/patients/service';

vi.mock('../../lib/patients/service', () => ({
  registerPatient: vi.fn(),
  fetchGenderMasters: vi.fn(),
  fetchBloodGroupMasters: vi.fn(),
  fetchPatientMobileDuplicate: vi.fn(),
  fetchPatientDirectory: vi.fn(),
  fetchPatientRegistrationContext: vi.fn(),
}));

describe('RegistrationWorkspace', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.stubGlobal('scrollTo', vi.fn());
    fetchGenderMasters.mockResolvedValue([]);
    fetchBloodGroupMasters.mockResolvedValue([]);
    fetchPatientMobileDuplicate.mockResolvedValue(false);
    fetchPatientDirectory.mockResolvedValue({ content: [], totalElements: 0 });
    fetchPatientRegistrationContext.mockResolvedValue({ timezone: 'Asia/Kolkata' });
  });

  afterEach(() => cleanup());

  it('tracks a successful emergency registration in the recent-patient state', async () => {
    registerPatient.mockResolvedValue({
      id: 'patient-emergency',
      uhid: 'UHID000012',
      firstName: 'Unknown',
      middleName: 'Emergency',
      lastName: 'Patient',
      registrationMode: 'EMERGENCY',
      createdAt: '2026-12-28T10:00:00Z',
    });
    const onPatientRegistered = vi.fn();
    render(
      <RegistrationWorkspace
        mode="emergency"
        onCancel={vi.fn()}
        onPatientRegistered={onPatientRegistered}
      />
    );

    await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled());
    fireEvent.click(screen.getByRole('radio', { name: /Unknown patient/ }));
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.change(screen.getByLabelText(/Consent status/), { target: { value: 'Obtained' } });
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.click(screen.getByRole('button', { name: 'Register emergency patient' }));

    await screen.findByText('Unknown Emergency Patient is registered');
    expect(onPatientRegistered).toHaveBeenCalledWith(
      expect.objectContaining({ backendId: 'patient-emergency', id: 'UHID000012' })
    );
  });

  it('passes the registered patient and registration from the success screen to booking', async () => {
    registerPatient.mockResolvedValue({
      id: 'patient-emergency',
      uhid: 'UHID000012',
      firstName: 'Unknown',
      middleName: 'Emergency',
      lastName: 'Patient',
      registrationMode: 'EMERGENCY',
      createdAt: '2026-12-28T10:00:00Z',
    });
    const onBookAppointment = vi.fn();
    render(
      <RegistrationWorkspace
        mode="emergency"
        onCancel={vi.fn()}
        onBookAppointment={onBookAppointment}
      />
    );

    await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled());
    fireEvent.click(screen.getByRole('radio', { name: /Unknown patient/ }));
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.change(screen.getByLabelText(/Consent status/), { target: { value: 'Obtained' } });
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.click(screen.getByRole('button', { name: 'Register emergency patient' }));

    await screen.findByText('Unknown Emergency Patient is registered');
    fireEvent.click(screen.getByRole('button', { name: /Book appointment/ }));
    expect(onBookAppointment).toHaveBeenCalledWith({
      patient: expect.objectContaining({
        backendId: 'patient-emergency',
        id: 'UHID000012',
        name: 'Unknown Emergency Patient',
      }),
      registration: expect.objectContaining({
        id: 'patient-emergency',
        uhid: 'UHID000012',
        registrationMode: 'EMERGENCY',
      }),
    });
  });

  it('asks before discarding dirty registration state', async () => {
    const onCancel = vi.fn();
    const confirm = vi.spyOn(window, 'confirm')
      .mockReturnValueOnce(false)
      .mockReturnValueOnce(true);
    render(<RegistrationWorkspace mode="normal" onCancel={onCancel} />);

    await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled());
    fireEvent.change(screen.getByPlaceholderText('Asha'), { target: { value: 'Asha' } });
    fireEvent.click(screen.getByRole('button', { name: 'Patient records' }));
    expect(confirm).toHaveBeenCalledWith('Discard this patient registration?');
    expect(onCancel).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Patient records' }));
    expect(onCancel).toHaveBeenCalledOnce();
  });
});
