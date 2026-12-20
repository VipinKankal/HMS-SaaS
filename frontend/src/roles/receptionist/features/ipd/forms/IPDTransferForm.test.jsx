import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { IPDTransferForm } from './IPDTransferForm';
import {
  fetchPaymentMethods,
  recordPatientPayment,
  fetchPatientReceiptByPayment,
} from '../../billing/services/billingApi';
import {
  fetchBed,
  transferBed,
  fetchPatient,
  searchPatients,
  fetchAdmissions,
  fetchAvailableBeds,
  fetchBedTransferHistory,
  fetchActiveBedAssignment,
  fetchEffectiveBedPricing,
  fetchAdmissionBillingReconciliation,
} from '../services/ipdApi';

vi.mock('../../billing/services/billingApi', () => ({
  fetchPatientReceiptByPayment: vi.fn(),
  fetchPaymentMethods: vi.fn(),
  recordPatientPayment: vi.fn(),
}));

vi.mock('../services/ipdApi', () => ({
  fetchActiveBedAssignment: vi.fn(),
  fetchAdmissions: vi.fn(),
  fetchPatient: vi.fn(),
  fetchAvailableBeds: vi.fn(),
  fetchBed: vi.fn(),
  fetchEffectiveBedPricing: vi.fn(),
  fetchAdmissionBillingReconciliation: vi.fn(),
  searchPatients: vi.fn(),
  transferBed: vi.fn(),
  fetchBedTransferHistory: vi.fn(),
}));

const admission = { id: 'admission-1', patientId: 'patient-1', admissionNumber: 'ADM-001', status: 'ADMITTED' };
const patient = { id: 'patient-1', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-001' };
const currentBed = { id: 'bed-current', wardName: 'North Ward', roomNumber: '101', bedNumber: '101-A' };
const targetBed = { id: 'bed-target', wardId: 'ward-2', wardName: 'South Ward', roomId: 'room-2', roomNumber: '202', bedNumber: '202-A', bedType: 'STANDARD', status: 'AVAILABLE' };
const assignment = {
  id: 'assignment-current',
  admissionId: admission.id,
  bedId: currentBed.id,
  status: 'ACTIVE',
  ipdDailyTariff: 1800,
  ipdCurrencyCode: 'INR',
};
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
  fireEvent.change(await screen.findByLabelText('Ward'), {
    target: { value: targetBed.wardId },
  });
  fireEvent.change(screen.getByLabelText('Room'), {
    target: { value: targetBed.roomId },
  });
  fireEvent.change(screen.getByLabelText('Bed'), {
    target: { value: targetBed.id },
  });
  fireEvent.change(screen.getByLabelText('Transfer reason'), { target: { value: reason } });
  await screen.findByText(/2400 INR \/ day/);
  fireEvent.click(screen.getByLabelText('Pay Later'));
}

afterEach(cleanup);

