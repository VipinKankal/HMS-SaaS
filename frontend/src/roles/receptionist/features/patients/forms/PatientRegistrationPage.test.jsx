import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { formatIndianMobileInput } from '../registry/lib/format';
import { PatientRegistrationPage } from './PatientRegistrationPage';
import {
  registerPatient,
  fetchGenderMasters,
  fetchBloodGroupMasters,
  fetchPatientMobileDuplicate,
} from '../registry/lib/patients/service';

vi.mock('../registry/lib/patients/service', () => ({
  fetchBloodGroupMasters: vi.fn(),
  fetchGenderMasters: vi.fn(),
  fetchPatientMobileDuplicate: vi.fn(),
  registerPatient: vi.fn(),
}));

const genders = [
  { id: 'female', code: 'FEMALE', name: 'Female', status: 'ACTIVE' },
  { id: 'male', code: 'MALE', name: 'Male', status: 'ACTIVE' },
  { id: 'other', code: 'OTHER', name: 'Other', status: 'ACTIVE' },
  { id: 'undisclosed', code: 'UNDISCLOSED', name: 'Undisclosed', status: 'ACTIVE' },
];

describe('PatientRegistrationPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.stubGlobal('scrollTo', vi.fn());
    fetchGenderMasters.mockResolvedValue(genders);
    fetchBloodGroupMasters.mockResolvedValue([]);
    fetchPatientMobileDuplicate.mockResolvedValue(false);
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('validates standard details and registers the patient with uploaded proof', async () => {
    const registration = {
      id: 'patient-1',
      uhid: 'UHID000044',
      firstName: 'Asha',
      lastName: 'Verma',
      createdAt: '2026-12-26T10:00:00Z',
    };
    registerPatient.mockResolvedValue(registration);
    const onRegister = vi.fn();
    const onToast = vi.fn();
    render(
      <PatientRegistrationPage
        mode="normal"
        onCancel={vi.fn()}
        onToast={onToast}
        onRegister={onRegister}
      />
    );

    await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled());
    expect(screen.queryByText('Gender is required.')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    expect(await screen.findByText('First name is required.')).toBeInTheDocument();
    expect(screen.getByLabelText(/Gender/).querySelector('option')?.value).toBe('');
    expect(screen.getByText('Gender is required.')).toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText('Asha'), { target: { value: 'Asha' } });
    fireEvent.change(screen.getByPlaceholderText('Verma'), { target: { value: 'Verma' } });
    fireEvent.change(screen.getByLabelText(/Gender/), { target: { value: 'Female' } });
    fireEvent.change(screen.getByLabelText(/Date of birth/), { target: { value: '1990-04-12' } });
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));

    fireEvent.change(screen.getByPlaceholderText('98765 43210'), {
      target: { value: '9876543210' },
    });
    fireEvent.blur(screen.getByPlaceholderText('98765 43210'));
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));

    fireEvent.change(screen.getByLabelText(/ID proof type/), {
      target: { value: 'Aadhaar Card' },
    });
    expect(screen.getByText('0 attached · Aadhaar Card')).toBeInTheDocument();
    const proof = new File(['%PDF-1.7'], 'identity.pdf', { type: 'application/pdf' });
    fireEvent.change(screen.getByLabelText('Upload ID proof documents'), {
      target: { files: [proof] },
    });
    expect(screen.getByText('1 attached · Aadhaar Card')).toBeInTheDocument();
    const documentRow = screen.getByText('identity.pdf').closest('li');
    expect(documentRow).toHaveClass('document-row');
    expect(within(documentRow).getByRole('button', { name: 'View' })).toBeInTheDocument();
    expect(within(documentRow).getByRole('button', { name: 'Remove' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.click(screen.getByRole('checkbox'));
    fireEvent.click(screen.getByRole('button', { name: 'Register patient' }));

    await screen.findByText('Asha Verma is registered');
    await waitFor(() => expect(registerPatient).toHaveBeenCalledOnce());
    const [payload, documents, idempotencyKey] = registerPatient.mock.calls[0];
    expect(payload).toMatchObject({
      firstName: 'Asha',
      lastName: 'Verma',
      registrationMode: 'STANDARD',
    });
    expect(documents).toEqual([proof]);
    expect(idempotencyKey).toMatch(/^[0-9a-f-]{36}$/i);
    expect(onToast).toHaveBeenCalledWith(expect.stringContaining('UHID000044'));

    fireEvent.click(screen.getByRole('button', { name: 'Go to patient records' }));
    expect(onRegister).toHaveBeenCalledWith(
      expect.objectContaining({ backendId: 'patient-1', id: 'UHID000044' })
    );
  });

  it('registers an unknown emergency patient with consent and a stable idempotency key', async () => {
    const registration = {
      id: 'patient-unknown',
      uhid: 'UHID000043',
      firstName: 'Unknown',
      middleName: 'Emergency',
      lastName: 'Patient',
      createdAt: '2026-12-26T10:00:00Z',
    };
    registerPatient.mockResolvedValue(registration);
    const onRegister = vi.fn();
    render(
      <PatientRegistrationPage
        mode="emergency"
        onCancel={vi.fn()}
        onToast={vi.fn()}
        onRegister={onRegister}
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
    const [payload, documents, idempotencyKey] = registerPatient.mock.calls[0];
    expect(payload).toMatchObject({
      firstName: 'Unknown',
      middleName: 'Emergency',
      lastName: 'Patient',
      registrationMode: 'EMERGENCY',
      consents: [{ consentType: 'PATIENT_REGISTRATION', consentVersion: '1' }],
    });
    expect(documents).toEqual([]);
    expect(idempotencyKey).toMatch(/^[0-9a-f-]{36}$/i);

    fireEvent.click(screen.getByRole('button', { name: 'Go to patient records' }));
    expect(onRegister).toHaveBeenCalledWith(
      expect.objectContaining({ backendId: 'patient-unknown', id: 'UHID000043' })
    );
  });

  it('shows the selected emergency ID type and focuses the unavailable-consent reason', async () => {
    render(
      <PatientRegistrationPage
        mode="emergency"
        onCancel={vi.fn()}
        onToast={vi.fn()}
        onRegister={vi.fn()}
      />
    );

    await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled());
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    fireEvent.change(screen.getByLabelText(/ID proof type/), {
      target: { value: 'Aadhaar Card' },
    });
    expect(screen.getByText('0 attached · Aadhaar Card')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Consent status/), {
      target: { value: 'Unavailable' },
    });
    const reason = screen.getByLabelText(/Reason consent is unavailable/);
    expect(reason).toBeInTheDocument();
    expect(reason).toHaveFocus();
    expect(reason.closest('.consent-reason-field')).toBeInTheDocument();
  });

  it('warns when a standard mobile number is already in use', async () => {
    fetchPatientMobileDuplicate.mockResolvedValue(true);
    render(
      <PatientRegistrationPage
        mode="normal"
        onCancel={vi.fn()}
        onToast={vi.fn()}
        onRegister={vi.fn()}
      />
    );
    await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled());
    fireEvent.change(screen.getByPlaceholderText('Asha'), { target: { value: 'Asha' } });
    fireEvent.change(screen.getByPlaceholderText('Verma'), { target: { value: 'Verma' } });
    fireEvent.change(screen.getByLabelText(/Gender/), { target: { value: 'Female' } });
    fireEvent.change(screen.getByLabelText(/Date of birth/), { target: { value: '1990-04-12' } });
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));

    const mobile = screen.getByPlaceholderText('98765 43210');
    fireEvent.change(mobile, { target: { value: '9876543210' } });
    fireEvent.blur(mobile);

    expect(
      await screen.findByText(/A patient record already uses this mobile number/)
    ).toBeInTheDocument();
    expect(fetchPatientMobileDuplicate).toHaveBeenCalledWith('9876543210');
    expect(registerPatient).not.toHaveBeenCalled();
  });

  it('normalizes pasted mobile numbers without truncating the country prefix or retaining separators', () => {
    expect(formatIndianMobileInput('+91 87053 12345')).toBe('87053 12345');
    expect(formatIndianMobileInput('0091/87053-12345')).toBe('87053 12345');
    expect(formatIndianMobileInput('091/87053-12345')).toBe('87053 12345');
    expect(formatIndianMobileInput('9123456789')).toBe('91234 56789');
  });
});
