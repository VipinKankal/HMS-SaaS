import '@testing-library/jest-dom/vitest';

import React from 'react';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, waitFor, cleanup, fireEvent } from '@testing-library/react';

import { IPDAdmissionForm } from './IPDAdmissionForm';
import { fetchPaymentMethods } from '../../billing/services/billingApi';
import {
  fetchPatient,
  fetchAllBeds,
  searchPatients,
  createAdmission,
  fetchAvailableBeds,
  fetchEligibleDoctors,
  fetchEffectiveBedPricing,
  fetchAdmissionTypeOptions,
  fetchEffectiveAdmissionPricing,
} from '../services/ipdApi';

vi.mock('../services/ipdApi', () => ({
  searchPatients: vi.fn(),
  createAdmission: vi.fn(),
  fetchAvailableBeds: vi.fn(),
  fetchAllBeds: vi.fn(),
  fetchAdmissionTypeOptions: vi.fn(),
  fetchPatient: vi.fn(),
  fetchEffectiveAdmissionPricing: vi.fn(),
  fetchEffectiveBedPricing: vi.fn(),
  fetchEligibleDoctors: vi.fn(),
}));
vi.mock('../../billing/services/billingApi', () => ({
  fetchPaymentMethods: vi.fn(),
}));

afterEach(cleanup);

const admissionTypeOptions = [
  { code: 'EMERGENCY', label: 'Emergency' },
  { code: 'ELECTIVE', label: 'Elective' },
  { code: 'MEDICAL', label: 'Medical' },
  { code: 'SURGICAL', label: 'Surgical' },
  { code: 'MATERNITY', label: 'Maternity' },
  { code: 'DAY_CARE', label: 'Day Care' },
  { code: 'OBSERVATION', label: 'Observation' },
  { code: 'TRANSFER', label: 'Inter-hospital Transfer' },
];

async function openOptions(label) {
  const combobox = await screen.findByRole('combobox', { name: label });
  await waitFor(() => expect(combobox).toBeEnabled());
  fireEvent.mouseDown(combobox);
  return screen.findAllByRole('option');
}

async function selectOption(label, optionName) {
  await openOptions(label);
  fireEvent.click(await screen.findByRole('option', { name: optionName }));
  return screen.getByRole('combobox', { name: label });
}

async function selectAvailableBed(bedName = 'Bed 101-A') {
  await selectOption('Ward', 'North Ward');
  await selectOption('Room', 'Room 101');
  return selectOption('Bed', bedName);
}

