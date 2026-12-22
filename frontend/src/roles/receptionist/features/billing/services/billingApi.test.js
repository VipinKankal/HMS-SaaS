import { it, vi, expect, describe, beforeEach } from 'vitest';

const mocks = vi.hoisted(() => ({
  apiFetch: vi.fn(),
}));

vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: () => ({ apiFetch: mocks.apiFetch }),
}));

import {
  fetchPatientBill,
  fetchPatientBills,
  fetchPatientCharges,
  fetchBillingRecords,
  fetchPatientRefunds,
  fetchPatientPayments,
  recordPatientPayment,
  postAdmissionAccruedCharges,
  fetchPatientFinancialSummary,
  fetchPatientReceiptByPayment,
} from './billingApi';

describe('fetchBillingRecords', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe('fetchPatientBill', () => {
    beforeEach(() => {
      vi.clearAllMocks();
    });

    it('fetches the backend patient-wide financial summary', async () => {
      const summary = { patientId: 'patient 1', totalBill: 100 };
      mocks.apiFetch.mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: summary }),
      });

      await expect(fetchPatientFinancialSummary('patient 1')).resolves.toEqual(summary);
      expect(mocks.apiFetch.mock.calls[0][0])
        .toBe('/api/v1/patients/patient%201/financial-summary');
      expect(() => fetchPatientFinancialSummary('')).toThrow('A patient is required');
    });

    it('fetches every patient invoice page for a booking baseline', async () => {
      mocks.apiFetch
        .mockResolvedValueOnce({
          ok: true,
          json: async () => ({
            success: true,
            data: { content: [{ id: 'bill-1' }], totalPages: 2 },
          }),
        })
        .mockResolvedValueOnce({
          ok: true,
          json: async () => ({
            success: true,
            data: { content: [{ id: 'bill-2' }], totalPages: 2 },
          }),
        });

      await expect(fetchPatientBills('patient-1')).resolves.toEqual([
        { id: 'bill-1' },
        { id: 'bill-2' },
      ]);
      expect(mocks.apiFetch.mock.calls.map(([path]) => path)).toEqual([
        '/api/v1/patient-bills?patientId=patient-1&page=0&size=100',
        '/api/v1/patient-bills?patientId=patient-1&page=1&size=100',
      ]);
    });

    it('loads the exact invoice linked to a clinical order', async () => {
      mocks.apiFetch.mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: { id: 'bill-1', patientId: 'patient-1' } }),
      });

      await expect(fetchPatientBill('bill-1')).resolves.toEqual({
        id: 'bill-1',
        patientId: 'patient-1',
      });
      expect(mocks.apiFetch.mock.calls[0][0]).toBe('/api/v1/patient-bills/bill-1');
    });
  });

  it('fetches all bill pages before returning records for patient summaries', async () => {
    mocks.apiFetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: { content: [{ id: 'bill-1' }], totalPages: 2 } }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: { content: [{ id: 'bill-2' }], totalPages: 2 } }),
      });

    await expect(fetchBillingRecords()).resolves.toEqual([{ id: 'bill-1' }, { id: 'bill-2' }]);
    expect(mocks.apiFetch.mock.calls.map(([path]) => path)).toEqual([
      '/api/v1/patient-bills?page=0&size=100',
      '/api/v1/patient-bills?page=1&size=100',
    ]);
  });

  it('forwards an abort signal to paginated bill requests', async () => {
    const controller = new AbortController();
    mocks.apiFetch.mockResolvedValueOnce({
      ok: true,
      json: async () => ({ success: true, data: { content: [], totalPages: 1 } }),
    });

    await fetchBillingRecords({ signal: controller.signal });

    expect(mocks.apiFetch).toHaveBeenCalledWith(
      '/api/v1/patient-bills?page=0&size=100',
      expect.objectContaining({ signal: controller.signal })
    );
  });
});

