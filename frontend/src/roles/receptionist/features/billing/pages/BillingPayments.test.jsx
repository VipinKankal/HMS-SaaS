import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { BillingPayments } from './BillingPayments';
import { fetchPatientDirectory } from '../../patients/services/patientApi';
import { hasSessionPermission } from '../../../../../services/sessionManager';
import { fetchRefundMethods, executeDirectPatientRefund } from '../../appointments/services/appointmentApi';
import {
  fetchPatientBills,
  fetchBillingRecords,
  fetchPatientRefunds,
  fetchPaymentMethods,
  fetchPatientPayments,
  recordPatientPayment,
} from '../services/billingApi';

vi.mock('../../patients/services/patientApi', () => ({
  fetchPatientDirectory: vi.fn(),
}));

vi.mock('../../../../../services/sessionManager', () => ({
  hasSessionPermission: vi.fn(() => true),
}));

vi.mock('../../appointments/services/appointmentApi', () => ({
  fetchRefundMethods: vi.fn(),
  executeDirectPatientRefund: vi.fn(),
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
    fetchPatientPayments.mockResolvedValue([]);
    fetchPatientRefunds.mockResolvedValue([]);
  });

  it('shows built-in billing groups and compact payment controls in the header', async () => {
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({ content: [], totalPages: 1 });
    fetchBillingRecords.mockResolvedValue([]);

    render(<BillingPayments />);

    expect(await screen.findByText('New admission')).toBeInTheDocument();
    for (const group of [
      'New admission',
      'Discharge',
      'Transfer',
      'Lab services',
      'Radiology services',
    ]) {
      expect(screen.getByText(group)).toBeInTheDocument();
    }
    expect(screen.queryByRole('button', { name: 'Add group' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Collect payment' })).toHaveClass(
      'billing-group-pill'
    );
    const invoiceSection = screen.getByRole('region', { name: 'Patient invoices' });
    expect(within(invoiceSection).getByRole('button', { name: 'Export' })).toHaveClass(
      'billing-export-button'
    );
  });

  it('shows invoice rows and opens the payment dialog from an outstanding invoice', async () => {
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
    const patientRow = await screen.findByRole('row', { name: /BILL-001.*Demo Patient/ });
    expect(screen.queryByText('Select a patient to view billing records.')).toBeNull();
    const cells = within(patientRow).getAllByRole('cell');
    expect(cells[0].textContent).toBe('BILL-001');
    expect(cells[1].textContent).toContain('Demo Patient');
    expect(cells[4].textContent).toContain('1,250');
    expect(cells[5].textContent).toContain('750');
    expect(cells[6].textContent).toContain('Partial');

    fireEvent.click(within(patientRow).getByRole('button', { name: 'Pay Now for Demo Patient' }));
    const dialog = await screen.findByRole('dialog', { name: 'Record payment' });
    await waitFor(() => expect(fetchPatientBills).toHaveBeenCalledWith('patient-1'));
    expect(within(dialog).getByLabelText('Outstanding bill').value).toBe('bill-1');
    expect(screen.queryByText('Add patient charge')).toBeNull();
    expect(screen.queryByText('Recorded charges (0)')).toBeNull();
    expect(screen.queryByText('Unbilled charges')).toBeNull();
  });

  it('shows ten patient invoices per page and navigates to the remaining invoices', async () => {
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({ content: [], totalPages: 1 });
    fetchBillingRecords.mockResolvedValue(
      Array.from({ length: 12 }, (_, index) => ({
        id: `bill-${index + 1}`,
        patientId: `patient-${index + 1}`,
        billNumber: `BILL-${String(index + 1).padStart(3, '0')}`,
        patientName: `Patient ${index + 1}`,
        status: 'ISSUED',
        grandTotal: 100,
        paidAmount: 0,
        outstandingAmount: 100,
      }))
    );

    render(<BillingPayments />);

    await screen.findByRole('row', { name: /BILL-001.*Patient 1/ });
    expect(screen.getAllByRole('row')).toHaveLength(11);
    expect(screen.queryByRole('row', { name: /BILL-011.*Patient 11/ })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Go to page 2' }));

    expect(await screen.findByRole('row', { name: /BILL-011.*Patient 11/ })).toBeInTheDocument();
    expect(screen.queryByRole('row', { name: /BILL-001.*Patient 1/ })).not.toBeInTheDocument();
    expect(screen.getByText('Showing 11–12 of 12 invoices')).toBeInTheDocument();
  });

  it('rejects a payment amount above the invoice balance', async () => {
    fetchPaymentMethods.mockResolvedValue([{ id: 'method-1', name: 'UPI' }]);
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
    ]);
    fetchPatientBills.mockResolvedValue([
      {
        id: 'bill-1',
        patientId: 'patient-1',
        billNumber: 'BILL-001',
        grandTotal: 1250,
        paidAmount: 500,
        outstandingAmount: 750,
      },
    ]);

    render(<BillingPayments />);
    const invoiceRow = await screen.findByRole('row', { name: /BILL-001.*Demo Patient/ });
    fireEvent.click(within(invoiceRow).getByRole('button', { name: 'Pay Now for Demo Patient' }));
    await screen.findByRole('dialog', { name: 'Record payment' });
    fireEvent.change(screen.getByLabelText('Payment method'), { target: { value: 'method-1' } });
    fireEvent.change(screen.getByLabelText(/Amount to collect/), { target: { value: '751' } });
    fireEvent.submit(screen.getByRole('button', { name: /Record/ }).closest('form'));

    expect(recordPatientPayment).not.toHaveBeenCalled();
    expect(await screen.findByRole('alert')).toHaveTextContent('cannot exceed the outstanding balance');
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
    executeDirectPatientRefund.mockResolvedValue({
      id: 'refund-request-1',
      status: 'PROCESSED',
      processedByName: 'Demo Receptionist',
    });

    render(<BillingPayments />);

    const patientRow = await screen.findByRole('row', { name: /Demo Patient/ });
    fireEvent.click(within(patientRow).getByRole('button', { name: 'Refund for Demo Patient' }));
    await screen.findByLabelText('Refund amount');

    expect(executeDirectPatientRefund).not.toHaveBeenCalled();
    expect(screen.getByLabelText('Refund amount').value).toBe('1000');
    fireEvent.change(screen.getByLabelText('Refund method'), { target: { value: 'refund-method-1' } });
    fireEvent.change(screen.getByLabelText('Refund reason'), { target: { value: 'Duplicate charge' } });
    const refundForm = screen.getByRole('button', { name: 'Submit refund' }).closest('form');
    fireEvent.change(screen.getByLabelText('Refund amount'), { target: { value: '1000.0001' } });
    fireEvent.submit(refundForm);
    expect(executeDirectPatientRefund).not.toHaveBeenCalled();
    fireEvent.change(screen.getByLabelText('Refund amount'), { target: { value: '1000' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit refund' }));

    await waitFor(() => expect(executeDirectPatientRefund).toHaveBeenCalledWith({
      patientPaymentId: 'payment-1',
      refundMethodId: 'refund-method-1',
      amount: '1000',
      reason: 'Duplicate charge',
      executionMethod: 'BANK_TRANSFER',
      executionReference: null,
      executionNotes: null,
    }, expect.any(String)));
  });

  it('shows billing metrics and recent payment and refund activity', async () => {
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
        grandTotal: 1250,
        paidAmount: 500,
        outstandingAmount: 750,
      },
    ]);
    fetchPatientPayments.mockResolvedValue([
      {
        id: 'payment-1',
        patientId: 'patient-1',
        patientBillId: 'bill-1',
        paymentMethodId: 'method-1',
        amount: 500,
        status: 'COMPLETED',
        paidAt: new Date().toISOString(),
      },
    ]);
    fetchPatientRefunds.mockResolvedValue([
      {
        id: 'refund-1',
        patientPaymentId: 'payment-1',
        amount: 50,
        status: 'PROCESSED',
        processedByName: 'Demo Receptionist',
        createdAt: new Date().toISOString(),
      },
    ]);

    render(<BillingPayments />);

    expect(await screen.findByRole('row', { name: /BILL-001.*Demo Patient/ })).toBeInTheDocument();
    expect(screen.getByText('Total collected').parentElement.parentElement).toHaveTextContent('500');
    expect(screen.getByText('Payments today').parentElement.parentElement).toHaveTextContent('1');
    expect(screen.getByText('Recent payments').closest('article')).toHaveTextContent('Demo Patient');
    expect(screen.getAllByText('Refunds completed')[0].closest('.billing-metric-card')).toHaveTextContent('1');
  });

  it('keeps Refund visible but disabled without the required permissions', async () => {
    hasSessionPermission.mockImplementation((role, permission) =>
      role === 'RECEPTIONIST' && permission !== 'PATIENT_REFUND_EXECUTE'
    );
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
    expect(refundButton.title).toContain('Refund execution and refund view permissions are required');
  });
});
