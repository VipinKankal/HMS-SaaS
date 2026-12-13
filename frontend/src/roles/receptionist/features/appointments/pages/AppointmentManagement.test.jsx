import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { AppointmentManagement } from './AppointmentManagement';

const mocks = vi.hoisted(() => ({
  fetchAppointmentList: vi.fn(),
  fetchAppointmentBookingContext: vi.fn(),
  cancelAppointment: vi.fn(),
  checkInAppointment: vi.fn(),
  confirmAppointment: vi.fn(),
  fetchAppointmentDetails: vi.fn(),
  fetchAppointmentPaymentHistory: vi.fn(),
  fetchRefundMethods: vi.fn(),
  requestPatientRefund: vi.fn(),
  approvePatientRefund: vi.fn(),
  processPatientRefund: vi.fn(),
  fetchPatientRefund: vi.fn(),
  fetchPatientRefundReceipt: vi.fn(),
  fetchPatientRefundReceiptPdf: vi.fn(),
  fetchPatientReceiptForPayment: vi.fn(),
  fetchPatientReceiptPdf: vi.fn(),
  fetchPatientCollectionReceipt: vi.fn(),
  fetchPatientCollectionReceiptPdf: vi.fn(),
  collectAppointmentPayment: vi.fn(),
  collectMixedAppointmentPayment: vi.fn(),
  fetchPaymentMethods: vi.fn(),
  hasSessionPermission: vi.fn(),
}));

vi.mock('../services/appointmentApi', () => ({
  fetchAppointmentList: mocks.fetchAppointmentList,
  fetchAppointmentBookingContext: mocks.fetchAppointmentBookingContext,
  cancelAppointment: mocks.cancelAppointment,
  checkInAppointment: mocks.checkInAppointment,
  confirmAppointment: mocks.confirmAppointment,
  fetchAppointmentDetails: mocks.fetchAppointmentDetails,
  fetchAppointmentPaymentHistory: mocks.fetchAppointmentPaymentHistory,
  fetchRefundMethods: mocks.fetchRefundMethods,
  requestPatientRefund: mocks.requestPatientRefund,
  approvePatientRefund: mocks.approvePatientRefund,
  processPatientRefund: mocks.processPatientRefund,
  fetchPatientRefund: mocks.fetchPatientRefund,
  fetchPatientRefundReceipt: mocks.fetchPatientRefundReceipt,
  fetchPatientRefundReceiptPdf: mocks.fetchPatientRefundReceiptPdf,
  fetchPatientReceiptForPayment: mocks.fetchPatientReceiptForPayment,
  fetchPatientReceiptPdf: mocks.fetchPatientReceiptPdf,
  fetchPatientCollectionReceipt: mocks.fetchPatientCollectionReceipt,
  fetchPatientCollectionReceiptPdf: mocks.fetchPatientCollectionReceiptPdf,
  collectAppointmentPayment: mocks.collectAppointmentPayment,
  collectMixedAppointmentPayment: mocks.collectMixedAppointmentPayment,
}));

vi.mock('../../../../../services/sessionManager', () => ({
  hasSessionPermission: mocks.hasSessionPermission,
}));

vi.mock('../../billing/services/billingApi', () => ({
  fetchPaymentMethods: mocks.fetchPaymentMethods,
}));

