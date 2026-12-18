import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { IPDTransferForm } from './IPDTransferForm';
import {
  fetchBed,
  transferBed,
  fetchPatient,
  searchPatients,
  fetchAdmissions,
  fetchAvailableBeds,
  fetchActiveBedAssignment,
  fetchEffectiveBedPricing,
} from '../services/ipdApi';

vi.mock('../services/ipdApi', () => ({
  fetchActiveBedAssignment: vi.fn(),
  fetchAdmissions: vi.fn(),
  fetchPatient: vi.fn(),
  fetchAvailableBeds: vi.fn(),
  fetchBed: vi.fn(),
  fetchEffectiveBedPricing: vi.fn(),
  searchPatients: vi.fn(),
  transferBed: vi.fn(),
}));

const admission = { id: 'admission-1', patientId: 'patient-1', admissionNumber: 'ADM-001', status: 'ADMITTED' };
const patient = { id: 'patient-1', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-001' };
const currentBed = { id: 'bed-current', wardName: 'North Ward', roomNumber: '101', bedNumber: '101-A' };
const targetBed = { id: 'bed-target', wardId: 'ward-2', wardName: 'South Ward', roomId: 'room-2', roomNumber: '202', bedNumber: '202-A', bedType: 'STANDARD', status: 'AVAILABLE' };
const assignment = { id: 'assignment-current', admissionId: admission.id, bedId: currentBed.id, status: 'ACTIVE' };
const pricing = { status: 'PRICE_READY', price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01' } };

function renderTransfer(props = {}) {
  return render(<IPDTransferForm
    admission={admission}
    patient={patient}
    onCancel={vi.fn()}
    onSubmit={vi.fn()}
    onToast={vi.fn()}
    {...props}
  />);
}

async function chooseDestination(reason = 'Clinical requirement') {
  fireEvent.change(await screen.findByLabelText('Available destination bed'), {
    target: { value: targetBed.id },
  });
  fireEvent.change(screen.getByLabelText('Transfer reason'), { target: { value: reason } });
  await screen.findByText(/2400 INR \/ day/);
}

afterEach(cleanup);

describe('IPDTransferForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchAdmissions.mockResolvedValue([]);
    fetchPatient.mockResolvedValue(patient);
    fetchActiveBedAssignment.mockResolvedValue(assignment);
    fetchAvailableBeds.mockResolvedValue([targetBed]);
    fetchBed.mockResolvedValue(currentBed);
    fetchEffectiveBedPricing.mockResolvedValue(pricing);
    searchPatients.mockResolvedValue([patient]);
    transferBed.mockResolvedValue({ id: 'assignment-next', bedId: targetBed.id, status: 'ACTIVE' });
  });

  it('loads the current placement, reviews the destination, and confirms the transfer', async () => {
    const onSubmit = vi.fn();
    renderTransfer({ onSubmit, sessionRole: 'HOSPITAL_ADMIN' });

    expect(await screen.findByText(/North Ward · Room 101 · Bed 101-A/)).toBeTruthy();
    await chooseDestination('Move for clinical observation');
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    expect(await screen.findByRole('region', { name: 'Transfer review' })).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Confirm transfer' }));

    await waitFor(() => expect(transferBed).toHaveBeenCalledWith(admission.id, {
      bedId: targetBed.id,
      reason: 'Move for clinical observation',
    }, 'HOSPITAL_ADMIN'));
    expect(onSubmit).toHaveBeenCalledWith({ id: 'assignment-next', bedId: targetBed.id, status: 'ACTIVE' });
  });

  it('lets the header transfer workflow select an active admission', async () => {
    fetchAdmissions.mockResolvedValue([admission]);
    renderTransfer({ admission: null, patient: null });

    fireEvent.change(screen.getByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha Verma.*UH-001/ }));

    expect(await screen.findByLabelText('Active admission (Auto-filled)')).toHaveValue('ADM-001');
    expect(await screen.findByText(/North Ward · Room 101 · Bed 101-A/)).toBeTruthy();
    expect(fetchActiveBedAssignment).toHaveBeenCalledWith(admission.id, undefined);
    expect(screen.getByLabelText('Available destination bed')).toBeEnabled();
    expect(screen.getByLabelText('Transfer reason')).toBeEnabled();
  });

  it('does not offer the current bed as a destination', async () => {
    fetchAvailableBeds.mockResolvedValue([{
      ...targetBed,
      id: currentBed.id,
      bedNumber: currentBed.bedNumber,
    }, targetBed]);
    renderTransfer();

    const select = await screen.findByLabelText('Available destination bed');
    expect([...select.options].some((option) => option.value === currentBed.id)).toBe(false);
  });

  it('retries active assignment and available-bed loading', async () => {
    fetchActiveBedAssignment
      .mockRejectedValueOnce(new Error('Assignment service unavailable.'))
      .mockResolvedValueOnce(assignment);
    renderTransfer();

    expect(await screen.findByRole('alert')).toHaveTextContent('Assignment service unavailable.');
    fireEvent.click(screen.getByRole('button', { name: 'Retry transfer options' }));

    expect(await screen.findByLabelText('Available destination bed')).toBeInTheDocument();
    expect(fetchActiveBedAssignment).toHaveBeenCalledTimes(2);
  });

  it('requires a transfer reason before review', async () => {
    renderTransfer();
    fireEvent.change(await screen.findByLabelText('Available destination bed'), {
      target: { value: targetBed.id },
    });
    await screen.findByText(/2400 INR \/ day/);

    expect(screen.getByRole('button', { name: 'Review transfer' })).toBeDisabled();
  });

  it('retries destination pricing without clearing the transfer reason', async () => {
    fetchEffectiveBedPricing
      .mockRejectedValueOnce(new Error('Pricing service unavailable.'))
      .mockResolvedValueOnce(pricing);
    renderTransfer();
    fireEvent.change(await screen.findByLabelText('Available destination bed'), {
      target: { value: targetBed.id },
    });
    const reason = screen.getByLabelText('Transfer reason');
    fireEvent.change(reason, { target: { value: 'Move for observation' } });

    expect(await screen.findByRole('alert')).toHaveTextContent('Pricing service unavailable.');
    fireEvent.click(screen.getByRole('button', { name: 'Retry bed pricing' }));

    await screen.findByText(/2400 INR \/ day/);
    expect(reason).toHaveValue('Move for observation');
  });

  it('rejects a destination that became unavailable before confirmation', async () => {
    fetchAvailableBeds
      .mockResolvedValueOnce([targetBed])
      .mockResolvedValueOnce([]);
    renderTransfer();
    await chooseDestination();
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    expect((await screen.findByRole('alert')).textContent).toMatch(/no longer available/i);
    expect(transferBed).not.toHaveBeenCalled();
  });

  it('rejects a stale active assignment before submitting the transfer', async () => {
    fetchActiveBedAssignment
      .mockResolvedValueOnce(assignment)
      .mockResolvedValueOnce({ ...assignment, id: 'assignment-replaced' });
    renderTransfer();
    await chooseDestination();
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    expect((await screen.findByRole('alert')).textContent).toMatch(/assignment changed/i);
    expect(transferBed).not.toHaveBeenCalled();
  });

  it('prevents duplicate transfer submissions', async () => {
    let finishTransfer;
    transferBed.mockImplementation(() => new Promise((resolve) => { finishTransfer = resolve; }));
    renderTransfer();
    await chooseDestination();
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    const confirmButton = await screen.findByRole('button', { name: 'Confirm transfer' });
    fireEvent.click(confirmButton);
    fireEvent.click(confirmButton);
    await waitFor(() => expect(transferBed).toHaveBeenCalledTimes(1));
    finishTransfer({ id: 'assignment-next', bedId: targetBed.id, status: 'ACTIVE' });
  });

  it('surfaces transfer API errors', async () => {
    transferBed.mockRejectedValue(new Error('Transfer permission denied.'));
    renderTransfer();
    await chooseDestination();
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    expect((await screen.findByRole('alert')).textContent).toMatch(/permission denied/i);
  });
});
