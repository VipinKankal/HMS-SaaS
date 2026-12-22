import { it, vi, expect, describe, beforeEach } from 'vitest';

import { roleApiFetch } from '../../../../../services/roleApiClient';
import {
  fetchDepartments,
  createAppointment,
  fetchRefundMethods,
  fetchBookingDoctors,
  fetchAppointmentList,
  requestPatientRefund,
  fetchAppointmentTypes,
  fetchPatientReceiptPdf,
  fetchAppointmentDetails,
  fetchPatientRefundReceipt,
  collectAppointmentPayment,
  fetchPatientRefundReceiptPdf,
  fetchPatientCollectionReceipt,
  fetchPatientReceiptForPayment,
  fetchAppointmentBookingContext,
  fetchAppointmentPaymentHistory,
  collectMixedAppointmentPayment,
  fetchPatientCollectionReceiptPdf,
} from './appointmentApi';

vi.mock('../../../../../services/roleApiClient', () => ({
  roleApiFetch: vi.fn(),
}));

describe('appointment API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('forwards an abort signal to the appointment list request', async () => {
    const controller = new AbortController();
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: { content: [] } }),
    });
    await fetchAppointmentList({ size: 10, signal: controller.signal });

    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/appointments?page=0&size=10',
      { method: 'GET', signal: controller.signal }
    );
  });

  it('forwards abort signals to the booking form catalogs', async () => {
    const controller = new AbortController();
    roleApiFetch
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({
          data: [{ id: '4c4a0000-0000-4000-8000-000000000001', name: 'Cardiology' }],
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({ data: { content: [] } }),
      });

    await fetchDepartments({ signal: controller.signal });
    await fetchAppointmentTypes({ signal: controller.signal });

    expect(roleApiFetch).toHaveBeenNthCalledWith(
      1,
      'RECEPTIONIST',
      '/api/v1/departments/booking-options',
      expect.objectContaining({ signal: controller.signal })
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      2,
      'RECEPTIONIST',
      '/api/v1/appointment-types?status=ACTIVE&page=0&size=100',
      expect.objectContaining({ signal: controller.signal })
    );
  });

  it('submits appointment data through the receptionist role API without a client booking timestamp', async () => {
    const payload = {
      patientId: 'patient-1',
      departmentId: 'department-1',
      doctorId: 'doctor-1',
      appointmentTypeId: 'type-1',
      appointmentDate: '2026-12-11',
      appointmentTime: '09:30',
      consultationMode: 'Hospital Visit',
      reason: null,
      notes: null,
    };
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => ({ data: { id: 'appointment-1' } }),
    });

    await createAppointment(payload);

    expect(roleApiFetch).toHaveBeenCalledWith('RECEPTIONIST', '/api/v1/appointments', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    expect(JSON.parse(roleApiFetch.mock.calls[0][2].body)).not.toHaveProperty('bookedAt');
  });

  it('loads the branch timezone and local appointment date/time defaults', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({
        data: {
          timezone: 'Asia/Kolkata',
          currentDate: '2026-12-10',
          currentTime: '09:30:00',
        },
      }),
    });

    await expect(fetchAppointmentBookingContext()).resolves.toEqual({
      timezone: 'Asia/Kolkata',
      currentDate: '2026-12-10',
      currentTime: '09:30:00',
    });
    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/appointments/context/booking',
      { method: 'GET' }
    );
  });

  it('loads scoped appointment billing details and payment history', async () => {
    roleApiFetch
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({ data: { id: 'appointment-1', patientBillId: 'bill-1' } }),
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({ data: [{ paymentId: 'payment-1', receiptNumber: 'RCP-1' }] }),
      });

    await expect(fetchAppointmentDetails('appointment-1')).resolves.toEqual({
      id: 'appointment-1',
      patientBillId: 'bill-1',
    });
    await expect(fetchAppointmentPaymentHistory('appointment-1')).resolves.toEqual([
      { paymentId: 'payment-1', receiptNumber: 'RCP-1' },
    ]);
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      1,
      'RECEPTIONIST',
      '/api/v1/appointments/appointment-1',
      { method: 'GET' }
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      2,
      'RECEPTIONIST',
      '/api/v1/appointments/appointment-1/payments',
      { method: 'GET' }
    );
  });

  it('collects an appointment payment with the idempotency key', async () => {
    const payload = {
      paymentMethodId: 'method-1',
      amount: 125,
      currencyCode: 'INR',
      referenceNumber: 'UPI-REF-1',
    };
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => ({ data: { id: 'payment-1' } }),
    });

    await collectAppointmentPayment('appointment-1', payload, 'attempt-1');

    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/appointments/appointment-1/payments',
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Idempotency-Key': 'attempt-1',
        },
        body: JSON.stringify(payload),
      }
    );
  });

  it('loads active refund methods for the appointment refund request form', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: { content: [{ id: 'refund-method-1', status: 'ACTIVE' }] } }),
    });

    await expect(fetchRefundMethods()).resolves.toEqual([
      { id: 'refund-method-1', status: 'ACTIVE' },
    ]);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/refund-methods?status=ACTIVE&page=0&size=100',
      { method: 'GET' }
    );
  });

  it('submits refund requests with an idempotency key', async () => {
    const payload = {
      patientPaymentId: 'payment-1',
      refundMethodId: 'refund-method-1',
      amount: '25.00',
      reason: 'Duplicate collection',
    };
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => ({ data: { id: 'refund-1', status: 'REQUESTED' } }),
    });

    await expect(requestPatientRefund(payload, 'refund-attempt-1')).resolves.toEqual({
      id: 'refund-1',
      status: 'REQUESTED',
    });
    expect(roleApiFetch).toHaveBeenCalledWith('RECEPTIONIST', '/api/v1/patient-refunds', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Idempotency-Key': 'refund-attempt-1',
      },
      body: JSON.stringify(payload),
    });
  });

  it('loads the authorized refund receipt record', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: { refundReceiptNumber: 'RFR-1' } }),
    });
    await expect(fetchPatientRefundReceipt('refund-1')).resolves.toEqual({
      refundReceiptNumber: 'RFR-1',
    });
    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/patient-refunds/refund-1/receipt',
      { method: 'GET' }
    );
  });

  it('loads a payment receipt by payment ID and downloads its PDF response', async () => {
    const blob = new Blob(['%PDF-1.7'], { type: 'application/pdf' });
    roleApiFetch
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({ data: { id: 'receipt-1', receiptNumber: 'RCP-1' } }),
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        headers: new Headers({
          'Content-Type': 'application/pdf',
          'Content-Disposition': 'attachment; filename="RCP-1.pdf"',
        }),
        blob: async () => blob,
      });

    await expect(fetchPatientReceiptForPayment('payment-1')).resolves.toEqual({
      id: 'receipt-1',
      receiptNumber: 'RCP-1',
    });
    await expect(fetchPatientReceiptPdf('receipt-1', { download: true })).resolves.toEqual({
      blob,
      fileName: 'RCP-1.pdf',
    });
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      1,
      'RECEPTIONIST',
      '/api/v1/patient-receipts/payment/payment-1',
      { method: 'GET' }
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      2,
      'RECEPTIONIST',
      '/api/v1/patient-receipts/receipt-1/pdf?download=true',
      { method: 'GET' }
    );
  });

  it('loads the consolidated collection receipt and requests its PDF separately', async () => {
    const blob = new Blob(['%PDF-1.7'], { type: 'application/pdf' });
    roleApiFetch
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({ data: { collectionId: 'collection-1', tenders: [] } }),
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        headers: new Headers({
          'Content-Type': 'application/pdf',
          'Content-Disposition': 'attachment; filename="collection-collection-1.pdf"',
        }),
        blob: async () => blob,
      });

    await expect(fetchPatientCollectionReceipt('collection-1')).resolves.toEqual({
      collectionId: 'collection-1',
      tenders: [],
    });
    await expect(fetchPatientCollectionReceiptPdf('collection-1', { download: true })).resolves.toEqual({
      blob,
      fileName: 'collection-collection-1.pdf',
    });
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      1,
      'RECEPTIONIST',
      '/api/v1/patient-receipts/collection/collection-1',
      { method: 'GET' }
    );
    expect(roleApiFetch).toHaveBeenNthCalledWith(
      2,
      'RECEPTIONIST',
      '/api/v1/patient-receipts/collection/collection-1/pdf?download=true',
      { method: 'GET' }
    );
  });

  it('requests an authorized refund receipt PDF with a download disposition', async () => {
    const blob = new Blob(['%PDF-1.7'], { type: 'application/pdf' });
    roleApiFetch.mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: new Headers({
        'Content-Type': 'application/pdf',
        'Content-Disposition': 'attachment; filename="RFR-1.pdf"',
      }),
      blob: async () => blob,
    });
    await expect(fetchPatientRefundReceiptPdf('refund-1', { download: true })).resolves.toEqual({
      blob,
      fileName: 'RFR-1.pdf',
    });
    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/patient-refunds/refund-1/receipt/pdf?download=true',
      { method: 'GET' }
    );
  });

  it('collects mixed appointment tenders as one idempotent request', async () => {
    const payload = {
      currencyCode: 'INR',
      entries: [
        { paymentMethodId: 'cash-method', amount: 200, referenceNumber: null },
        { paymentMethodId: 'upi-method', amount: 100, referenceNumber: 'UPI-REF-1' },
      ],
    };
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => ({ data: { collectionId: 'collection-1' } }),
    });

    await expect(collectMixedAppointmentPayment(
      'appointment-1', payload, 'mixed-attempt-1'
    )).resolves.toEqual({ collectionId: 'collection-1' });

    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/appointments/appointment-1/payments/mixed',
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Idempotency-Key': 'mixed-attempt-1',
        },
        body: JSON.stringify(payload),
      }
    );
  });

  it('loads appointment departments from the backend doctor-assignment directory', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: [{
        departmentId: '4c4a0000-0000-4000-8000-000000000001',
        departmentName: 'Cardiology',
      }] }),
    });

    await expect(fetchDepartments()).resolves.toEqual([{
        departmentId: '4c4a0000-0000-4000-8000-000000000001',
        departmentName: 'Cardiology',
        id: '4c4a0000-0000-4000-8000-000000000001',
        name: 'Cardiology',
      }]);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/departments/booking-options',
      { method: 'GET' }
    );
  });

  it('loads booking doctors only for the selected department through the receptionist API', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: [{ doctorId: 'doctor-1', firstName: 'Aniket' }] }),
    });

    await expect(fetchBookingDoctors('4c4a0000-0000-4000-8000-000000000001')).resolves.toEqual([
      { doctorId: 'doctor-1', firstName: 'Aniket' },
    ]);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'RECEPTIONIST',
      '/api/v1/doctors/booking-options?departmentId=4c4a0000-0000-4000-8000-000000000001',
      { method: 'GET' }
    );
  });

  it('rejects doctor lookup without a department instead of issuing an unfiltered request', async () => {
    await expect(fetchBookingDoctors('')).rejects.toThrow(
      'Select a valid department before loading doctors.'
    );
    expect(roleApiFetch).not.toHaveBeenCalled();
  });

  it('rejects a department name or malformed id before calling the doctor API', async () => {
    await expect(fetchBookingDoctors('Cardiology')).rejects.toThrow(
      'Select a valid department before loading doctors.'
    );
    expect(roleApiFetch).not.toHaveBeenCalled();
  });

  it('surfaces doctor directory request failures', async () => {
    roleApiFetch.mockResolvedValue({
      ok: false,
      status: 503,
      json: async () => ({ message: 'Doctor directory unavailable' }),
    });

    await expect(fetchBookingDoctors('4c4a0000-0000-4000-8000-000000000001')).rejects.toThrow(
      'Doctor directory unavailable'
    );
  });

  it('rejects Department Master rows without a valid backend UUID', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ data: { content: [{ name: 'Cardiology' }] } }),
    });

    await expect(fetchDepartments()).rejects.toThrow(
      'Department list contains an invalid department record.'
    );
  });
});
