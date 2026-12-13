import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { BillingPayments } from './BillingPayments';
import { fetchPatientDirectory } from '../../patients/services/patientApi';
import { hasSessionPermission } from '../../../../../services/sessionManager';
import { fetchRefundMethods, requestPatientRefund } from '../../appointments/services/appointmentApi';
import {
  fetchPatientBills,
  fetchBillingRecords,
  fetchPatientRefunds,
  fetchPaymentMethods,
  fetchPatientPayments,
} from '../services/billingApi';

vi.mock('../../patients/services/patientApi', () => ({
  fetchPatientDirectory: vi.fn(),
}));

vi.mock('../../../../../services/sessionManager', () => ({
  hasSessionPermission: vi.fn(() => true),
}));

vi.mock('../../appointments/services/appointmentApi', () => ({
  fetchRefundMethods: vi.fn(),
  requestPatientRefund: vi.fn(),
}));

vi.mock('../services/billingApi', () => ({
  fetchBillingRecords: vi.fn(),
  fetchPatientBills: vi.fn(),
  fetchPatientPayments: vi.fn(),
  fetchPatientRefunds: vi.fn(),
  fetchPaymentMethods: vi.fn(),
  recordPatientPayment: vi.fn(),
}));

describe('BillingPayments', () => {
  afterEach(cleanup);

  beforeEach(() => {
    vi.clearAllMocks();
    hasSessionPermission.mockReturnValue(true);
  });

  it('shows the patient list and opens the payment dialog from Pay Now', async () => {
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-1', firstName: 'Demo', lastName: 'Patient', uhid: 'UHID000008' }],
      totalPages: 1,
    });
    fetchBillingRecords.mockResolvedValue([
      {
        id: 'bill-1',
        patientId: 'patient-1',
        billNumber: 'BILL-001',
        status: 'ISSUED',
        grandTotal: 1250,
        paidAmount: 500,
        outstandingAmount: 750,
      },
      {
        id: 'bill-2',
        patientId: 'patient-1',
        billNumber: 'BILL-002',
        status: 'ISSUED',
        grandTotal: 750,
        paidAmount: 0,
        outstandingAmount: 750,
      },
    ]);
    fetchPatientBills.mockResolvedValue([
      {
        id: 'bill-1',
        patientId: 'patient-1',
        billNumber: 'BILL-001',
        status: 'ISSUED',
        grandTotal: 1250,
        paidAmount: 500,
        outstandingAmount: 750,
      },
    ]);

    render(<BillingPayments />);

    expect(screen.queryByText('Find patient')).toBeNull();
    const patientRow = await screen.findByRole('row', { name: /Demo Patient/ });
    expect(screen.queryByText('Select a patient to view billing records.')).toBeNull();
    const cells = within(patientRow).getAllByRole('cell');
    expect(cells[0].textContent).toBe('UHID000008');
    expect(cells[1].textContent).toBe('Demo Patient');
    expect(cells[2].textContent).toBe('2');
    expect(cells[3].textContent).toContain('2,000');
    expect(cells[4].textContent).toContain('500');
    expect(cells[5].textContent).toContain('1,500');
    expect(cells[6].textContent).toContain('PARTIAL');

    fireEvent.click(within(patientRow).getByRole('button', { name: 'Pay Now for Demo Patient' }));
    const dialog = await screen.findByRole('dialog', { name: 'Record payment' });
    await waitFor(() => expect(fetchPatientBills).toHaveBeenCalledWith('patient-1'));
    expect(within(dialog).getByLabelText('Outstanding bill').value).toBe('bill-1');
    expect(screen.queryByText('Add patient charge')).toBeNull();
    expect(screen.queryByText('Recorded charges (0)')).toBeNull();
    expect(screen.queryByText('Unbilled charges')).toBeNull();
  });

  it('lets the receptionist select a completed payment and submit only a refund request', async () => {
    const bill = {
      id: 'bill-1',
      patientId: 'patient-1',
      billNumber: 'BILL-001',
      status: 'ISSUED',
      grandTotal: 1250,
      paidAmount: 1250,
      outstandingAmount: 0,
    };
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-1', firstName: 'Demo', lastName: 'Patient', uhid: 'UHID000008' }],
      totalPages: 1,
    });
    fetchBillingRecords.mockResolvedValue([bill]);
    fetchPatientBills.mockResolvedValue([bill]);
    fetchPatientPayments.mockResolvedValue([
      { id: 'payment-1', patientBillId: 'bill-1', amount: '1250.00', status: 'SUCCESS' },
    ]);
    fetchPatientRefunds.mockResolvedValue([
      { id: 'refund-1', patientPaymentId: 'payment-1', amount: '250.00', status: 'PROCESSED' },
    ]);
    fetchRefundMethods.mockResolvedValue([{ id: 'refund-method-1', name: 'Original method', status: 'ACTIVE' }]);
    requestPatientRefund.mockResolvedValue({ id: 'refund-request-1' });

    render(<BillingPayments />);

    const patientRow = await screen.findByRole('row', { name: /Demo Patient/ });
    fireEvent.click(within(patientRow).getByRole('button', { name: 'Refund for Demo Patient' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Select payment' }));

    expect(requestPatientRefund).not.toHaveBeenCalled();
    expect(screen.getByLabelText('Refund amount').value).toBe('1000');
    fireEvent.change(screen.getByLabelText('Refund method'), { target: { value: 'refund-method-1' } });
    fireEvent.change(screen.getByLabelText('Refund reason'), { target: { value: 'Duplicate charge' } });
    const refundForm = screen.getByRole('button', { name: 'Submit refund request' }).closest('form');
    fireEvent.change(screen.getByLabelText('Refund amount'), { target: { value: '1000.0001' } });
    fireEvent.submit(refundForm);
    expect(requestPatientRefund).not.toHaveBeenCalled();
    fireEvent.change(screen.getByLabelText('Refund amount'), { target: { value: '1000' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit refund request' }));

    await waitFor(() => expect(requestPatientRefund).toHaveBeenCalledWith({
      patientPaymentId: 'payment-1',
      refundMethodId: 'refund-method-1',
      amount: '1000',
      reason: 'Duplicate charge',
    }, expect.any(String)));
  });

  it('keeps Refund visible but disabled without the required permissions', async () => {
    hasSessionPermission.mockReturnValue(false);
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-1', firstName: 'Demo', lastName: 'Patient', uhid: 'UHID000008' }],
      totalPages: 1,
    });
    fetchBillingRecords.mockResolvedValue([
      { id: 'bill-1', patientId: 'patient-1', grandTotal: 100, paidAmount: 0, outstandingAmount: 100 },
    ]);

    render(<BillingPayments />);

    const patientRow = await screen.findByRole('row', { name: /Demo Patient/ });
    const refundButton = within(patientRow).getByRole('button', { name: 'Refund for Demo Patient' });
    expect(refundButton.disabled).toBe(true);
    expect(refundButton.title).toContain('permissions are required');
  });
});
