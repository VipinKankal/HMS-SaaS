import { it, vi, expect, describe, beforeEach } from 'vitest';

const mocks = vi.hoisted(() => ({
  apiFetch: vi.fn(),
}));

vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: () => ({ apiFetch: mocks.apiFetch }),
}));

import { fetchBillingRecords, fetchPatientRefunds, fetchPatientPayments } from './billingApi';

describe('fetchBillingRecords', () => {
  beforeEach(() => {
    vi.clearAllMocks();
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
});

describe('patient payment and refund lookup', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads all pages for the selected patient', async () => {
    mocks.apiFetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: { content: [{ id: 'payment-1' }], totalPages: 1 } }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: { content: [{ id: 'refund-1' }], totalPages: 1 } }),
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
        json: async () => ({ success: true, data: { content: [{ id: 'payment-1' }], totalPages: 1 } }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: { content: [{ id: 'refund-1' }], totalPages: 1 } }),
      });

    await expect(fetchPatientPayments()).resolves.toEqual([{ id: 'payment-1' }]);
    await expect(fetchPatientRefunds()).resolves.toEqual([{ id: 'refund-1' }]);
    expect(mocks.apiFetch.mock.calls.map(([path]) => path)).toEqual([
      '/api/v1/patient-payments?page=0&size=100',
      '/api/v1/patient-refunds?page=0&size=100',
    ]);
  });
});