describe('IPDAdmissionForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchAvailableBeds.mockResolvedValue([
      {
        id: 'bed-1',
        wardId: 'ward-1',
        wardName: 'North Ward',
        roomId: 'room-1',
        roomNumber: '101',
        bedNumber: '101-A',
        bedType: 'STANDARD',
        status: 'AVAILABLE',
      },
    ]);
    fetchAllBeds.mockResolvedValue({
      content: [
        {
          id: 'bed-1',
          wardId: 'ward-1',
          wardName: 'North Ward',
          roomId: 'room-1',
          roomNumber: '101',
          bedNumber: '101-A',
          bedType: 'STANDARD',
          status: 'AVAILABLE',
        },
      ],
    });
    fetchAdmissionTypeOptions.mockResolvedValue(admissionTypeOptions);
    fetchEligibleDoctors.mockResolvedValue([]);
    fetchPaymentMethods.mockResolvedValue([]);
    fetchEffectiveAdmissionPricing.mockResolvedValue({
      status: 'CONFIGURED',
      price: { amount: 2400, currency: 'INR' },
    });
  });

  it('aborts initial bed and doctor list requests on unmount', async () => {
    const { unmount } = render(<IPDAdmissionForm sessionRole="RECEPTIONIST" />);
    await waitFor(() => expect(fetchAllBeds).toHaveBeenCalledOnce());

    const { signal } = fetchAllBeds.mock.calls[0][1];
    expect(signal).toBeInstanceOf(AbortSignal);
    unmount();
    expect(signal.aborted).toBe(true);
  });

  it('closes through both Close and Cancel callbacks', async () => {
    const onCancel = vi.fn();
    render(<IPDAdmissionForm onCancel={onCancel} />);

    fireEvent.click(document.querySelector('.ipd-admission-drawer-backdrop'));
    fireEvent.keyDown(screen.getByRole('dialog', { name: 'New IPD admission' }), {
      key: 'Escape',
    });
    expect(onCancel).not.toHaveBeenCalled();

    fireEvent.click(await screen.findByRole('button', { name: 'Close' }));
    expect(onCancel).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(onCancel).toHaveBeenCalledTimes(2);
  });

  it('filters rooms by ward and beds by room, clearing dependent selections when ward changes', async () => {
    fetchAvailableBeds.mockResolvedValue([
      {
        id: 'bed-101-a',
        wardId: 'ward-north',
        wardName: 'North Ward',
        roomId: 'room-101',
        roomNumber: '101',
        bedNumber: '101-A',
        status: 'AVAILABLE',
      },
      {
        id: 'bed-102-a',
        wardId: 'ward-north',
        wardName: 'North Ward',
        roomId: 'room-102',
        roomNumber: '102',
        bedNumber: '102-A',
        status: 'AVAILABLE',
      },
      {
        id: 'bed-201-a',
        wardId: 'ward-south',
        wardName: 'South Ward',
        roomId: 'room-201',
        roomNumber: '201',
        bedNumber: '201-A',
        status: 'AVAILABLE',
      },
    ]);
    fetchAllBeds.mockResolvedValue({
      content: [
        {
          id: 'bed-101-a',
          wardId: 'ward-north',
          wardName: 'North Ward',
          roomId: 'room-101',
          roomNumber: '101',
          bedNumber: '101-A',
          status: 'AVAILABLE',
        },
        {
          id: 'bed-102-a',
          wardId: 'ward-north',
          wardName: 'North Ward',
          roomId: 'room-102',
          roomNumber: '102',
          bedNumber: '102-A',
          status: 'AVAILABLE',
        },
        {
          id: 'bed-102-b',
          wardId: 'ward-north',
          wardName: 'North Ward',
          roomId: 'room-102',
          roomNumber: '102',
          bedNumber: '102-B',
          status: 'OCCUPIED',
        },
        {
          id: 'bed-201-a',
          wardId: 'ward-south',
          wardName: 'South Ward',
          roomId: 'room-201',
          roomNumber: '201',
          bedNumber: '201-A',
          status: 'AVAILABLE',
        },
      ],
    });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR' },
    });
    const { container } = render(<IPDAdmissionForm />);

    await selectOption('Ward', 'North Ward');
    await selectOption('Room', 'Room 102');
    expect(
      container.querySelector('.ipd-bed-availability-count.is-available strong')
    ).toHaveTextContent('1');
    expect(
      container.querySelector('.ipd-bed-availability-count.is-unavailable strong')
    ).toHaveTextContent('1');
    const rooms = await openOptions('Room');
    expect(rooms.map((option) => option.textContent.trim())).toEqual([
      'Select room',
      'Room 101',
      'Room 102',
    ]);
    fireEvent.click(await screen.findByRole('option', { name: 'Room 102' }));
    const beds = await openOptions('Bed');
    expect(beds.map((option) => option.textContent.trim())).toEqual(['Select bed', 'Bed 102-A']);
    fireEvent.click(await screen.findByRole('option', { name: 'Bed 102-A' }));
    expect(screen.getByText('North Ward / Room 102 / Bed 102-A')).toBeInTheDocument();

    await openOptions('Ward');
    fireEvent.click(await screen.findByRole('option', { name: 'South Ward' }));
    expect(screen.getByRole('combobox', { name: 'Ward' })).toHaveTextContent('South Ward');
    expect(screen.getByRole('combobox', { name: 'Room' })).toBeEnabled();
    expect(screen.getByRole('combobox', { name: 'Room' })).toHaveTextContent('Select room');
    expect(screen.getByRole('combobox', { name: 'Bed' })).toHaveAttribute('aria-disabled', 'true');
    expect(screen.getByRole('combobox', { name: 'Bed' })).toHaveTextContent('Select bed');
    expect(screen.queryByText('North Ward / Room 102 / Bed 102-A')).not.toBeInTheDocument();
  });

  it('searches, selects a patient, loads bed pricing, and reviews admission', async () => {
    searchPatients.mockResolvedValue([
      { id: 'patient-1', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-001' },
    ]);
    fetchPatient.mockResolvedValue({
      id: 'patient-1',
      firstName: 'Asha',
      lastName: 'Verma',
      uhid: 'UH-001',
      dateOfBirth: '1992-04-10',
      status: 'ACTIVE',
    });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });

    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} />);
    expect(await screen.findByRole('dialog', { name: 'New IPD admission' })).toBeInTheDocument();

    fireEvent.change(await screen.findByLabelText('Search patient'), {
      target: { value: 'Asha' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await screen.findByLabelText('Patient Name (Auto-filled)');

    const admissionType = screen.getByRole('combobox', { name: 'Admission type' });
    expect(admissionType).toHaveAttribute('aria-required', 'true');
    expect(admissionType).toHaveTextContent('Select an admission type');
    await selectOption('Admission type', 'Emergency');
    expect(admissionType).toHaveTextContent('Emergency');
    await selectAvailableBed();
    expect(screen.getByRole('combobox', { name: 'Bed' })).toHaveTextContent('Bed 101-A');
    expect(screen.getByText('North Ward / Room 101 / Bed 101-A')).toBeInTheDocument();
    await screen.findByText(/2400 INR \/ day/i);
    expect(screen.getByText('Ward / Room / Bed Allocation amount')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    expect(await screen.findByText('Review before confirmation')).toBeTruthy();
    expect(screen.getByText('Not provided')).toBeInTheDocument();
  });

  it('renders all eight enum options from the API and shows an empty state when none are returned', async () => {
    render(<IPDAdmissionForm />);

    const options = await openOptions('Admission type');
    expect(options.map((option) => option.textContent.trim())).toEqual([
      'Select an admission type',
      'Emergency',
      'Elective',
      'Medical',
      'Surgical',
      'Maternity',
      'Day Care',
      'Observation',
      'Inter-hospital Transfer',
    ]);

    fetchAdmissionTypeOptions.mockResolvedValue([]);
    cleanup();
    render(<IPDAdmissionForm />);
    expect(await screen.findByText('No admission type options are available.')).toBeInTheDocument();
    expect(screen.getByRole('combobox', { name: 'Admission type' })).toHaveAttribute(
      'aria-disabled',
      'true'
    );
  });

  it('shows an error and retry without rendering hardcoded admission options', async () => {
    fetchAdmissionTypeOptions.mockRejectedValue(new Error('Admission types unavailable.'));
    render(<IPDAdmissionForm />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Admission types unavailable.');
    expect(screen.getByRole('button', { name: 'Retry admission types' })).toBeInTheDocument();
    expect(screen.queryByText('Emergency')).not.toBeInTheDocument();
    expect(screen.queryByText('Planned')).not.toBeInTheDocument();
    expect(screen.queryByText('Direct')).not.toBeInTheDocument();
  });

  it('retries admission types without clearing patient, doctor, reason, or bed selections', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEligibleDoctors.mockResolvedValue([
      { doctorId: 'doctor-1', firstName: 'Meera', lastName: 'Shah' },
    ]);
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });
    fetchAdmissionTypeOptions
      .mockRejectedValueOnce(new Error('Admission types unavailable.'))
      .mockResolvedValue(admissionTypeOptions);
    render(<IPDAdmissionForm />);

    fireEvent.change(await screen.findByLabelText('Search patient'), {
      target: { value: 'Asha' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: 'Doctor Information' }));
    await selectOption('Admitting doctor (optional)', 'Meera Shah');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectAvailableBed();
    await screen.findByText(/2400 INR \/ day/i);

    fireEvent.click(await screen.findByRole('button', { name: 'Retry admission types' }));
    await selectOption('Admission type', 'Emergency');

    expect(screen.getByLabelText('Patient Name (Auto-filled)')).toHaveValue('Asha');
    expect(screen.getByRole('combobox', { name: 'Admitting doctor (optional)' })).toHaveTextContent(
      'Meera Shah'
    );
    expect(screen.getByLabelText('Admission reason')).toHaveValue('Observation');
    expect(screen.getByRole('combobox', { name: 'Bed' })).toHaveTextContent('Bed 101-A');
  });

  it('blocks review when the required Admission Type is not selected', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });
    render(<IPDAdmissionForm />);

    fireEvent.change(await screen.findByLabelText('Search patient'), {
      target: { value: 'Asha' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectAvailableBed();
    await screen.findByText(/2400 INR \/ day/i);

    expect(screen.getByRole('button', { name: 'Review admission' })).toBeDisabled();
  });

  it('shows and hides independent optional sections with their checkboxes', async () => {
    render(<IPDAdmissionForm />);

    const doctorSection = await screen.findByRole('checkbox', { name: 'Doctor Information' });
    const attendantSection = screen.getByRole('checkbox', {
      name: 'Attendant / Emergency Contact',
    });
    const insuranceSection = screen.getByRole('checkbox', { name: 'Insurance & Coverage' });

    expect(screen.queryByLabelText('Admitting doctor (optional)')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Contact name')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Insurance company')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Amount received now')).not.toBeInTheDocument();

    fireEvent.click(doctorSection);
    fireEvent.click(attendantSection);
    fireEvent.click(insuranceSection);

    expect(doctorSection).toBeChecked();
    expect(attendantSection).toBeChecked();
    expect(insuranceSection).toBeChecked();
    expect(screen.getByLabelText('Admitting doctor (optional)')).toBeInTheDocument();
    expect(screen.getByLabelText('Contact name')).toBeInTheDocument();
    expect(screen.getByLabelText('Insurance company')).toBeInTheDocument();

    fireEvent.click(doctorSection);
    fireEvent.click(attendantSection);
    fireEvent.click(insuranceSection);

    expect(doctorSection).not.toBeChecked();
    expect(attendantSection).not.toBeChecked();
    expect(insuranceSection).not.toBeChecked();
    expect(screen.queryByLabelText('Admitting doctor (optional)')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Contact name')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Insurance company')).not.toBeInTheDocument();
  });

  it('shows insurance coverage fields when enabled', async () => {
    render(<IPDAdmissionForm />);
    fireEvent.click(
      await screen.findByRole('checkbox', {
        name: 'Insurance & Coverage',
      })
    );

    expect(screen.getByLabelText('Insurance company')).toBeInTheDocument();
    expect(screen.getByLabelText('Policy number')).toBeInTheDocument();
    expect(screen.getByLabelText('TPA name')).toBeInTheDocument();
    expect(screen.getByLabelText('Pre-authorization number')).toBeInTheDocument();
  });

  it('blocks review for invalid attendant mobile and estimated deposit', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({
      id: 'patient-1',
      firstName: 'Asha',
      uhid: 'UH-001',
    });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR' },
    });

    render(<IPDAdmissionForm />);
    fireEvent.change(await screen.findByLabelText('Search patient'), {
      target: { value: 'Asha' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectAvailableBed();

    fireEvent.click(screen.getByRole('checkbox', { name: 'Attendant / Emergency Contact' }));
    fireEvent.change(screen.getByLabelText('Mobile number'), {
      target: { value: '123' },
    });
    fireEvent.click(screen.getByRole('radio', { name: 'Pay Now' }));
    const paymentMethod = screen.getByRole('combobox', { name: 'Payment method' });
    const advanceAmount = screen.getByLabelText('Amount received now');
    fireEvent.change(screen.getByLabelText('Amount received now'), {
      target: { value: '-100' },
    });

    expect(paymentMethod.closest('.ipd-form-grid-2')).toBe(
      advanceAmount.closest('.ipd-form-grid-2')
    );
    expect(screen.getByText(/10 to 15 digits/i)).toBeInTheDocument();
    expect(screen.getByText(/zero or a positive amount/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Review admission' })).toBeDisabled();
  });

  it('shows remaining admission balance after entering the amount received', async () => {
    fetchAvailableBeds.mockResolvedValue([
      {
        id: 'bed-102-a',
        wardId: 'ward-north',
        wardName: 'North Ward',
        roomId: 'room-102',
        roomNumber: '102',
        bedNumber: '102-A',
        status: 'AVAILABLE',
      },
    ]);
    fetchAllBeds.mockResolvedValue({
      content: [
        {
          id: 'bed-102-a',
          wardId: 'ward-north',
          wardName: 'North Ward',
          roomId: 'room-102',
          roomNumber: '102',
          bedNumber: '102-A',
          status: 'AVAILABLE',
        },
      ],
    });
    fetchEffectiveAdmissionPricing.mockResolvedValue({
      status: 'CONFIGURED',
      price: { amount: 2400, currency: 'INR' },
    });
    render(<IPDAdmissionForm />);

    await selectOption('Ward', 'North Ward');
    await selectOption('Room', 'Room 102');
    await selectOption('Bed', 'Bed 102-A');
    fireEvent.click(await screen.findByRole('radio', { name: 'Pay Now' }));
    await screen.findByText('Estimated admission bill total');
    expect(screen.getAllByText('2400 INR')).toHaveLength(2);
    expect(screen.getByText('Estimated remaining after amount received')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Amount received now'), {
      target: { value: '600' },
    });
    expect(screen.getByText('1800 INR')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Amount received now'), {
      target: { value: '2500' },
    });
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Amount received cannot exceed the admission bill total.'
    );
  });

  it('shows bed option errors without clearing entered admission values', async () => {
    fetchAvailableBeds.mockRejectedValue(new Error('Bed options unavailable.'));
    render(<IPDAdmissionForm />);

    const patientSearch = await screen.findByLabelText('Search patient');
    fireEvent.change(patientSearch, { target: { value: 'Asha' } });
    await selectOption('Admission type', 'Emergency');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });

    await screen.findByText('Bed options unavailable.');
    expect(patientSearch).toHaveValue('Asha');
    expect(screen.getByRole('combobox', { name: 'Admission type' })).toHaveTextContent('Emergency');
    expect(screen.getByLabelText('Admission reason')).toHaveValue('Observation');
  });

  it('clears the selected patient when the search query changes', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });

    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} />);
    const patientSearch = await screen.findByLabelText('Search patient');
    fireEvent.change(patientSearch, { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectAvailableBed();
    await screen.findByText(/2400 INR \/ day/i);

    fireEvent.change(patientSearch, { target: { value: 'Different patient' } });

    expect(screen.getByLabelText('Patient Name (Auto-filled)')).toHaveValue('');
    expect(screen.getByRole('button', { name: 'Review admission' })).toBeDisabled();
  });

  it('allows review with published bed pricing without separate admission-fee configuration', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR' },
    });
    fetchEffectiveAdmissionPricing.mockRejectedValue(
      new Error('Separate admission pricing is not configured.')
    );
    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} />);

    fireEvent.change(await screen.findByLabelText('Search patient'), {
      target: { value: 'Asha' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectAvailableBed();
    await screen.findByText(/2400 INR \/ day/i);

    expect(fetchEffectiveAdmissionPricing).not.toHaveBeenCalled();
    expect(screen.getByRole('button', { name: 'Review admission' })).toBeEnabled();
  });

  it('allows admission confirmation when optional attendant details are left blank', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR' },
    });
    createAdmission.mockResolvedValue({ id: 'admission-1' });

    render(<IPDAdmissionForm onSubmit={vi.fn()} />);
    fireEvent.change(await screen.findByLabelText('Search patient'), {
      target: { value: 'Asha' },
    });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    fireEvent.click(screen.getByRole('checkbox', { name: 'Attendant / Emergency Contact' }));
    await selectAvailableBed();
    await screen.findByText(/2400 INR \/ day/i);

    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm admission' }));

    await waitFor(() => expect(createAdmission).toHaveBeenCalledTimes(1));
  });

  it('refreshes and rejects a bed that becomes unavailable before confirmation', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });
    fetchAvailableBeds
      .mockResolvedValueOnce([
        {
          id: 'bed-1',
          wardId: 'ward-1',
          wardName: 'North Ward',
          roomId: 'room-1',
          roomNumber: '101',
          bedNumber: '101-A',
          bedType: 'STANDARD',
          status: 'AVAILABLE',
        },
      ])
      .mockResolvedValueOnce([]);

    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} />);
    fireEvent.change(await screen.findByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectAvailableBed();
    await screen.findByText(/2400 INR \/ day/i);
    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm admission' }));

    expect(await screen.findByText(/no longer available/i)).toBeTruthy();
    expect(createAdmission).not.toHaveBeenCalled();
  });

  it('prevents duplicate confirmation submissions', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });
    fetchAvailableBeds.mockResolvedValue([
      {
        id: 'bed-1',
        wardId: 'ward-1',
        wardName: 'North Ward',
        roomId: 'room-1',
        roomNumber: '101',
        bedNumber: '101-A',
        bedType: 'STANDARD',
        status: 'AVAILABLE',
      },
    ]);
    createAdmission.mockImplementation(
      () =>
        new Promise((resolve) =>
          setTimeout(() => resolve({ id: 'admission-1', admissionNumber: 'ADM-001' }), 50)
        )
    );
    const onSubmit = vi.fn();

    render(
      <IPDAdmissionForm
        sessionRole="RECEPTIONIST"
        onCancel={vi.fn()}
        onSubmit={onSubmit}
        onToast={vi.fn()}
      />
    );
    fireEvent.change(await screen.findByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectAvailableBed();
    fireEvent.click(screen.getByRole('checkbox', { name: 'Attendant / Emergency Contact' }));
    fireEvent.change(screen.getByLabelText('Contact name'), { target: { value: 'Ravi Verma' } });
    const relationship = screen.getByRole('combobox', { name: 'Relationship' });
    expect((await openOptions('Relationship')).map((option) => option.textContent.trim())).toEqual([
      'Select relationship',
      'Spouse',
      'Parent',
      'Child',
      'Sibling',
      'Friend',
      'Other',
    ]);
    fireEvent.click(screen.getByRole('option', { name: 'Sibling' }));
    expect(relationship).toHaveTextContent('Sibling');
    fireEvent.change(screen.getByLabelText('Mobile number'), { target: { value: '9876543210' } });
    await screen.findByText(/2400 INR \/ day/i);
    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    const confirm = await screen.findByRole('button', { name: 'Confirm admission' });
    fireEvent.click(confirm);
    fireEvent.click(confirm);

    await waitFor(() => expect(createAdmission).toHaveBeenCalledTimes(1));
    expect(await screen.findByRole('status')).toHaveTextContent('Admission created successfully.');
    expect(screen.getByRole('dialog', { name: 'New IPD admission' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Done' })).toBeEnabled();
    expect(onSubmit).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Done' }));
    expect(onSubmit).toHaveBeenCalledWith({ id: 'admission-1', admissionNumber: 'ADM-001' });
    expect(createAdmission).toHaveBeenCalledWith(
      {
        patientId: 'patient-1',
        admissionTypeCode: 'EMERGENCY',
        admissionDate: expect.any(String),
        admissionTime: expect.any(String),
        admissionSource: 'OPD',
        admissionPriority: 'ROUTINE',
        admittingDoctorId: null,
        attendingDoctorId: null,
        referringDoctorName: null,
        referringHospital: null,
        departmentSpecialty: null,
        referralNotes: null,
        paymentCategory: 'SELF_PAY',
        insuranceCompany: null,
        policyNumber: null,
        tpaName: null,
        corporateCompanyName: null,
        preAuthorizationNumber: null,
        estimatedDepositAmount: null,
        paymentChoice: 'PAY_LATER',
        paymentMethodId: null,
        amountReceived: null,
        attendantName: 'Ravi Verma',
        attendantRelationship: 'Sibling',
        attendantMobile: '9876543210',
        bedId: 'bed-1',
        reason: 'Observation',
      },
      'RECEPTIONIST'
    );
    expect(onSubmit).toHaveBeenCalledWith({ id: 'admission-1', admissionNumber: 'ADM-001' });
  });

  it('surfaces backend admission validation errors', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });
    createAdmission.mockRejectedValue(new Error('Patient already has an active IPD admission.'));

    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} />);
    fireEvent.change(await screen.findByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    fireEvent.change(screen.getByLabelText('Admission reason'), {
      target: { value: 'Observation' },
    });
    await selectAvailableBed();
    await screen.findByText(/2400 INR \/ day/i);
    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm admission' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Patient already has an active IPD admission.'
    );
  });

  it('submits estimate and amount received separately and shows the persisted financial result', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR' },
    });
    fetchPaymentMethods.mockResolvedValue([{ id: 'method-1', name: 'Cash' }]);
    const created = {
      id: 'admission-1',
      admissionNumber: 'ADM-001',
      billingStatus: 'BILLED',
      billNumber: 'BL-100',
      totalCharges: '2500.00',
      paidAmount: '400.00',
      outstandingAmount: '2100.00',
      paymentStatus: 'SUCCESS',
      receiptNumber: 'RCP-100',
      financialReviewRequired: false,
    };
    createAdmission.mockResolvedValue(created);
    const onSubmit = vi.fn();

    render(<IPDAdmissionForm sessionRole="RECEPTIONIST" onSubmit={onSubmit} />);
    fireEvent.change(await screen.findByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    await selectAvailableBed();
    fireEvent.click(screen.getByRole('radio', { name: 'Pay Now' }));
    await selectOption('Payment method', 'Cash');
    fireEvent.change(screen.getByLabelText('Estimated deposit (optional)'), {
      target: { value: '500' },
    });
    fireEvent.change(screen.getByLabelText('Amount received now'), {
      target: { value: '400' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    expect(screen.getByText('Estimated deposit')).toBeInTheDocument();
    expect(screen.getByText('Amount received now')).toBeInTheDocument();
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm admission' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Admission created successfully.');
    expect(createAdmission).toHaveBeenCalledWith(
      expect.objectContaining({
        paymentChoice: 'PAY_NOW',
        paymentMethodId: 'method-1',
        estimatedDepositAmount: 500,
        amountReceived: 400,
      }),
      'RECEPTIONIST'
    );
    expect(screen.getByText('BILLED')).toBeInTheDocument();
    expect(screen.getByText('BL-100')).toBeInTheDocument();
    expect(screen.getByText('2500.00')).toBeInTheDocument();
    expect(screen.getByText('400.00')).toBeInTheDocument();
    expect(screen.getByText('2100.00')).toBeInTheDocument();
    expect(screen.getByText('SUCCESS')).toBeInTheDocument();
    expect(screen.getByText('RCP-100')).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Done' }));
    expect(onSubmit).toHaveBeenCalledWith(created);
  });

  it('shows pending financial review instead of a bill or receipt when the tariff is missing', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR' },
    });
    createAdmission.mockResolvedValue({
      id: 'admission-1',
      admissionNumber: 'ADM-001',
      billingStatus: 'PENDING_FINANCIAL_REVIEW',
      financialReviewRequired: true,
      billNumber: null,
      receiptNumber: null,
    });

    render(<IPDAdmissionForm sessionRole="RECEPTIONIST" onSubmit={vi.fn()} />);
    fireEvent.change(await screen.findByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha.*UH-001/i }));
    await selectOption('Admission type', 'Emergency');
    await selectAvailableBed();
    await screen.findByText(/2400 INR \/ day/i);
    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm admission' }));

    expect(await screen.findByText('Pending financial review')).toBeInTheDocument();
    expect(screen.getByText(/no bill or receipt was issued/i)).toBeInTheDocument();
    expect(screen.queryByText('Bill number')).not.toBeInTheDocument();
    expect(screen.queryByText('Receipt number')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Done' })).toBeEnabled();
  });
});
