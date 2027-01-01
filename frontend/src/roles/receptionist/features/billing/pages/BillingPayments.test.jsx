import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { BillingPayments } from './BillingPayments';
import { fetchPatientDirectory } from '../../patients/services/patientApi';
import { hasSessionPermission } from '../../../../../services/sessionManager';
import {
  fetchRefundMethods,
  fetchPatientReceiptPdf,
  executeDirectPatientRefund,
  fetchPatientReceiptForPayment,
} from '../../appointments/services/appointmentApi';
import {
  fetchAllAdmissions,
  fetchBedTransferHistory,
  fetchAdmissionBedStayRates,
  fetchAdmissionBillingLedger,
  fetchAdmissionBillingPreview,
} from '../../ipd/services/ipdApi';
import {
  fetchPatientBills,
  fetchBillingRecords,
  fetchPatientCharges,
  fetchPatientRefunds,
  fetchPaymentMethods,
  fetchPatientPayments,
  recordPatientPayment,
  postAdmissionAccruedCharges,
  fetchPatientFinancialSummary,
  fetchPatientReceiptByPayment,
} from '../services/billingApi';

vi.mock('../../patients/services/patientApi', () => ({
  fetchPatientDirectory: vi.fn(),
}));

vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: vi.fn(() => ({ apiFetch: vi.fn() })),
  hasSessionPermission: vi.fn(() => true),
}));

vi.mock('../components/BookLaboratoryServiceModal', () => ({
  default: ({ open, onBooked }) =>
    open ? (
      <button type="button" onClick={() => onBooked({ patient: { id: 'patient-1' } })}>
        Simulate completed service booking
      </button>
    ) : null,
}));

vi.mock('../components/BookRadiologyServiceModal', () => ({
  default: ({ open }) => (open ? <div>Radiology booking modal</div> : null),
}));

vi.mock('../../appointments/services/appointmentApi', () => ({
  fetchRefundMethods: vi.fn(),
  executeDirectPatientRefund: vi.fn(),
  fetchPatientReceiptForPayment: vi.fn(),
  fetchPatientReceiptPdf: vi.fn(),
}));

vi.mock('../services/billingApi', () => ({
  fetchBillingRecords: vi.fn(),
  fetchPatientCharges: vi.fn(),
  fetchPatientBills: vi.fn(),
  fetchPatientFinancialSummary: vi.fn(),
  fetchPatientPayments: vi.fn(),
  fetchPatientReceiptByPayment: vi.fn(),
  fetchPatientRefunds: vi.fn(),
  fetchPaymentMethods: vi.fn(),
  recordPatientPayment: vi.fn(),
  postAdmissionAccruedCharges: vi.fn(),
}));

vi.mock('../../ipd/services/ipdApi', () => ({
  fetchAllAdmissions: vi.fn(),
  fetchAdmissionBillingLedger: vi.fn(),
  fetchAdmissionBillingPreview: vi.fn(),
  fetchBedTransferHistory: vi.fn(),
  fetchAdmissionBedStayRates: vi.fn(),
}));