describe('IPDTransferForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchBedTransferHistory.mockReset();
    fetchAdmissions.mockResolvedValue([]);
    fetchPatient.mockResolvedValue(patient);
    fetchActiveBedAssignment.mockResolvedValue(assignment);
    fetchAvailableBeds.mockResolvedValue([targetBed]);
    fetchBed.mockResolvedValue(currentBed);
    fetchEffectiveBedPricing.mockResolvedValue(pricing);
    fetchAdmissionBillingReconciliation.mockResolvedValue({
      bills: [{ id: 'ipd-bill-1', status: 'ISSUED', outstanding_amount: 750, currency_code: 'INR' }],
      outstanding: 750,
      currencyCode: 'INR',
    });
    fetchPaymentMethods.mockResolvedValue([
      { id: 'method-1', name: 'Cash', code: 'CASH' },
      { id: 'method-2', name: 'Cashless', code: 'CASHLESS' },
    ]);
    fetchPatientReceiptByPayment.mockResolvedValue({ receiptNumber: 'RCT-001' });
    recordPatientPayment.mockImplementation((billId) => Promise.resolve({
      id: `payment-${billId}`,
      status: 'SUCCESS',
    }));
    searchPatients.mockResolvedValue([patient]);
    transferBed.mockResolvedValue({ id: 'assignment-next', bedId: targetBed.id, status: 'ACTIVE' });
    fetchBedTransferHistory.mockResolvedValue([]);
  });

  it('loads the current placement, reviews the destination, and confirms the transfer', async () => {
    const onSubmit = vi.fn();
    renderTransfer({ onSubmit, sessionRole: 'HOSPITAL_ADMIN' });

    expect(await screen.findByText(/North Ward · Room 101 · Bed 101-A/)).toBeTruthy();
    await chooseDestination('Move for clinical observation');
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    expect(await screen.findByRole('region', { name: 'Transfer review' })).toBeTruthy();
    expect(screen.getByLabelText('Bed'))
      .toHaveValue(targetBed.id);
    expect(screen.getByLabelText('Bed')).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: 'Confirm transfer' }));

    await waitFor(() => expect(transferBed).toHaveBeenCalledWith(admission.id, {
      bedId: targetBed.id,
      reason: 'Move for clinical observation',
      paymentChoice: 'PAY_LATER',
    }, 'HOSPITAL_ADMIN'));
    expect(onSubmit).toHaveBeenCalledWith({ id: 'assignment-next', bedId: targetBed.id, status: 'ACTIVE' });
  });

  it('collects the existing outstanding IPD bill balance when Pay Now is selected', async () => {
    renderTransfer({ sessionRole: 'RECEPTIONIST' });
    await chooseDestination();
    fireEvent.click(screen.getByLabelText('Pay Now'));

    expect(await screen.findByText('Outstanding IPD balance: 750.00 INR')).toBeInTheDocument();
    await screen.findByRole('option', { name: 'Cash' });
    expect(screen.queryByRole('option', { name: 'Cashless' })).not.toBeInTheDocument();
    fireEvent.change(await screen.findByLabelText('Payment method'), {
      target: { value: 'method-1' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    await waitFor(() => {
      expect(recordPatientPayment).toHaveBeenCalledWith(
        'ipd-bill-1',
        {
          paymentMethodId: 'method-1',
          amount: 750,
          currencyCode: 'INR',
          referenceNumber: null,
        },
        expect.any(String),
      );
    });
    expect(await screen.findByText(/Payment: SUCCESS\. Payment successful/)).toBeInTheDocument();
    expect(screen.getByText(/Receipt: RCT-001/)).toBeInTheDocument();
  });

  it('collects a partial amount only from issued IPD bills and shows the remaining balance', async () => {
    const issuedBills = [
      { id: 'bill-1', status: 'ISSUED', outstanding_amount: 500, currency_code: 'INR' },
      { id: 'bill-draft', status: 'DRAFT', outstanding_amount: 900, currency_code: 'INR' },
      { id: 'bill-2', status: 'ISSUED', outstanding_amount: 250, currency_code: 'INR' },
    ];
    fetchAdmissionBillingReconciliation
      .mockResolvedValueOnce({ bills: issuedBills })
      .mockResolvedValueOnce({ bills: issuedBills })
      .mockResolvedValueOnce({
        bills: [{ id: 'bill-2', status: 'ISSUED', outstanding_amount: 150 }],
        currencyCode: 'INR',
      });
    renderTransfer();
    await chooseDestination();
    fireEvent.click(screen.getByLabelText('Pay Now'));
    expect(await screen.findByText('Outstanding IPD balance: 750.00 INR')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Amount to collect'), {
      target: { value: '600' },
    });
    fireEvent.change(screen.getByLabelText('Payment method'), {
      target: { value: 'method-1' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    await waitFor(() => expect(recordPatientPayment).toHaveBeenCalledTimes(2));
    expect(recordPatientPayment.mock.calls.map(([billId, payload]) => [billId, payload.amount]))
      .toEqual([['bill-1', 500], ['bill-2', 100]]);
    const outcome = await screen.findByText(/Payment: SUCCESS\./);
    expect(outcome).toHaveTextContent(/remaining posted balance 150\.00 INR/i);
    expect(fetchPatientReceiptByPayment).toHaveBeenCalledTimes(2);
  });

  it('reports partial collection when a later bill payment remains pending', async () => {
    const issuedBills = [
      { id: 'bill-1', status: 'ISSUED', outstanding_amount: 500, currency_code: 'INR' },
      { id: 'bill-2', status: 'ISSUED', outstanding_amount: 250, currency_code: 'INR' },
    ];
    fetchAdmissionBillingReconciliation
      .mockResolvedValueOnce({ bills: issuedBills, currencyCode: 'INR' })
      .mockResolvedValueOnce({ bills: issuedBills, currencyCode: 'INR' })
      .mockResolvedValueOnce({
        bills: [{ id: 'bill-2', status: 'ISSUED', outstanding_amount: 250 }],
        currencyCode: 'INR',
      });
    recordPatientPayment
      .mockResolvedValueOnce({ id: 'payment-1', status: 'SUCCESS' })
      .mockResolvedValueOnce({ id: 'payment-2', status: 'PENDING' });
    renderTransfer();
    await chooseDestination();
    fireEvent.click(screen.getByLabelText('Pay Now'));
    await screen.findByText('Outstanding IPD balance: 750.00 INR');
    fireEvent.change(screen.getByLabelText('Payment method'), {
      target: { value: 'method-1' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    expect(await screen.findByText(/Payment: PARTIAL\./)).toBeInTheDocument();
    expect(screen.getByText(/Collected 500\.00 INR\. Remaining posted balance 250\.00 INR/))
      .toBeInTheDocument();
    expect(screen.getByText(/Receipt: RCT-001/)).toBeInTheDocument();
  });

  it('completes the bed transfer when Pay Now payment collection fails', async () => {
    recordPatientPayment.mockRejectedValue(new Error('Payment service unavailable.'));
    renderTransfer();
    await chooseDestination();
    fireEvent.click(screen.getByLabelText('Pay Now'));
    await screen.findByText('Outstanding IPD balance: 750.00 INR');
    await screen.findByRole('option', { name: 'Cash' });
    fireEvent.change(screen.getByLabelText('Payment method'), {
      target: { value: 'method-1' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    expect(await screen.findByText('Bed transfer completed.')).toBeInTheDocument();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Payment: UNVERIFIED. Payment result could not be confirmed: Payment service unavailable.'
    );
    expect(transferBed).toHaveBeenCalledTimes(1);
  });

  it.each(['PENDING', 'CANCELLED', 'FAILED'])(
    'reports a %s payment without changing the successful transfer',
    async (status) => {
      recordPatientPayment.mockResolvedValue({ id: 'payment-1', status });
      renderTransfer();
      await chooseDestination();
      fireEvent.click(screen.getByLabelText('Pay Now'));
      await screen.findByText('Outstanding IPD balance: 750.00 INR');
      fireEvent.change(screen.getByLabelText('Payment method'), {
        target: { value: 'method-1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
      fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

      expect(await screen.findByText((_, element) =>
        element?.classList.contains('ipd-transfer-payment-outcome')
          && element.textContent.includes(`Payment: ${status}. Payment status is ${status}; this portion has no successful receipt.`)
      ))
        .toBeInTheDocument();
      expect(transferBed).toHaveBeenCalledTimes(1);
      expect(fetchPatientReceiptByPayment).not.toHaveBeenCalled();
    }
  );

  it('does not make a payment request when Pay Later is selected', async () => {
    renderTransfer();
    await chooseDestination();
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    await screen.findByText('Bed transfer completed.');
    expect(recordPatientPayment).not.toHaveBeenCalled();
    expect(fetchAdmissionBillingReconciliation).not.toHaveBeenCalled();
    expect(transferBed).toHaveBeenCalledWith(admission.id, {
      bedId: targetBed.id,
      reason: 'Clinical requirement',
      paymentChoice: 'PAY_LATER',
    }, undefined);
  });

  it('requires an explicit payment choice before reviewing the transfer', async () => {
    renderTransfer();
    fireEvent.change(await screen.findByLabelText('Ward'), {
      target: { value: targetBed.wardId },
    });
    fireEvent.change(screen.getByLabelText('Room'), {
      target: { value: targetBed.roomId },
    });
    fireEvent.change(screen.getByLabelText('Bed'), {
      target: { value: targetBed.id },
    });
    fireEvent.change(screen.getByLabelText('Transfer reason'), {
      target: { value: 'Clinical requirement' },
    });
    await screen.findByText(/2400 INR \/ day/);

    expect(screen.getByRole('button', { name: 'Review transfer' })).toBeDisabled();
    expect(screen.getByText('Choose Pay Now or Pay Later to review the transfer.')).toBeInTheDocument();
    expect(transferBed).not.toHaveBeenCalled();
  });

  it('shows current and selected transfer beds in separate placement cards', async () => {
    renderTransfer();

    expect(await screen.findByRole('region', { name: 'Current bed' }))
      .toHaveTextContent('North Ward · Room 101 · Bed 101-A');
    expect(screen.getByRole('region', { name: 'Current bed' }))
      .toHaveTextContent('Price: 1800 INR / day');
    const transferCard = screen.getByRole('region', { name: 'Transfer bed' });
    expect(transferCard).toHaveTextContent('Choose an available bed to see its placement');
    expect(transferCard).not.toContainElement(screen.getByLabelText('Bed'));

    fireEvent.change(screen.getByLabelText('Ward'), {
      target: { value: targetBed.wardId },
    });
    fireEvent.change(screen.getByLabelText('Room'), {
      target: { value: targetBed.roomId },
    });
    fireEvent.change(screen.getByLabelText('Bed'), {
      target: { value: targetBed.id },
    });

    await waitFor(() => {
      expect(transferCard).toHaveTextContent('South Ward · Room 202 · Bed 202-A');
      expect(transferCard).toHaveTextContent('2400 INR / day');
    });
  });

  it('shows the effective current bed price when an older assignment has no rate snapshot', async () => {
    fetchActiveBedAssignment.mockResolvedValue({ ...assignment, ipdDailyTariff: null });
    renderTransfer();

    expect(await screen.findByText(
      /2400 INR \/ day \(current rate; assignment snapshot unavailable\)/
    )).toBeInTheDocument();
    expect(fetchEffectiveBedPricing).toHaveBeenCalledWith(currentBed.id, undefined);
  });

  it('filters available beds through ward and room selections', async () => {
    const anotherRoomBed = {
      ...targetBed,
      id: 'bed-target-2',
      roomId: 'room-3',
      roomNumber: '203',
      bedNumber: '203-A',
    };
    const otherWardBed = {
      ...targetBed,
      id: 'bed-east',
      wardId: 'ward-3',
      wardName: 'East Ward',
      roomId: 'room-4',
      roomNumber: '404',
      bedNumber: '404-A',
    };
    const occupiedBed = { ...targetBed, id: 'bed-occupied', bedNumber: '202-B', status: 'OCCUPIED' };
    fetchAvailableBeds.mockResolvedValue([targetBed, anotherRoomBed, otherWardBed, occupiedBed]);
    renderTransfer();

    const ward = await screen.findByLabelText('Ward');
    expect([...ward.options].map((option) => option.textContent.trim()))
      .toEqual(['Select ward', 'East Ward', 'South Ward']);
    const room = screen.getByLabelText('Room');
    const bed = screen.getByLabelText('Bed');
    expect(room).toBeDisabled();
    expect(bed).toBeDisabled();

    fireEvent.change(ward, { target: { value: targetBed.wardId } });
    expect([...room.options].map((option) => option.textContent.trim()))
      .toEqual(['Select room', 'Room 202', 'Room 203']);
    fireEvent.change(room, { target: { value: targetBed.roomId } });
    expect([...bed.options].map((option) => option.textContent.trim()))
      .toEqual(['Select bed', 'Bed 202-A']);
    fireEvent.change(bed, { target: { value: targetBed.id } });
    expect(screen.getByRole('region', { name: 'Transfer bed' }))
      .toHaveTextContent('South Ward · Room 202 · Bed 202-A');

    fireEvent.change(ward, { target: { value: otherWardBed.wardId } });
    expect(room).toHaveValue('');
    expect(bed).toHaveValue('');
    expect(bed).toBeDisabled();
  });

  it('lets the header transfer workflow select an active admission', async () => {
    fetchAdmissions.mockResolvedValue([admission]);
    renderTransfer({ admission: null, patient: null });

    fireEvent.change(screen.getByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha Verma.*UH-001/ }));

    expect(await screen.findByLabelText('Active admission (Auto-filled)')).toHaveValue('ADM-001');
    expect(await screen.findByText(/North Ward · Room 101 · Bed 101-A/)).toBeTruthy();
    expect(fetchActiveBedAssignment).toHaveBeenCalledWith(admission.id, undefined);
    expect(screen.getByLabelText('Ward')).toBeEnabled();
    expect(screen.getByLabelText('Room')).toBeDisabled();
    expect(screen.getByLabelText('Bed')).toBeDisabled();
    expect(screen.getByLabelText('Transfer reason')).toBeEnabled();
  });

  it('does not offer the current bed as a destination', async () => {
    fetchAvailableBeds.mockResolvedValue([{
      ...targetBed,
      id: currentBed.id,
      bedNumber: currentBed.bedNumber,
    }, targetBed]);
    renderTransfer();

    const select = await screen.findByLabelText('Bed');
    expect([...select.options].some((option) => option.value === currentBed.id)).toBe(false);
  });

  it('retries active assignment and available-bed loading', async () => {
    fetchActiveBedAssignment
      .mockRejectedValueOnce(new Error('Assignment service unavailable.'))
      .mockResolvedValueOnce(assignment);
    renderTransfer();

    expect(await screen.findByRole('alert')).toHaveTextContent('Assignment service unavailable.');
    fireEvent.click(screen.getByRole('button', { name: 'Retry transfer options' }));

    expect(await screen.findByLabelText('Ward')).toBeInTheDocument();
    expect(fetchActiveBedAssignment).toHaveBeenCalledTimes(2);
  });

  it('requires a transfer reason before review', async () => {
    renderTransfer();
    fireEvent.change(await screen.findByLabelText('Ward'), {
      target: { value: targetBed.wardId },
    });
    fireEvent.change(screen.getByLabelText('Room'), {
      target: { value: targetBed.roomId },
    });
    fireEvent.change(screen.getByLabelText('Bed'), {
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
    fireEvent.change(await screen.findByLabelText('Ward'), {
      target: { value: targetBed.wardId },
    });
    fireEvent.change(screen.getByLabelText('Room'), {
      target: { value: targetBed.roomId },
    });
    fireEvent.change(screen.getByLabelText('Bed'), {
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

  it('shows an empty transfer-history state and clarifies interval-based billing', async () => {
    renderTransfer();

    expect(await screen.findByText('No bed transfers recorded for this admission.')).toBeInTheDocument();
    await chooseDestination();
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    expect(screen.getByText(/continuous admission clock does not restart/i)).toBeInTheDocument();
    expect(screen.getByText(/actual occupancy interval\. The total may change/i)).toBeInTheDocument();
    expect(screen.queryByText(/continuous bill will remain unchanged/i)).not.toBeInTheDocument();
  });

  it('loads transfer history with readable placement, time, reason, and performer', async () => {
    fetchBedTransferHistory.mockResolvedValue([{
      oldBed: { id: 'bed-current', wardName: 'North Ward', roomNumber: '101', bedNumber: '101-A' },
      newBed: { id: 'bed-target', wardName: 'South Ward', roomNumber: '202', bedNumber: '202-A' },
      transferredAt: '2026-12-20T08:00:00Z',
      reason: 'Clinical requirement',
      performedByUserId: 'user-1',
      performedByName: 'Asha Verma',
    }]);
    renderTransfer();

    expect(await screen.findAllByText('North Ward · Room 101 · Bed 101-A')).toHaveLength(2);
    expect(screen.getAllByText('South Ward · Room 202 · Bed 202-A')).toHaveLength(1);
    expect(screen.getByText('Clinical requirement')).toBeInTheDocument();
    expect(screen.getByText(/Asha Verma \(user-1\)/)).toBeInTheDocument();
  });

  it('surfaces transfer-history errors and retries the request', async () => {
    fetchBedTransferHistory
      .mockRejectedValueOnce(new Error('History service unavailable.'))
      .mockResolvedValueOnce([]);
    renderTransfer();

    expect(await screen.findByRole('alert')).toHaveTextContent('History service unavailable.');
    fireEvent.click(screen.getByRole('button', { name: 'Retry history' }));

    expect(await screen.findByText('No bed transfers recorded for this admission.')).toBeInTheDocument();
    expect(fetchBedTransferHistory).toHaveBeenCalledTimes(2);
  });

  it('refreshes transfer history after a successful transfer', async () => {
    const history = [{
      oldBed: { id: 'bed-current', wardName: 'North Ward', roomNumber: '101', bedNumber: '101-A' },
      newBed: { id: 'bed-target', wardName: 'South Ward', roomNumber: '202', bedNumber: '202-A' },
      transferredAt: '2026-12-20T08:00:00Z',
      reason: 'Move for observation',
      performedByUserId: 'user-1',
      performedByName: 'Asha Verma',
    }];
    fetchBedTransferHistory
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce(history);
    const transferForm = renderTransfer();
    await chooseDestination('Move for observation');
    fireEvent.click(screen.getByRole('button', { name: 'Review transfer' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm transfer' }));

    expect(await screen.findByText('Bed transfer completed.')).toBeInTheDocument();
    expect(await screen.findByText('Move for observation')).toBeInTheDocument();
    expect(fetchBedTransferHistory).toHaveBeenCalledTimes(2);

    transferForm.unmount();
    fetchBedTransferHistory.mockResolvedValue(history);
    renderTransfer();

    expect(await screen.findAllByText(/North Ward · Room 101 · Bed 101-A/)).toHaveLength(2);
    expect(await screen.findAllByText(/South Ward · Room 202 · Bed 202-A/)).toHaveLength(1);
    expect(screen.getByText('Move for observation')).toBeInTheDocument();
    expect(screen.getByText(/Asha Verma \(user-1\)/)).toBeInTheDocument();
    expect(document.querySelector('.ipd-transfer-history-list time'))
      .toHaveAttribute('dateTime', history[0].transferredAt);
    expect(fetchBedTransferHistory).toHaveBeenCalledTimes(3);
  });
});