describe('AppointmentManagement', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    Object.defineProperty(URL, 'createObjectURL', {
      configurable: true,
      value: vi.fn(() => 'blob:receipt'),
    });
    Object.defineProperty(URL, 'revokeObjectURL', {
      configurable: true,
      value: vi.fn(),
    });
    mocks.hasSessionPermission.mockReturnValue(false);
    mocks.fetchAppointmentList.mockResolvedValue({
      content: [{
        id: 'appointment-1',
        appointmentNumber: 'APT-001',
        scheduledStartAt: '2026-12-10T12:00:00Z',
        bookedAt: '2026-12-10T11:15:00Z',
        patientName: 'Asha Verma',
        doctorDisplayName: 'Dr Cardio',
        departmentName: 'Cardiology',
        status: 'BOOKED',
        paymentStatus: 'PARTIALLY_PAID',
        patientBillId: 'bill-1',
        billNumber: 'BL-001',
        consultationFee: 500,
        totalAmount: 500,
        grossCollected: 100,
        totalRefunded: 0,
        netRetained: 100,
        outstandingBalance: 400,
        paidAmount: 100,
        outstandingAmount: 400,
        currency: 'INR',
      }],
    });
    mocks.fetchAppointmentBookingContext.mockResolvedValue({ timezone: 'Asia/Kolkata' });
    mocks.fetchAppointmentDetails.mockResolvedValue({
      id: 'appointment-1',
      appointmentNumber: 'APT-001',
      patientBillId: 'bill-1',
      billNumber: 'BL-001',
      consultationFee: 500,
      totalAmount: 500,
      grossCollected: 100,
      totalRefunded: 0,
      netRetained: 100,
      outstandingBalance: 400,
      paidAmount: 100,
      outstandingAmount: 400,
      paymentStatus: 'PARTIALLY_PAID',
      currency: 'INR',
    });
    mocks.fetchAppointmentPaymentHistory.mockResolvedValue([{
      paymentId: 'payment-1',
      collectionId: '12345678-1234-1234-8234-123456789abc',
      receiptNumber: 'RCP-001',
      paidAt: '2026-12-11T09:00:00Z',
      amount: 100,
      paymentMethod: 'Cash',
      status: 'SUCCESS',
      collectedBy: 'Asha Verma',
    }]);
    mocks.fetchPaymentMethods.mockResolvedValue([
      { id: 'cash-method', name: 'Cash', code: 'CASH' },
      { id: 'upi-method', name: 'UPI', code: 'UPI' },
    ]);
    mocks.fetchRefundMethods.mockResolvedValue([
      { id: 'refund-method-1', name: 'Bank refund', status: 'ACTIVE' },
    ]);
    mocks.requestPatientRefund.mockResolvedValue({ id: 'refund-1', status: 'REQUESTED' });
    mocks.approvePatientRefund.mockResolvedValue({ id: 'refund-1', status: 'APPROVED' });
    mocks.processPatientRefund.mockResolvedValue({ id: 'refund-1', status: 'PROCESSED' });
    mocks.collectAppointmentPayment.mockResolvedValue({ id: 'payment-2' });
    mocks.collectMixedAppointmentPayment.mockResolvedValue({ collectionId: 'collection-1' });
  });

  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('shows the server booking timestamp in the existing appointment record', async () => {
    render(<AppointmentManagement />);

    expect(await screen.findByText(/Booked/)).toBeTruthy();
    expect(screen.getByText('APT-001')).toBeTruthy();
    expect(screen.getByText('Payment · PARTIALLY PAID')).toBeTruthy();
    expect(mocks.fetchAppointmentList).toHaveBeenCalledWith({ size: 100 });
  });

  it('keeps appointments visible when branch timezone lookup fails', async () => {
    mocks.fetchAppointmentBookingContext.mockRejectedValueOnce(
      new Error('A request parameter has an invalid format')
    );
    render(<AppointmentManagement />);

    expect(await screen.findByText('APT-001')).toBeTruthy();
    expect(screen.getByRole('alert').textContent).toContain(
      'A request parameter has an invalid format'
    );
  });

  it('shows appointment payment history and refreshes the summary after collection', async () => {
    mocks.fetchAppointmentDetails
      .mockResolvedValueOnce({
        id: 'appointment-1',
        appointmentNumber: 'APT-001',
        patientBillId: 'bill-1',
        billNumber: 'BL-001',
        consultationFee: 500,
        totalAmount: 500,
        grossCollected: 100,
        totalRefunded: 0,
        netRetained: 100,
        outstandingBalance: 400,
        paidAmount: 100,
        outstandingAmount: 400,
        paymentStatus: 'PARTIALLY_PAID',
        currency: 'INR',
      })
      .mockResolvedValueOnce({
        id: 'appointment-1',
        appointmentNumber: 'APT-001',
        patientBillId: 'bill-1',
        billNumber: 'BL-001',
        consultationFee: 500,
        totalAmount: 500,
        grossCollected: 250,
        totalRefunded: 0,
        netRetained: 250,
        outstandingBalance: 250,
        paidAmount: 250,
        outstandingAmount: 250,
        paymentStatus: 'PARTIALLY_PAID',
        currency: 'INR',
      });
    mocks.fetchAppointmentPaymentHistory
      .mockResolvedValueOnce([{
        paymentId: 'payment-1',
        collectionId: '12345678-1234-1234-8234-123456789abc',
        receiptNumber: 'RCP-001',
        paidAt: '2026-12-11T09:00:00Z',
        amount: 100,
        paymentMethod: 'Cash',
        status: 'SUCCESS',
        collectedBy: 'Asha Verma',
      }])
      .mockResolvedValueOnce([
        {
          paymentId: 'payment-2',
          receiptNumber: 'RCP-002',
          paidAt: '2026-12-11T10:00:00Z',
          amount: 150,
          paymentMethod: 'UPI',
          transactionReference: 'UPI-REF-2',
          status: 'SUCCESS',
          collectedBy: 'Asha Verma',
        },
        {
          paymentId: 'payment-1',
          receiptNumber: 'RCP-001',
          paidAt: '2026-12-11T09:00:00Z',
          amount: 100,
          paymentMethod: 'Cash',
          status: 'SUCCESS',
          collectedBy: 'Asha Verma',
        },
      ]);

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));

    expect(await screen.findByRole('dialog')).toBeTruthy();
    expect(await screen.findByText('RCP-001')).toBeTruthy();
    expect(screen.getByText('12345678').title).toBe('12345678-1234-1234-8234-123456789abc');
    expect(screen.getByText('Patient bill ID').parentElement.textContent).toContain('bill-1');
    fireEvent.change(screen.getByRole('combobox', { name: 'Payment method' }), {
      target: { value: 'upi-method' },
    });
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Payment amount' }), {
      target: { value: '150' },
    });
    fireEvent.change(screen.getByRole('textbox', { name: 'Transaction reference' }), {
      target: { value: 'UPI-REF-2' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Collect payment' }));

    await waitFor(() => expect(mocks.collectAppointmentPayment).toHaveBeenCalledWith(
      'appointment-1',
      {
        paymentMethodId: 'upi-method',
        amount: 150,
        currencyCode: 'INR',
        referenceNumber: 'UPI-REF-2',
      },
      expect.any(String)
    ));
    expect(await screen.findByText('RCP-002')).toBeTruthy();
    expect(screen.getByText('Outstanding balance').parentElement.textContent).toContain('250');
    expect(mocks.fetchAppointmentPaymentHistory).toHaveBeenCalledTimes(2);
  });

  it('shows gross collected, refunds, net retained and outstanding independently', async () => {
    mocks.fetchAppointmentDetails.mockResolvedValueOnce({
      id: 'appointment-1',
      appointmentNumber: 'APT-001',
      patientBillId: 'bill-1',
      billNumber: 'BL-001',
      consultationFee: 500,
      totalAmount: 500,
      grossCollected: 500,
      totalRefunded: 200,
      netRetained: 300,
      outstandingBalance: 0,
      paidAmount: 300,
      outstandingAmount: 0,
      paymentStatus: 'PARTIALLY_REFUNDED',
      currency: 'INR',
    });
    mocks.fetchAppointmentPaymentHistory.mockResolvedValueOnce([]);

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));

    expect(await screen.findByRole('dialog')).toBeTruthy();
    expect(screen.getByText('Gross collected').parentElement.textContent).toContain('500.00');
    expect(screen.getByText('Total refunded').parentElement.textContent).toContain('200.00');
    expect(screen.getByText('Net retained').parentElement.textContent).toContain('300.00');
    expect(screen.getByText('Outstanding balance').parentElement.textContent).toContain('0.00');
    expect(screen.getByText('Payment status').parentElement.textContent).toContain('PARTIALLY REFUNDED');
  });

  it('submits a permission-gated refund request with an idempotency key and refreshes history', async () => {
    mocks.hasSessionPermission.mockImplementation((role, permission) => (
      role === 'RECEPTIONIST'
      && ['PATIENT_REFUND_VIEW', 'PATIENT_REFUND_REQUEST'].includes(permission)
    ));
    mocks.fetchAppointmentPaymentHistory
      .mockResolvedValueOnce([{
        paymentId: 'payment-1',
        receiptNumber: 'RCP-001',
        amount: 100,
        paymentMethod: 'Cash',
        status: 'SUCCESS',
        remainingRefundableAmount: 100,
        refunds: [],
      }])
      .mockResolvedValueOnce([{
        paymentId: 'payment-1',
        receiptNumber: 'RCP-001',
        amount: 100,
        paymentMethod: 'Cash',
        status: 'SUCCESS',
        remainingRefundableAmount: 100,
        refunds: [{
          refundId: 'refund-1',
          amount: 25,
          refundMethod: 'Bank refund',
          status: 'REQUESTED',
          reason: 'Duplicate collection',
        }],
      }]);

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Request refund' }));
    fireEvent.change(screen.getByRole('combobox', { name: 'Refund method payment-1' }), {
      target: { value: 'refund-method-1' },
    });
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Refund amount payment-1' }), {
      target: { value: '25.00' },
    });
    fireEvent.change(screen.getByRole('textbox', { name: 'Refund reason payment-1' }), {
      target: { value: 'Duplicate collection' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Submit refund request' }));

    await waitFor(() => expect(mocks.requestPatientRefund).toHaveBeenCalledWith(
      {
        patientPaymentId: 'payment-1',
        refundMethodId: 'refund-method-1',
        amount: '25.00',
        reason: 'Duplicate collection',
      },
      expect.any(String)
    ));
    expect(await screen.findByText('Duplicate collection')).toBeTruthy();
  });

  it('shows approval only to authorized users and submits approval', async () => {
    mocks.hasSessionPermission.mockImplementation((role, permission) => (
      role === 'RECEPTIONIST' && ['PATIENT_REFUND_VIEW', 'PATIENT_REFUND_APPROVE'].includes(permission)
    ));
    mocks.fetchAppointmentPaymentHistory.mockResolvedValueOnce([{
      paymentId: 'payment-1',
      receiptNumber: 'RCP-001',
      amount: 100,
      paymentMethod: 'UPI',
      status: 'SUCCESS',
      remainingRefundableAmount: 75,
      refunds: [{
        refundId: 'refund-1',
        amount: 25,
        refundMethod: 'UPI',
        status: 'REQUESTED',
      }],
    }]);

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Approve refund' }));

    await waitFor(() => expect(mocks.approvePatientRefund).toHaveBeenCalledWith('refund-1'));
  });

  it('shows manual execution confirmation only to authorized users', async () => {
    mocks.hasSessionPermission.mockImplementation((role, permission) => (
      role === 'RECEPTIONIST' && ['PATIENT_REFUND_VIEW', 'PATIENT_REFUND_PROCESS'].includes(permission)
    ));
    mocks.fetchAppointmentPaymentHistory.mockResolvedValueOnce([{
      paymentId: 'payment-1',
      receiptNumber: 'RCP-001',
      amount: 100,
      paymentMethod: 'UPI',
      status: 'SUCCESS',
      remainingRefundableAmount: 75,
      refunds: [{
        refundId: 'refund-1',
        amount: 25,
        refundMethod: 'UPI',
        status: 'APPROVED',
      }],
    }]);

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm manual execution' }));
    fireEvent.change(screen.getByRole('combobox', { name: 'Refund execution method' }), {
      target: { value: 'UPI' },
    });
    fireEvent.change(screen.getByRole('textbox', { name: 'Refund execution reference' }), {
      target: { value: 'UPI-REF-25' },
    });
    fireEvent.click(screen.getAllByRole('button', { name: 'Confirm manual execution' }).at(-1));

    await waitFor(() => expect(mocks.processPatientRefund).toHaveBeenCalledWith(
      'refund-1',
      expect.objectContaining({
        executionMethod: 'UPI',
        executedAmount: '25',
        executionReference: 'UPI-REF-25',
      }),
      expect.any(String)
    ));
  });

  it('displays and exposes printing for an authorized processed refund receipt', async () => {
    mocks.hasSessionPermission.mockImplementation((role, permission) => (
      role === 'RECEPTIONIST' && permission === 'PATIENT_REFUND_VIEW'
    ));
    mocks.fetchAppointmentPaymentHistory.mockResolvedValueOnce([{
      paymentId: 'payment-1',
      receiptNumber: 'RCP-001',
      amount: 100,
      paymentMethod: 'UPI',
      status: 'SUCCESS',
      remainingRefundableAmount: 75,
      refunds: [{
        refundId: 'refund-1',
        receiptNumber: 'RFR-001',
        amount: 25,
        refundMethod: 'Bank refund',
        status: 'PROCESSED',
      }],
    }]);
    mocks.fetchPatientRefundReceipt.mockResolvedValue({
      refundId: 'refund-1',
      refundReceiptNumber: 'RFR-001',
      originalReceiptNumber: 'RCP-001',
      hospitalName: 'General Hospital',
      patientName: 'Asha Verma',
      patientUhid: 'UHID-1',
      refundAmount: 25,
      currencyCode: 'INR',
      refundStatus: 'PROCESSED',
    });
    mocks.fetchPatientRefundReceiptPdf.mockResolvedValue({
      blob: new Blob(['%PDF-1.7'], { type: 'application/pdf' }),
      fileName: 'RFR-001.pdf',
    });

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));
    fireEvent.click(await screen.findByRole('button', { name: 'View receipt' }));

    expect(await screen.findByRole('heading', { name: 'General Hospital' })).toBeTruthy();
    expect(screen.getAllByText('RFR-001').length).toBeGreaterThan(0);
    expect(screen.getByRole('button', { name: 'Print Refund Receipt' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Download Refund Receipt' })).toBeTruthy();
    expect(mocks.fetchPatientRefundReceipt).toHaveBeenCalledWith('refund-1');
    fireEvent.click(screen.getByRole('button', { name: 'Download Refund Receipt' }));
    await waitFor(() => expect(mocks.fetchPatientRefundReceiptPdf).toHaveBeenCalledWith(
      'refund-1', { download: true }
    ));
    const refundFrame = screen.getByTitle('Refund receipt RFR-001');
    const refundPrint = vi.fn();
    Object.defineProperty(refundFrame, 'contentWindow', {
      configurable: true,
      value: { print: refundPrint },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Print Refund Receipt' }));
    expect(refundPrint).toHaveBeenCalledOnce();
  });

  it('shows authorized payment receipt actions and an A4 PDF preview', async () => {
    mocks.hasSessionPermission.mockImplementation((role, permission) => (
      role === 'RECEPTIONIST' && permission === 'PATIENT_PAYMENT_VIEW'
    ));
    mocks.fetchPatientReceiptForPayment.mockResolvedValue({
      id: 'receipt-1',
      patientPaymentId: 'payment-1',
      receiptNumber: 'RCP-001',
      hospitalName: 'General Hospital',
    });
    mocks.fetchPatientReceiptPdf.mockResolvedValue({
      blob: new Blob(['%PDF-1.7'], { type: 'application/pdf' }),
      fileName: 'RCP-001.pdf',
    });

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));
    fireEvent.click(await screen.findByRole('button', { name: 'View Payment Receipt' }));

    expect(await screen.findByTitle('Payment receipt RCP-001')).toBeTruthy();
    expect(screen.getAllByRole('button', { name: 'Download Payment Receipt' })).toHaveLength(2);
    expect(screen.getByRole('button', { name: 'Print Payment Receipt' })).toBeTruthy();
    expect(mocks.fetchPatientReceiptForPayment).toHaveBeenCalledWith('payment-1');
    expect(mocks.fetchPatientReceiptPdf).toHaveBeenCalledWith('receipt-1');
    fireEvent.click(screen.getAllByRole('button', { name: 'Download Payment Receipt' })[1]);
    await waitFor(() => expect(mocks.fetchPatientReceiptPdf).toHaveBeenCalledWith(
      'receipt-1', { download: true }
    ));
    const paymentFrame = screen.getByTitle('Payment receipt RCP-001');
    const paymentPrint = vi.fn();
    Object.defineProperty(paymentFrame, 'contentWindow', {
      configurable: true,
      value: { print: paymentPrint },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Print Payment Receipt' }));
    expect(paymentPrint).toHaveBeenCalledOnce();
  });

  it('shows the consolidated mixed collection receipt separately from tender receipts', async () => {
    mocks.hasSessionPermission.mockImplementation((role, permission) => (
      role === 'RECEPTIONIST' && permission === 'PATIENT_PAYMENT_VIEW'
    ));
    mocks.fetchPatientCollectionReceipt.mockResolvedValue({
      collectionId: '12345678-1234-1234-8234-123456789abc',
      hospitalName: 'General Hospital',
      collectionTotal: 300,
      tenders: [],
    });
    mocks.fetchPatientCollectionReceiptPdf.mockResolvedValue({
      blob: new Blob(['%PDF-1.7'], { type: 'application/pdf' }),
      fileName: 'collection-12345678-1234-1234-8234-123456789abc.pdf',
    });

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));
    fireEvent.click(await screen.findByRole('button', { name: 'View Mixed Collection Receipt' }));

    const collectionId = '12345678-1234-1234-8234-123456789abc';
    expect(await screen.findByTitle(`Mixed payment collection receipt ${collectionId}`)).toBeTruthy();
    expect(screen.getByText(`Collection ID: ${collectionId}`)).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Print Collection Receipt' })).toBeTruthy();
    expect(mocks.fetchPatientCollectionReceipt).toHaveBeenCalledWith(collectionId);
    expect(mocks.fetchPatientCollectionReceiptPdf).toHaveBeenCalledWith(collectionId);
    fireEvent.click(screen.getByRole('button', { name: 'Download Collection Receipt' }));
    await waitFor(() => expect(mocks.fetchPatientCollectionReceiptPdf).toHaveBeenCalledWith(
      collectionId, { download: true }
    ));
  });

  it('hides collection when the outstanding balance is zero', async () => {
    mocks.fetchAppointmentDetails.mockResolvedValueOnce({
      id: 'appointment-1',
      appointmentNumber: 'APT-001',
      patientBillId: 'bill-1',
      billNumber: 'BL-001',
      consultationFee: 500,
      totalAmount: 500,
      grossCollected: 500,
      totalRefunded: 0,
      netRetained: 500,
      outstandingBalance: 0,
      paidAmount: 500,
      outstandingAmount: 0,
      paymentStatus: 'PAID',
      currency: 'INR',
    });
    mocks.fetchAppointmentPaymentHistory.mockResolvedValueOnce([]);

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));

    expect(await screen.findByRole('dialog')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Collect payment' })).toBeNull();
  });

  it('adds and removes mixed entries and submits their individual tender details', async () => {
    mocks.fetchAppointmentDetails.mockResolvedValueOnce({
      id: 'appointment-1',
      appointmentNumber: 'APT-001',
      patientBillId: 'bill-1',
      billNumber: 'BL-001',
      consultationFee: 500,
      totalAmount: 500,
      grossCollected: 0,
      totalRefunded: 0,
      netRetained: 0,
      outstandingBalance: 500,
      paidAmount: 0,
      outstandingAmount: 500,
      paymentStatus: 'UNPAID',
      currency: 'INR',
    });

    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));
    fireEvent.click(await screen.findByRole('radio', { name: 'Mixed payment' }));

    fireEvent.change(screen.getByRole('combobox', { name: 'Payment method 1' }), {
      target: { value: 'cash-method' },
    });
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Payment amount 1' }), {
      target: { value: '200' },
    });
    expect(screen.queryByRole('textbox', { name: 'Transaction reference 1' })).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Add payment entry' }));
    fireEvent.change(screen.getByRole('combobox', { name: 'Payment method 2' }), {
      target: { value: 'upi-method' },
    });
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Payment amount 2' }), {
      target: { value: '100' },
    });
    fireEvent.change(screen.getByRole('textbox', { name: 'Transaction reference 2' }), {
      target: { value: 'UPI-MIX-1' },
    });
    expect(screen.getByText('Total collection').parentElement.textContent).toContain('300');
    expect(screen.getByText('Remaining balance').parentElement.textContent).toContain('200');

    fireEvent.click(screen.getByRole('button', { name: 'Add payment entry' }));
    fireEvent.click(screen.getByRole('button', { name: 'Remove payment entry 3' }));
    expect(screen.queryByRole('combobox', { name: 'Payment method 3' })).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Collect mixed payment' }));

    await waitFor(() => expect(mocks.collectMixedAppointmentPayment).toHaveBeenCalledWith(
      'appointment-1',
      {
        currencyCode: 'INR',
        entries: [
          { paymentMethodId: 'cash-method', amount: 200, referenceNumber: null },
          { paymentMethodId: 'upi-method', amount: 100, referenceNumber: 'UPI-MIX-1' },
        ],
      },
      expect.any(String)
    ));
    expect(mocks.fetchAppointmentPaymentHistory).toHaveBeenCalledTimes(2);
  });

  it('rejects a mixed collection total above the outstanding balance', async () => {
    render(<AppointmentManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'APT-001' }));
    fireEvent.click(await screen.findByRole('radio', { name: 'Mixed payment' }));
    fireEvent.change(screen.getByRole('combobox', { name: 'Payment method 1' }), {
      target: { value: 'cash-method' },
    });
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Payment amount 1' }), {
      target: { value: '300' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Add payment entry' }));
    fireEvent.change(screen.getByRole('combobox', { name: 'Payment method 2' }), {
      target: { value: 'upi-method' },
    });
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Payment amount 2' }), {
      target: { value: '200' },
    });

    expect(screen.getAllByRole('alert').some((alert) => alert.textContent.includes(
      'Combined payment amount cannot exceed the outstanding balance'
    ))).toBe(true);
    fireEvent.click(screen.getByRole('button', { name: 'Collect mixed payment' }));

    await waitFor(() => expect(mocks.collectMixedAppointmentPayment).not.toHaveBeenCalled());
    expect(screen.getAllByRole('alert').some((alert) => alert.textContent.includes(
      'Combined payment amount cannot exceed the outstanding balance'
    ))).toBe(true);
  });
});