describe('BillingPayments', () => {
  function configureIpdInvoice({
    outstandingAmount = 1000,
    grandTotal = 1000,
    paidAmount = 0,
    ledger = {},
    preview = {},
  } = {}) {
    const bill = {
      id: 'bill-ipd',
      patientId: 'patient-1',
      billNumber: 'BILL-IPD',
      status: 'ISSUED',
      department: 'IPD',
      grandTotal,
      paidAmount,
      outstandingAmount,
      items: [
        {
          patientChargeId: 'ipd-charge',
          serviceNameSnapshot: 'IPD Admission & Bed',
        },
      ],
    };
    fetchPaymentMethods.mockResolvedValue([{ id: 'method-1', name: 'Cash' }]);
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-1', firstName: 'Demo', lastName: 'Patient', uhid: 'UHID000008' }],
      totalPages: 1,
    });
    fetchBillingRecords.mockResolvedValue([bill]);
    fetchPatientBills.mockResolvedValue([bill]);
    fetchPatientFinancialSummary.mockResolvedValue({
      patientId: 'patient-1',
      totalBill: grandTotal,
      totalPaid: paidAmount,
      outstandingDue: outstandingAmount,
      refund: 0,
      advanceReceived: 0,
      unappliedAdvance: 0,
      departments: [
        {
          department: 'IPD',
          billedAmount: grandTotal,
          paidAmount,
          outstandingAmount,
          refundAmount: 0,
        },
      ],
      invoices: [
        {
          invoiceId: bill.id,
          billNumber: bill.billNumber,
          department: 'IPD',
          status: bill.status,
          billedAmount: grandTotal,
          paidAmount,
          outstandingAmount,
          refundAmount: 0,
        },
      ],
      reconciliationDiscrepancies: [],
    });
    fetchPatientCharges.mockResolvedValue([{ id: 'ipd-charge', admissionId: 'admission-1' }]);
    fetchAdmissionBillingLedger.mockResolvedValue({
      items: [],
      payments: [],
      refunds: [],
      unappliedDeposit: 0,
      ...ledger,
    });
    fetchAdmissionBillingPreview.mockResolvedValue({
      postedIpdCharges: grandTotal,
      estimatedUnpostedOccupancyCharges: 0,
      ...preview,
    });
    postAdmissionAccruedCharges.mockResolvedValue({
      billId: bill.id,
      bill,
      currentAccruedOccupancyCharges: preview.postedIpdCharges ?? grandTotal,
      newlyPostedOccupancyCharges: 0,
    });
    return bill;
  }

  async function openIpdPaymentDialog() {
    render(<BillingPayments />);
    const invoiceRow = await screen.findByRole('row', { name: /BILL-IPD.*Demo Patient/ });
    fireEvent.click(within(invoiceRow).getByRole('button', { name: 'Pay Now for Demo Patient' }));
    const dialog = await screen.findByRole('dialog', { name: 'Record payment' });
    await within(dialog).findByText('IPD billing breakdown');
    return dialog;
  }

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  beforeEach(() => {
    vi.clearAllMocks();
    hasSessionPermission.mockReturnValue(true);
    fetchPatientCharges.mockResolvedValue([]);
    fetchPatientFinancialSummary.mockResolvedValue({
      patientId: 'patient-1',
      totalBill: 0,
      totalPaid: 0,
      outstandingDue: 0,
      refund: 0,
      advanceReceived: 0,
      unappliedAdvance: 0,
      departments: [],
      invoices: [],
      reconciliationDiscrepancies: [],
    });
    fetchPatientPayments.mockResolvedValue([]);
    fetchPatientRefunds.mockResolvedValue([]);
    fetchAllAdmissions.mockResolvedValue({ content: [] });
    fetchBedTransferHistory.mockResolvedValue([]);
    fetchAdmissionBedStayRates.mockResolvedValue({});
    fetchAdmissionBillingLedger.mockResolvedValue({
      items: [],
      payments: [],
      refunds: [],
      unappliedDeposit: 0,
    });
    fetchAdmissionBillingPreview.mockResolvedValue({});
    postAdmissionAccruedCharges.mockResolvedValue({});
  });

  it('shows service booking controls without admission, discharge, or transfer actions', async () => {
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({ content: [], totalPages: 1 });
    fetchBillingRecords.mockResolvedValue([]);

    render(<BillingPayments />);

    expect(await screen.findByText('Lab services')).toBeInTheDocument();
    for (const group of ['Lab services', 'Radiology services']) {
      expect(screen.getByText(group)).toBeInTheDocument();
    }
    for (const action of ['New admission', 'Discharge', 'Transfer']) {
      expect(screen.queryByRole('button', { name: action })).not.toBeInTheDocument();
    }
    expect(screen.queryByRole('button', { name: 'Add group' })).not.toBeInTheDocument();
  });

  it('searches and autofills a patient in the separate Collect payment dialog', async () => {
    const patient = {
      id: 'patient-1',
      firstName: 'Asha',
      lastName: 'Verma',
      uhid: 'UH-001',
    };
    const bill = {
      id: 'bill-1',
      patientId: patient.id,
      billNumber: 'BILL-001',
      status: 'ISSUED',
      department: 'OPD',
      outstandingAmount: 600,
    };
    fetchPaymentMethods.mockResolvedValue([{ id: 'method-1', name: 'Cash' }]);
    fetchPatientDirectory.mockResolvedValue({ content: [patient], totalPages: 1 });
    fetchBillingRecords.mockResolvedValue([bill]);
    fetchPatientBills.mockResolvedValue([bill]);

    render(<BillingPayments />);

    fireEvent.click(await screen.findByRole('button', { name: 'Collect payment' }));
    const dialog = screen.getByRole('dialog', { name: 'Record payment' });
    const search = within(dialog).getByRole('searchbox', { name: 'Search patient' });
    expect(search).toHaveAttribute('placeholder', 'Patient name, UHID, or mobile');
    fireEvent.change(search, { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha Verma.*UH-001/ }));

    expect(within(dialog).getByRole('searchbox', { name: 'Search patient' })).toHaveValue(
      'Asha Verma'
    );
    expect(within(dialog).getByText('Asha Verma')).toBeInTheDocument();
    expect(await within(dialog).findByRole('combobox', { name: 'Payment method' })).toBeInTheDocument();
  });

  it('does not display the patient-wide financial summary', async () => {
    configureIpdInvoice({ outstandingAmount: 300, grandTotal: 1000, paidAmount: 700 });
    await openIpdPaymentDialog();

    expect(
      screen.queryByRole('region', { name: 'Patient financial summary' })
    ).not.toBeInTheDocument();
    expect(screen.queryByText('PATIENT-WIDE TOTALS')).not.toBeInTheDocument();
    expect(fetchPatientFinancialSummary).not.toHaveBeenCalled();
    expect(screen.getByRole('button', { name: 'Collect payment' })).toHaveClass(
      'billing-group-pill'
    );
    const invoiceSection = screen.getByRole('region', { name: 'Patient invoices' });
    expect(within(invoiceSection).getByRole('button', { name: 'Export' })).toHaveClass(
      'billing-export-button'
    );
  });

  it('refreshes billing records after a service booking completes', async () => {
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({ content: [], totalPages: 1 });
    fetchBillingRecords.mockResolvedValue([]);
    fetchPatientPayments.mockResolvedValue([]);

    render(<BillingPayments />);
    await screen.findByText('Billing & payments');
    fireEvent.click(screen.getByRole('button', { name: 'Lab services' }));
    fireEvent.click(
      await screen.findByRole('button', { name: 'Simulate completed service booking' })
    );

    await waitFor(() => expect(fetchBillingRecords).toHaveBeenCalledTimes(2));
    expect(fetchPatientPayments).toHaveBeenCalledTimes(2);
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
    expect(cells[6].textContent).not.toContain('ISSUED');

    fireEvent.click(within(patientRow).getByRole('button', { name: 'Pay Now for Demo Patient' }));
    const dialog = await screen.findByRole('dialog', { name: 'Record payment' });
    await waitFor(() => expect(fetchPatientBills).toHaveBeenCalledWith('patient-1'));
    expect(within(dialog).getByLabelText('Outstanding bill').value).toBe('bill-1');
    expect(within(dialog).getByLabelText('Amount to collect').value).toBe('750');
    expect(within(dialog).queryByText('IPD billing breakdown')).not.toBeInTheDocument();
    expect(screen.queryByText('Add patient charge')).toBeNull();
    expect(screen.queryByText('Recorded charges (0)')).toBeNull();
  });

  it('opens transfer rate details from the Amount icon only for linked invoices', async () => {
    const ipdBill = configureIpdInvoice();
    const dischargedIpdBill = {
      ...ipdBill,
      id: 'bill-ipd-discharged',
      billNumber: 'BILL-IPD-DISCHARGED',
      items: [{ patientChargeId: 'ipd-charge-discharged' }],
    };
    fetchBillingRecords.mockResolvedValue([
      ipdBill,
      dischargedIpdBill,
      {
        id: 'bill-opd',
        patientId: 'patient-1',
        billNumber: 'BILL-OPD',
        status: 'ISSUED',
        department: 'OPD',
        grandTotal: 400,
        paidAmount: 0,
        outstandingAmount: 400,
        items: [{ patientChargeId: 'opd-charge', serviceNameSnapshot: 'Consultation' }],
      },
      {
        id: 'bill-lab',
        patientId: 'patient-1',
        billNumber: 'BILL-LAB',
        status: 'ISSUED',
        department: 'LABORATORY',
        grandTotal: 199,
        paidAmount: 0,
        outstandingAmount: 199,
        items: [{ patientChargeId: 'lab-charge', serviceNameSnapshot: 'Complete Blood Count' }],
      },
    ]);
    fetchAllAdmissions.mockImplementation((sessionRole, status = 'ADMITTED') =>
      Promise.resolve({
        content:
          status === 'DISCHARGED'
            ? [{ id: 'admission-discharged', patientId: 'patient-1', status: 'DISCHARGED' }]
            : [{ id: 'admission-1', patientId: 'patient-1', status: 'ADMITTED' }],
      })
    );
    fetchPatientCharges.mockResolvedValue([
      { id: 'ipd-charge', admissionId: 'admission-1' },
      { id: 'ipd-charge-discharged', admissionId: 'admission-discharged' },
      { id: 'opd-charge', admissionId: null },
    ]);
    fetchBedTransferHistory.mockResolvedValue([
      {
        oldBed: {
          bedNumber: 'Bed-6',
          assignmentId: 'assignment-6',
        },
        newBed: {
          bedNumber: 'Bed-9',
          assignmentId: 'assignment-9',
        },
        transferredAt: '2026-04-16T10:00:00Z',
      },
      {
        oldBed: { bedNumber: 'Bed-9', assignmentId: 'assignment-9' },
        newBed: {
          bedNumber: 'Bed-10',
          assignmentId: 'assignment-10',
        },
        transferredAt: '2026-04-17T10:00:00Z',
      },
    ]);
    fetchAdmissionBedStayRates.mockResolvedValue({
      'assignment-6': 1000,
      'assignment-9': 2000,
    });

    render(<BillingPayments />);

    const ipdRow = (await screen.findByText('BILL-IPD')).closest('tr');
    const amountCell = ipdRow.querySelector('td:nth-child(5)');
    const transferIcon = await within(amountCell).findByRole('button', {
      name: 'Show old and new room rates',
    });
    const dischargedIpdRow = (await screen.findByText('BILL-IPD-DISCHARGED')).closest('tr');
    expect(
      await within(dischargedIpdRow).findByRole('button', {
        name: 'Show old and new room rates',
      })
    ).toBeInTheDocument();
    const opdRow = await screen.findByRole('row', { name: /BILL-OPD.*Demo Patient/ });
    expect(
      within(opdRow).queryByRole('button', { name: 'Show old and new room rates' })
    ).not.toBeInTheDocument();
    const labRow = await screen.findByRole('row', { name: /BILL-LAB.*Demo Patient/ });
    expect(
      within(labRow).queryByRole('button', { name: 'Show old and new room rates' })
    ).not.toBeInTheDocument();

    expect(
      screen.queryByRole('dialog', { name: 'Old and new room rates' })
    ).not.toBeInTheDocument();
    const currentTransferIcon = within(screen.getByText('BILL-IPD').closest('tr')).getByRole(
      'button',
      {
        name: 'Show old and new room rates',
      }
    );
    fireEvent.click(currentTransferIcon);
    const popup = await screen.findByRole('dialog', { name: 'Old and new room rates' });
    expect(within(popup).getByText('Old room rate: ₹1,000/day')).toBeInTheDocument();
    expect(within(popup).getByText('New room rate: ₹2,000/day')).toBeInTheDocument();
    expect(within(popup).getByText('Old room rate: ₹2,000/day')).toBeInTheDocument();
    expect(within(popup).getByText('New room rate: Not billed yet')).toBeInTheDocument();
    expect(currentTransferIcon).toHaveAttribute('aria-expanded', 'true');

    expect(fetchBedTransferHistory).toHaveBeenCalledWith(
      'admission-1',
      'RECEPTIONIST',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
    expect(fetchBedTransferHistory).toHaveBeenCalledWith(
      'admission-discharged',
      'RECEPTIONIST',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
    expect(fetchAdmissionBedStayRates).toHaveBeenCalledWith(
      'admission-1',
      'RECEPTIONIST',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
    expect(fetchAdmissionBedStayRates).toHaveBeenCalledWith(
      'admission-discharged',
      'RECEPTIONIST',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
  });

  it('keeps invoice and transfer history visible when bed rates require financial review', async () => {
    configureIpdInvoice();
    fetchAllAdmissions.mockResolvedValue({
      content: [{ id: 'admission-1', patientId: 'patient-1', status: 'ADMITTED' }],
    });
    fetchBedTransferHistory.mockResolvedValue([
      {
        oldBed: { bedNumber: 'Bed-6', assignmentId: 'assignment-6' },
        newBed: { bedNumber: 'Bed-9', assignmentId: 'assignment-9' },
        transferredAt: '2026-04-16T10:00:00Z',
      },
    ]);
    const failure = new Error(
      'Posted charge does not match its bed allocation; financial review is required'
    );
    failure.code = 'IPD_BILLING_REVIEW_REQUIRED';
    fetchAdmissionBedStayRates.mockRejectedValue(failure);

    render(<BillingPayments />);

    const invoiceRow = await screen.findByRole('row', { name: /BILL-IPD.*Demo Patient/ });
    const transferButton = await within(invoiceRow).findByRole('button', {
      name: 'Show old and new room rates',
    });
    expect(screen.queryByText(/IPD invoice details could not be refreshed/)).not.toBeInTheDocument();

    fireEvent.click(transferButton);
    const popup = await screen.findByRole('dialog', { name: 'Old and new room rates' });
    expect(within(popup).getByRole('alert')).toHaveTextContent('Financial review required');
    expect(
      within(popup).getByText('Old room rate: Unavailable (financial review required)')
    ).toBeInTheDocument();
  });

  it('hides draft invoices, shows IPD service items and filters only issued balances', async () => {
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-1', firstName: 'Demo', lastName: 'Patient', uhid: 'UHID000008' }],
      totalPages: 1,
    });
    fetchBillingRecords.mockResolvedValue([
      {
        id: 'ipd-issued',
        patientId: 'patient-1',
        billNumber: 'IPD-ISSUED',
        status: 'ISSUED',
        department: 'IPD',
        grandTotal: 1500,
        paidAmount: 500,
        outstandingAmount: 1000,
        items: [
          { serviceNameSnapshot: 'IPD Admission' },
          { serviceNameSnapshot: 'IPD Accommodation / Room & Bed Charges' },
        ],
      },
      {
        id: 'draft',
        patientId: 'patient-1',
        billNumber: 'DRAFT-001',
        status: 'DRAFT',
        grandTotal: 900,
        paidAmount: 0,
        outstandingAmount: 900,
      },
      {
        id: 'due-issued',
        patientId: 'patient-1',
        billNumber: 'IPD-DUE',
        status: 'ISSUED',
        department: 'IPD',
        grandTotal: 800,
        paidAmount: 0,
        outstandingAmount: 800,
      },
    ]);

    render(<BillingPayments />);

    const issuedRow = await screen.findByRole('row', { name: /IPD-ISSUED.*Demo Patient/ });
    expect(
      within(issuedRow).getByRole('cell', { name: 'IPD · Admission + Accommodation' })
    ).toBeInTheDocument();
    const statusCell = within(issuedRow).getByRole('cell', { name: 'Partial' });
    expect(statusCell).toBeInTheDocument();
    expect(statusCell).not.toHaveTextContent('ISSUED');
    expect(screen.queryByRole('row', { name: /DRAFT-001/ })).not.toBeInTheDocument();
    expect(screen.getByText('Total collected').parentElement.parentElement).toHaveTextContent(
      '500'
    );
    expect(screen.getByText('Outstanding balance').parentElement.parentElement).toHaveTextContent(
      '1,800'
    );

    fireEvent.click(screen.getByRole('button', { name: /^Due/ }));
    expect(screen.getByRole('row', { name: /IPD-DUE.*Demo Patient/ })).toBeInTheDocument();
    expect(screen.queryByRole('row', { name: /IPD-ISSUED.*Demo Patient/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('row', { name: /DRAFT-001/ })).not.toBeInTheDocument();
  });

  it('provides receipt download access for successful payments only', async () => {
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
        grandTotal: 400,
        paidAmount: 400,
        outstandingAmount: 0,
      },
    ]);
    fetchPatientPayments.mockResolvedValue([
      {
        id: 'payment-1',
        patientId: 'patient-1',
        patientBillId: 'bill-1',
        amount: 400,
        status: 'SUCCESS',
        paidAt: '2026-12-20T08:00:00Z',
      },
      {
        id: 'payment-pending',
        patientId: 'patient-1',
        patientBillId: 'bill-2',
        amount: 100,
        status: 'PENDING',
      },
    ]);
    fetchPatientReceiptForPayment.mockResolvedValue({ id: 'receipt-1' });
    fetchPatientReceiptPdf.mockResolvedValue({
      blob: new Blob(['receipt']),
      fileName: 'RCP-001.pdf',
    });
    const createObjectURL = vi.fn(() => 'blob:receipt');
    const revokeObjectURL = vi.fn();
    vi.stubGlobal('URL', { createObjectURL, revokeObjectURL });
    const anchorClick = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});

    render(<BillingPayments />);

    const downloadButton = await screen.findByRole('button', {
      name: 'Download receipt for Demo Patient',
    });
    expect(
      screen.getAllByRole('button', { name: 'Download receipt for Demo Patient' })
    ).toHaveLength(1);
    fireEvent.click(downloadButton);

    await waitFor(() => {
      expect(fetchPatientReceiptForPayment).toHaveBeenCalledWith('payment-1');
      expect(fetchPatientReceiptPdf).toHaveBeenCalledWith('receipt-1', { download: true });
      expect(anchorClick).toHaveBeenCalled();
    });
    await waitFor(
      () => {
        expect(revokeObjectURL).toHaveBeenCalledWith('blob:receipt');
      },
      { timeout: 3000 }
    );
    expect(screen.queryByText('Unbilled charges')).toBeNull();
  });

  it('shows the refreshed IPD invoice balance and separates estimated occupancy charges', async () => {
    const endedAt = new Date();
    const startedAt = new Date(endedAt.getTime() - 86_400_000);
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-1', firstName: 'Demo', lastName: 'Patient', uhid: 'UHID000008' }],
      totalPages: 1,
    });
    const refreshedBill = {
      id: 'ipd-bill',
      patientId: 'patient-1',
      billNumber: 'BILL-IPD',
      status: 'ISSUED',
      issuedAt: endedAt.toISOString(),
      grandTotal: 2900,
      paidAmount: 500,
      outstandingAmount: 2400,
      items: [{ patientChargeId: 'ipd-charge' }],
    };
    fetchBillingRecords.mockResolvedValue([
      {
        id: 'old-ipd-bill',
        patientId: 'patient-1',
        billNumber: 'BILL-IPD-OLD',
        status: 'ISSUED',
        issuedAt: startedAt.toISOString(),
        grandTotal: 700,
        paidAmount: 0,
        outstandingAmount: 700,
        items: [{ patientChargeId: 'ipd-charge-old' }],
      },
      {
        id: 'ipd-bill',
        patientId: 'patient-1',
        billNumber: 'BILL-IPD',
        department: 'IPD',
        status: 'ISSUED',
        issuedAt: endedAt.toISOString(),
        grandTotal: 1999,
        paidAmount: 500,
        outstandingAmount: 1499,
        items: [{ patientChargeId: 'ipd-charge' }],
      },
      {
        id: 'opd-bill',
        patientId: 'patient-1',
        billNumber: 'BILL-OPD',
        status: 'ISSUED',
        grandTotal: 400,
        paidAmount: 0,
        outstandingAmount: 400,
        items: [{ patientChargeId: 'opd-charge' }],
      },
    ]);
    fetchAllAdmissions.mockResolvedValue({
      content: [{ id: 'admission-1', patientId: 'patient-1', status: 'ADMITTED' }],
    });
    fetchPatientCharges.mockResolvedValue([
      { id: 'ipd-charge-old', admissionId: 'admission-1' },
      { id: 'ipd-charge', admissionId: 'admission-1' },
      { id: 'opd-charge', admissionId: null },
    ]);
    fetchAdmissionBillingPreview.mockResolvedValue({
      estimatedIpdTotal: 3500,
      successfullyAllocatedPayments: 500,
      estimatedOutstanding: 3000,
      postedIpdCharges: 2900,
      postedOccupancyCharges: 2400,
      estimatedUnpostedOccupancyCharges: 600,
      finalCalculation: false,
      accommodation: {
        cycles: [{ start: startedAt.toISOString(), end: endedAt.toISOString() }],
      },
    });
    postAdmissionAccruedCharges.mockResolvedValue({
      billId: 'ipd-bill',
      bill: refreshedBill,
      currentAccruedOccupancyCharges: 2400,
      newlyPostedOccupancyCharges: 500,
    });
    hasSessionPermission.mockImplementation(
      (role, permission) => role === 'RECEPTIONIST' && permission !== 'PATIENT_CHARGE_CREATE'
    );

    render(<BillingPayments />);

    const ipdRow = (await screen.findByText('BILL-IPD')).closest('tr');
    const ipdAmount = within(ipdRow).getAllByRole('cell')[4];
    const runningBillIcon = await within(ipdAmount).findByRole('button', {
      name: 'Show running IPD billing details',
    });
    expect(ipdAmount).toHaveTextContent('₹2,900');
    expect(within(ipdRow).getAllByRole('cell')[5]).toHaveTextContent('2,400');
    expect(ipdAmount).not.toHaveTextContent('IPD running bill (posted)');
    fireEvent.click(runningBillIcon);
    const runningBillPopup = await screen.findByRole('dialog', {
      name: 'Running IPD billing details',
    });
    expect(within(runningBillPopup).getByText('Running · 1 day')).toBeInTheDocument();
    expect(
      within(runningBillPopup).getByText('IPD running bill (posted)').nextElementSibling
    ).toHaveTextContent('₹2,900');
    expect(
      within(runningBillPopup).getByText('Current accrued occupancy charges').nextElementSibling
    ).toHaveTextContent('₹2,400');
    expect(
      within(runningBillPopup).getByText('Advance allocated').nextElementSibling
    ).toHaveTextContent('₹0');
    fireEvent.click(runningBillIcon);
    await waitFor(() =>
      expect(
        screen.queryByRole('dialog', { name: 'Running IPD billing details' })
      ).not.toBeInTheDocument()
    );
    expect(ipdAmount).not.toHaveTextContent('Estimated unposted occupancy');
    expect(
      screen.queryByText('IPD bill creation permission is required to refresh accrued charges.')
    ).not.toBeInTheDocument();

    const oldIpdRow = screen.getByText('BILL-IPD-OLD').closest('tr');
    expect(within(oldIpdRow).getAllByRole('cell')[4]).not.toHaveTextContent('Running');

    const opdRow = screen.getByText('BILL-OPD').closest('tr');
    const opdAmount = within(opdRow).getAllByRole('cell')[4];
    expect(opdAmount).toHaveTextContent('400');
    expect(opdAmount).not.toHaveTextContent('Running');
    expect(fetchAdmissionBillingPreview).toHaveBeenCalledWith(
      'admission-1',
      'RECEPTIONIST',
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );
    expect(postAdmissionAccruedCharges).toHaveBeenCalledWith('admission-1');
  });

  it.each([
    ['no advance', { items: [], payments: [], unappliedDeposit: 0 }, 900, '₹0', '₹0'],
    [
      'an allocated advance without counting its payment twice',
      {
        items: [
          {
            id: 'deposit-entry',
            entry_type: 'DEPOSIT_APPLIED',
            patient_bill_id: 'bill-ipd',
            amount: '250.00',
            reference: 'deposit-payment',
          },
        ],
        payments: [
          {
            id: 'deposit-payment',
            patient_bill_id: 'bill-ipd',
            amount: '250.00',
            status: 'SUCCESS',
            paid_at: '2025-01-01T10:00:00Z',
          },
        ],
        unappliedDeposit: 0,
      },
      750,
      '₹250',
      '₹0',
    ],
    [
      'an advance that has not been allocated',
      { items: [], payments: [], unappliedDeposit: '500.00' },
      1000,
      '₹0',
      '₹0',
    ],
    [
      'a previous partial payment',
      {
        items: [],
        payments: [
          {
            id: 'partial-payment',
            patient_bill_id: 'bill-ipd',
            amount: '200.00',
            status: 'SUCCESS',
            paid_at: '2025-01-01T10:00:00Z',
          },
          {
            id: 'failed-payment',
            patient_bill_id: 'bill-ipd',
            amount: '500.00',
            status: 'FAILED',
          },
        ],
        unappliedDeposit: 0,
      },
      800,
      '₹0',
      '₹200',
    ],
    [
      'an allocated advance plus a previous payment without double deduction',
      {
        items: [
          {
            id: 'deposit-entry',
            entry_type: 'DEPOSIT_APPLIED',
            patient_bill_id: 'bill-ipd',
            amount: '250.00',
            reference: 'deposit-payment',
          },
        ],
        payments: [
          {
            id: 'deposit-payment',
            patient_bill_id: 'bill-ipd',
            amount: '250.00',
            status: 'SUCCESS',
            paid_at: '2025-01-01T10:00:00Z',
          },
          {
            id: 'partial-payment',
            patient_bill_id: 'bill-ipd',
            amount: '200.00',
            status: 'SUCCESS',
            paid_at: '2025-01-01T10:00:00Z',
          },
        ],
        unappliedDeposit: 0,
      },
      550,
      '₹250',
      '₹200',
    ],
  ])('shows IPD payment details for %s', async (_label, ledger, due, advance, previous) => {
    configureIpdInvoice({ outstandingAmount: due, paidAmount: 1000 - due, ledger });
    const dialog = await openIpdPaymentDialog();

    expect(
      within(dialog).getByText('Advance allocated to this bill').nextElementSibling
    ).toHaveTextContent(advance);
    expect(within(dialog).getByText('Previous payments').nextElementSibling).toHaveTextContent(
      previous
    );
    expect(within(dialog).getByText('Current balance due').nextElementSibling).toHaveTextContent(
      new Intl.NumberFormat('en-IN').format(due)
    );
    expect(within(dialog).getByLabelText('Amount to collect').value).toBe(String(due));
  });

  it('uses the refreshed backend balance as the collection amount', async () => {
    const bill = configureIpdInvoice({ outstandingAmount: 1000 });
    const refreshedBill = {
      ...bill,
      grandTotal: 1500,
      paidAmount: 250,
      outstandingAmount: 1250,
    };
    fetchPatientBills.mockResolvedValue([refreshedBill]);
    postAdmissionAccruedCharges.mockResolvedValue({
      billId: bill.id,
      bill: refreshedBill,
      currentAccruedOccupancyCharges: 1500,
      newlyPostedOccupancyCharges: 500,
    });

    const dialog = await openIpdPaymentDialog();

    expect(within(dialog).getByText('Current balance due').nextElementSibling).toHaveTextContent(
      '1,250'
    );
    expect(within(dialog).getByLabelText('Amount to collect').value).toBe('1250');
  });

  it('blocks IPD collection when accrued balance refresh fails', async () => {
    configureIpdInvoice();
    postAdmissionAccruedCharges.mockRejectedValue(new Error('Could not refresh IPD balance.'));

    render(<BillingPayments />);
    const invoiceRow = await screen.findByRole('row', { name: /BILL-IPD.*Demo Patient/ });
    fireEvent.click(within(invoiceRow).getByRole('button', { name: 'Pay Now for Demo Patient' }));
    const dialog = await screen.findByRole('dialog', { name: 'Record payment' });

    expect(await within(dialog).findByRole('alert')).toHaveTextContent(
      'Could not refresh IPD balance.'
    );
    expect(within(dialog).getByRole('button', { name: /Record/ })).toBeDisabled();
  });

  it('keeps an unallocated advance informational and separate from the collectable balance', async () => {
    configureIpdInvoice({
      outstandingAmount: 1000,
      ledger: { unappliedDeposit: '500.00' },
    });
    const dialog = await openIpdPaymentDialog();

    expect(
      within(dialog).getByText('Unapplied advance (not deducted)').nextElementSibling
    ).toHaveTextContent('₹500');
    expect(within(dialog).getByText('Current balance due').nextElementSibling).toHaveTextContent(
      '1,000'
    );
    expect(within(dialog).getByLabelText('Amount to collect').value).toBe('1000');
  });

  it('uses the backend balance after refunds or approved adjustments', async () => {
    configureIpdInvoice({
      grandTotal: 1000,
      paidAmount: 350,
      outstandingAmount: 650,
      ledger: {
        items: [
          {
            id: 'deposit-entry',
            entry_type: 'DEPOSIT_APPLIED',
            patient_bill_id: 'bill-ipd',
            amount: '250.00',
            reference: 'deposit-payment',
          },
        ],
        payments: [
          {
            id: 'deposit-payment',
            patient_bill_id: 'bill-ipd',
            amount: '250.00',
            status: 'SUCCESS',
            paid_at: '2025-01-01T10:00:00Z',
          },
          {
            id: 'partial-payment',
            patient_bill_id: 'bill-ipd',
            amount: '200.00',
            status: 'SUCCESS',
            paid_at: '2025-01-01T10:00:00Z',
          },
        ],
        refunds: [{ id: 'refund-1', amount: '100.00', status: 'PROCESSED' }],
      },
    });
    const dialog = await openIpdPaymentDialog();

    expect(within(dialog).getByText('Current balance due').nextElementSibling).toHaveTextContent(
      '650'
    );
    expect(within(dialog).getByLabelText('Amount to collect').value).toBe('650');
  });

  it('shows posted running charges and backend balance without displaying unposted estimates', async () => {
    const bill = configureIpdInvoice({
      grandTotal: 1200,
      paidAmount: 300,
      outstandingAmount: 900,
      ledger: {
        items: [],
        payments: [
          {
            id: 'partial-payment',
            patient_bill_id: 'bill-ipd',
            amount: '300.00',
            status: 'SUCCESS',
            paid_at: '2025-01-01T10:00:00Z',
          },
        ],
      },
      preview: {
        postedIpdCharges: 1400,
        estimatedUnpostedOccupancyCharges: 500,
      },
    });
    const refreshedBill = {
      ...bill,
      grandTotal: 1400,
      outstandingAmount: 1100,
    };
    fetchPatientBills.mockResolvedValue([refreshedBill]);
    postAdmissionAccruedCharges.mockResolvedValue({
      billId: bill.id,
      bill: refreshedBill,
      currentAccruedOccupancyCharges: 900,
      newlyPostedOccupancyCharges: 600,
    });
    const dialog = await openIpdPaymentDialog();

    expect(
      within(dialog).getByText('IPD running bill (posted)').nextElementSibling
    ).toHaveTextContent('1,400');
    expect(within(dialog).queryByText(/Estimated unposted occupancy/i)).not.toBeInTheDocument();
    expect(within(dialog).queryByText(/unposted charges are excluded/i)).not.toBeInTheDocument();
    expect(within(dialog).getByText('Current balance due').nextElementSibling).toHaveTextContent(
      '1,100'
    );
    expect(within(dialog).getByLabelText('Amount to collect').value).toBe('1100');
  });

  it('does not offer payment collection for a fully paid IPD invoice', async () => {
    const bill = configureIpdInvoice({
      grandTotal: 1000,
      paidAmount: 1000,
      outstandingAmount: 0,
    });
    bill.status = 'PAID';
    fetchBillingRecords.mockResolvedValue([bill]);
    fetchPatientBills.mockResolvedValue([bill]);

    render(<BillingPayments />);

    const invoiceRow = await screen.findByRole('row', { name: /BILL-IPD.*Demo Patient/ });
    expect(within(invoiceRow).getByText('Paid')).toBeInTheDocument();
    expect(
      within(invoiceRow).queryByRole('button', { name: 'Pay Now for Demo Patient' })
    ).not.toBeInTheDocument();
  });

  it('shows cancelled zero-balance invoices as cancelled, not paid', async () => {
    const bill = {
      id: 'bill-cancelled',
      patientId: 'patient-1',
      patientName: 'Audit Patient',
      billNumber: 'BL-000054',
      status: 'CANCELLED',
      department: 'OPD',
      grandTotal: 600,
      paidAmount: 0,
      outstandingAmount: 0,
    };
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({ content: [], totalPages: 1 });
    fetchBillingRecords.mockResolvedValue([bill]);
    fetchPatientBills.mockResolvedValue([bill]);

    render(<BillingPayments />);

    const invoiceRow = await screen.findByRole('row', { name: /BL-000054.*Audit Patient/ });
    expect(within(invoiceRow).getByText('Cancelled')).toHaveClass('billing-status', 'cancelled');
    expect(within(invoiceRow).queryByText('Paid')).not.toBeInTheDocument();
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
        status: 'ISSUED',
        grandTotal: 1250,
        paidAmount: 500,
        outstandingAmount: 750,
      },
    ]);

    render(<BillingPayments />);
    const invoiceRow = await screen.findByRole('row', { name: /BILL-001.*Demo Patient/ });
    fireEvent.click(within(invoiceRow).getByRole('button', { name: 'Pay Now for Demo Patient' }));
    const dialog = await screen.findByRole('dialog', { name: 'Record payment' });
    fireEvent.change(within(dialog).getByLabelText('Payment method'), {
      target: { value: 'method-1' },
    });
    fireEvent.change(within(dialog).getByLabelText(/Amount to collect/), {
      target: { value: '751' },
    });
    fireEvent.submit(within(dialog).getByRole('button', { name: /Record/ }).closest('form'));

    expect(recordPatientPayment).not.toHaveBeenCalled();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'cannot exceed the outstanding balance'
    );
  });

  it('shows the actual receipt reference after successful payment collection', async () => {
    const bill = {
      id: 'bill-1',
      patientId: 'patient-1',
      billNumber: 'BILL-001',
      status: 'ISSUED',
      grandTotal: 1250,
      paidAmount: 500,
      outstandingAmount: 750,
    };
    const onToast = vi.fn();
    fetchPaymentMethods.mockResolvedValue([{ id: 'method-1', name: 'Cash' }]);
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-1', firstName: 'Demo', lastName: 'Patient', uhid: 'UHID000008' }],
      totalPages: 1,
    });
    fetchBillingRecords.mockResolvedValue([bill]);
    fetchPatientBills.mockResolvedValue([bill]);
    recordPatientPayment.mockResolvedValue({ id: 'payment-1' });
    fetchPatientReceiptByPayment.mockResolvedValue({ receiptNumber: 'RCP-001' });

    render(<BillingPayments onToast={onToast} />);
    const invoiceRow = await screen.findByRole('row', { name: /BILL-001.*Demo Patient/ });
    fireEvent.click(within(invoiceRow).getByRole('button', { name: 'Pay Now for Demo Patient' }));
    const dialog = await screen.findByRole('dialog', { name: 'Record payment' });
    fireEvent.change(within(dialog).getByLabelText('Payment method'), {
      target: { value: 'method-1' },
    });
    fireEvent.change(within(dialog).getByLabelText(/Amount to collect/), {
      target: { value: '750' },
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /Record/ }));

    await waitFor(() => expect(onToast).toHaveBeenCalledWith('Payment recorded. Receipt: RCP-001'));
    expect(fetchPatientReceiptByPayment).toHaveBeenCalledWith('payment-1');
    expect(fetchPatientBills).toHaveBeenCalledTimes(2);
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
    fetchRefundMethods.mockResolvedValue([
      { id: 'refund-method-1', name: 'Original method', status: 'ACTIVE' },
    ]);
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
    fireEvent.change(screen.getByLabelText('Refund method'), {
      target: { value: 'refund-method-1' },
    });
    fireEvent.change(screen.getByLabelText('Refund reason'), {
      target: { value: 'Duplicate charge' },
    });
    const refundForm = screen.getByRole('button', { name: 'Submit refund' }).closest('form');
    fireEvent.change(screen.getByLabelText('Refund amount'), { target: { value: '1000.0001' } });
    fireEvent.submit(refundForm);
    expect(executeDirectPatientRefund).not.toHaveBeenCalled();
    fireEvent.change(screen.getByLabelText('Refund amount'), { target: { value: '1000' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit refund' }));

    await waitFor(() =>
      expect(executeDirectPatientRefund).toHaveBeenCalledWith(
        {
          patientPaymentId: 'payment-1',
          refundMethodId: 'refund-method-1',
          amount: '1000',
          reason: 'Duplicate charge',
          executionMethod: 'BANK_TRANSFER',
          executionReference: null,
          executionNotes: null,
        },
        expect.any(String)
      )
    );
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
        status: 'ISSUED',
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
    expect(screen.getByText('Total collected').parentElement.parentElement).toHaveTextContent(
      '500'
    );
    expect(screen.getByText('Payments today').parentElement.parentElement).toHaveTextContent('1');
    expect(screen.getByText('Recent payments').closest('article')).toHaveTextContent(
      'Demo Patient'
    );
    expect(
      screen.getAllByText('Refunds completed')[0].closest('.billing-metric-card')
    ).toHaveTextContent('1');
  });

  it('keeps Refund visible but disabled without the required permissions', async () => {
    hasSessionPermission.mockImplementation(
      (role, permission) => role === 'RECEPTIONIST' && permission !== 'PATIENT_REFUND_EXECUTE'
    );
    fetchPaymentMethods.mockResolvedValue([]);
    fetchPatientDirectory.mockResolvedValue({
      content: [{ id: 'patient-1', firstName: 'Demo', lastName: 'Patient', uhid: 'UHID000008' }],
      totalPages: 1,
    });
    fetchBillingRecords.mockResolvedValue([
      {
        id: 'bill-1',
        patientId: 'patient-1',
        grandTotal: 100,
        paidAmount: 0,
        outstandingAmount: 100,
      },
    ]);

    render(<BillingPayments />);

    const patientRow = await screen.findByRole('row', { name: /Demo Patient/ });
    const refundButton = within(patientRow).getByRole('button', {
      name: 'Refund for Demo Patient',
    });
    expect(refundButton.disabled).toBe(true);
    expect(refundButton.title).toContain(
      'Refund execution and refund view permissions are required'
    );
  });
});