describe('patient charge lookup', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads all charge pages for the selected patient', async () => {
    mocks.apiFetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          success: true,
          data: { content: [{ id: 'charge-1' }], totalPages: 2 },
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          success: true,
          data: { content: [{ id: 'charge-2' }], totalPages: 2 },
        }),
      });

    await expect(fetchPatientCharges('patient-1')).resolves.toEqual([
      { id: 'charge-1' },
      { id: 'charge-2' },
    ]);
    expect(mocks.apiFetch.mock.calls.map(([path]) => path)).toEqual([
      '/api/v1/patient-charges?patientId=patient-1&page=0&size=100',
      '/api/v1/patient-charges?patientId=patient-1&page=1&size=100',
    ]);
  });
});

describe('patient payment and refund lookup', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads all pages for the selected patient', async () => {
    mocks.apiFetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          success: true,
          data: { content: [{ id: 'payment-1' }], totalPages: 1 },
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          success: true,
          data: { content: [{ id: 'refund-1' }], totalPages: 1 },
        }),
      });

    await expect(fetchPatientPayments('patient-1')).resolves.toEqual([{ id: 'payment-1' }]);
    await expect(fetchPatientRefunds('patient-1')).resolves.toEqual([{ id: 'refund-1' }]);
    expect(mocks.apiFetch.mock.calls.map(([path]) => path)).toEqual([
      '/api/v1/patient-payments?patientId=patient-1&page=0&size=100',
      '/api/v1/patient-refunds?patientId=patient-1&page=0&size=100',
    ]);
  });

  it('loads all pages of payments and refunds without a patient filter for billing activity', async () => {
    mocks.apiFetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          success: true,
          data: { content: [{ id: 'payment-1' }], totalPages: 1 },
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          success: true,
          data: { content: [{ id: 'refund-1' }], totalPages: 1 },
        }),
      });

    await expect(fetchPatientPayments()).resolves.toEqual([{ id: 'payment-1' }]);
    await expect(fetchPatientRefunds()).resolves.toEqual([{ id: 'refund-1' }]);
    expect(mocks.apiFetch.mock.calls.map(([path]) => path)).toEqual([
      '/api/v1/patient-payments?page=0&size=100',
      '/api/v1/patient-refunds?page=0&size=100',
    ]);
  });
});

describe('payment receipt lookup', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe('record patient payment', () => {
    beforeEach(() => {
      vi.clearAllMocks();
    });

    it('uses the existing bill payment endpoint and idempotency key', async () => {
      mocks.apiFetch.mockResolvedValue({
        ok: true,
        json: async () => ({ success: true, data: { id: 'payment-1', status: 'SUCCESS' } }),
      });

      await expect(
        recordPatientPayment(
          'bill-1',
          {
            paymentMethodId: 'method-1',
            amount: 250,
            currencyCode: 'INR',
            referenceNumber: null,
          },
          'transfer-payment-attempt-1'
        )
      ).resolves.toEqual({
        id: 'payment-1',
        status: 'SUCCESS',
      });

      expect(mocks.apiFetch).toHaveBeenCalledWith(
        '/api/v1/patient-bills/bill-1/payments',
        expect.objectContaining({
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'Idempotency-Key': 'transfer-payment-attempt-1',
          },
          body: JSON.stringify({
            paymentMethodId: 'method-1',
            amount: 250,
            currencyCode: 'INR',
            referenceNumber: null,
          }),
        })
      );
    });
  });

  it('loads the actual receipt for a recorded payment', async () => {
    mocks.apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: { receiptNumber: 'RCP-001' } }),
    });

    await expect(fetchPatientReceiptByPayment('payment-1')).resolves.toEqual({
      receiptNumber: 'RCP-001',
    });
    expect(mocks.apiFetch).toHaveBeenCalledWith(
      '/api/v1/patient-receipts/payment/payment-1',
      expect.any(Object)
    );
  });
});

describe('IPD accrued charge posting', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('posts accrued charges for an admission and returns the refreshed bill', async () => {
    const result = { billId: 'bill-1', balanceDue: 1200 };
    mocks.apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: result }),
    });

    await expect(postAdmissionAccruedCharges('admission-1')).resolves.toEqual(result);
    expect(mocks.apiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions/admission-1/billing/accrue',
      expect.objectContaining({ method: 'POST' })
    );
  });
});
