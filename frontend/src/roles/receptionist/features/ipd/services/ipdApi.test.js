import { it, vi, expect, describe, afterEach } from 'vitest';

import { apiFetch } from '../../../../../services/apiClient';
import { getSessionManager } from '../../../../../services/sessionManager';
import {
  fetchRoom,
  transferBed,
  fetchAllAdmissions,
  fetchAvailableBeds,
  fetchAdmissionsPage,
  fetchEligibleDoctors,
  fetchBedTransferHistory,
  fetchAdmissionBedStayRates,
  fetchAdmissionBillingLedger,
  fetchAdmissionBillingPreview,
  fetchAdmissionBillingReconciliation,
} from './ipdApi';

const { sessionApiFetch } = vi.hoisted(() => ({
  sessionApiFetch: vi.fn(),
}));

vi.mock('../../../../../services/apiClient', () => ({
  apiFetch: vi.fn(),
}));
vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: vi.fn(() => ({ apiFetch: sessionApiFetch })),
}));

function response(data) {
  return {
    ok: true,
    status: 200,
    json: async () => ({ data }),
  };
}

describe('IPD census API pagination', () => {
  afterEach(() => {
    vi.clearAllMocks();
  });

  it('loads the admission billing ledger for financial verification', async () => {
    apiFetch.mockResolvedValue(response({
      items: [],
      unappliedDeposit: 500,
      payments: [{ amount: 400, status: 'VERIFIED' }],
      refunds: [],
    }));

    const ledger = await fetchAdmissionBillingLedger('admission-1');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions/admission-1/billing/ledger',
      expect.any(Object),
    );
    expect(ledger.payments).toEqual([{ amount: 400, status: 'VERIFIED' }]);
  });

  it('preserves the backend financial-review error code for bed stay rate failures', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      status: 400,
      json: async () => ({
        success: false,
        error: {
          code: 'IPD_BILLING_REVIEW_REQUIRED',
          message: 'Posted charge does not match its bed allocation; financial review is required',
        },
      }),
    });

    await expect(fetchAdmissionBedStayRates('admission-1')).rejects.toMatchObject({
      code: 'IPD_BILLING_REVIEW_REQUIRED',
      message: 'Posted charge does not match its bed allocation; financial review is required',
    });
  });

  it('loads IPD bill reconciliation for transfer payment', async () => {
    apiFetch.mockResolvedValue(response({
      bills: [{ id: 'bill-1', status: 'ISSUED', outstanding_amount: 750 }],
      outstanding: 750,
      currencyCode: 'INR',
    }));

    const reconciliation = await fetchAdmissionBillingReconciliation('admission-1');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions/admission-1/billing/reconciliation',
      expect.any(Object),
    );
    expect(reconciliation.bills[0].outstanding_amount).toBe(750);
    expect(reconciliation.currencyCode).toBe('INR');
  });

  it('sends the mandatory payment choice with the transfer request', async () => {
    sessionApiFetch.mockResolvedValue(response({ id: 'assignment-next' }));

    await transferBed('admission-1', {
      bedId: 'bed-next',
      reason: 'Clinical requirement',
      paymentChoice: 'PAY_NOW',
    }, 'RECEPTIONIST');

    expect(sessionApiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions/admission-1/bed-transfer',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({
          bedId: 'bed-next',
          reason: 'Clinical requirement',
          paymentChoice: 'PAY_NOW',
        }),
      }),
    );
  });

  it('loads the running IPD billing preview', async () => {
    apiFetch.mockResolvedValue(response({
      finalCalculation: false,
      postedIpdCharges: 500,
      estimatedUnpostedOccupancyCharges: 250,
      successfullyAllocatedPayments: 100,
    }));

    const preview = await fetchAdmissionBillingPreview('admission-1');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions/admission-1/billing/preview',
      expect.any(Object),
    );
    expect(preview.estimatedUnpostedOccupancyCharges).toBe(250);
  });

  it('loads every admission page and retains the backend total', async () => {
    apiFetch
      .mockResolvedValueOnce(response({
        content: [{ id: 'admission-1' }],
        totalElements: 2,
        totalPages: 2,
      }))
      .mockResolvedValueOnce(response({
        content: [{ id: 'admission-2' }],
        totalElements: 2,
        totalPages: 2,
      }));

    const result = await fetchAllAdmissions();

    expect(apiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/admissions?page=0&size=100&status=ADMITTED',
      expect.any(Object),
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/admissions?page=1&size=100&status=ADMITTED',
      expect.any(Object),
    );
    expect(result).toEqual({
      content: [{ id: 'admission-1' }, { id: 'admission-2' }],
      totalElements: 2,
      totalPages: 2,
    });
  });

  it('loads discharged admissions using the backend status filter', async () => {
    apiFetch.mockResolvedValue(response({
      content: [{ id: 'admission-discharged', status: 'DISCHARGED' }],
      totalElements: 1,
      totalPages: 1,
    }));

    const result = await fetchAllAdmissions(undefined, 'DISCHARGED');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions?page=0&size=100&status=DISCHARGED',
      expect.any(Object),
    );
    expect(result.content).toEqual([{ id: 'admission-discharged', status: 'DISCHARGED' }]);
  });

  it('uses the explicitly selected session for role-specific requests', async () => {
    sessionApiFetch.mockResolvedValue(response({
      content: [],
      totalElements: 0,
      totalPages: 0,
    }));

    await fetchAdmissionsPage(
      { status: 'ADMITTED', page: 0, size: 1 },
      'HOSPITAL_ADMIN',
    );

    expect(getSessionManager).toHaveBeenCalledWith('HOSPITAL_ADMIN');
    expect(sessionApiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions?page=0&size=1&status=ADMITTED',
      expect.any(Object),
    );
    expect(apiFetch).not.toHaveBeenCalled();
  });

  it('forwards an abort signal to paginated admissions requests', async () => {
    const controller = new AbortController();
    apiFetch.mockResolvedValue(response({
      content: [],
      totalElements: 0,
      totalPages: 0,
    }));

    await fetchAdmissionsPage(
      { status: 'ADMITTED', page: 0, size: 1 },
      undefined,
      { signal: controller.signal },
    );

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions?page=0&size=1&status=ADMITTED',
      expect.objectContaining({ signal: controller.signal }),
    );
  });

  it('shares in-flight admission lists without letting one caller cancel another', async () => {
    const firstController = new AbortController();
    const secondController = new AbortController();
    let resolveRequest;
    sessionApiFetch.mockImplementationOnce(
      () => new Promise((resolve) => {
        resolveRequest = resolve;
      })
    );

    const firstRequest = fetchAllAdmissions('RECEPTIONIST', 'ADMITTED', {
      signal: firstController.signal,
    });
    const secondRequest = fetchAllAdmissions('RECEPTIONIST', 'ADMITTED', {
      signal: secondController.signal,
    });
    const requestSignal = sessionApiFetch.mock.calls[0][1].signal;

    expect(sessionApiFetch).toHaveBeenCalledOnce();
    firstController.abort();
    await expect(firstRequest).rejects.toMatchObject({ name: 'AbortError' });
    expect(requestSignal.aborted).toBe(false);

    resolveRequest(response({ content: [], totalElements: 0, totalPages: 1 }));
    await expect(secondRequest).resolves.toEqual({
      content: [],
      totalElements: 0,
      totalPages: 1,
    });
  });

  it('rejects a response without pagination metadata', async () => {
    apiFetch.mockResolvedValue(response({ content: [] }));

    await expect(fetchAdmissionsPage()).rejects.toThrow(
      'The IPD census response has invalid pagination metadata.',
    );
  });

  it('loads all available-bed pages through the explicitly selected session', async () => {
    const controller = new AbortController();
    sessionApiFetch
      .mockResolvedValueOnce(response({
        content: [{ id: 'bed-1', status: 'AVAILABLE' }],
        totalElements: 2,
        totalPages: 2,
      }))
      .mockResolvedValueOnce(response({
        content: [{ id: 'bed-2', status: 'AVAILABLE' }],
        totalElements: 2,
        totalPages: 2,
      }));

    await expect(fetchAvailableBeds('RECEPTIONIST', { signal: controller.signal })).resolves.toEqual([
      { id: 'bed-1', status: 'AVAILABLE' },
      { id: 'bed-2', status: 'AVAILABLE' },
    ]);

    expect(sessionApiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/beds/available?page=0&size=100',
      expect.objectContaining({ signal: controller.signal }),
    );
    expect(sessionApiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/beds/available?page=1&size=100',
      expect.objectContaining({ signal: controller.signal }),
    );
  });

  it('loads eligible doctors using the current role session', async () => {
    const controller = new AbortController();
    const doctors = [{ doctorId: 'doctor-1', firstName: 'Asha' }];
    sessionApiFetch.mockResolvedValue(response(doctors));

    await expect(fetchEligibleDoctors('HOSPITAL_ADMIN', { signal: controller.signal })).resolves.toEqual(doctors);

    expect(getSessionManager).toHaveBeenCalledWith('HOSPITAL_ADMIN');
    expect(sessionApiFetch).toHaveBeenCalledWith(
      '/api/v1/doctors/booking-options',
      expect.objectContaining({ signal: controller.signal }),
    );
  });

  it('loads current room details using the current role session', async () => {
    sessionApiFetch.mockResolvedValue(response({ id: 'room-1', roomType: 'GENERAL' }));

    await expect(fetchRoom('room-1', 'RECEPTIONIST')).resolves.toEqual({
      id: 'room-1',
      roomType: 'GENERAL',
    });

    expect(getSessionManager).toHaveBeenCalledWith('RECEPTIONIST');
    expect(sessionApiFetch).toHaveBeenCalledWith(
      '/api/v1/rooms/room-1',
      expect.any(Object),
    );
  });

  it('loads transfer history for an admission', async () => {
    const history = [{ transferredAt: '2026-12-20T08:00:00Z' }];
    apiFetch.mockResolvedValue(response(history));

    await expect(fetchBedTransferHistory('admission-1')).resolves.toEqual(history);

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/admissions/admission-1/bed-transfer-history',
      expect.any(Object),
    );
  });

  it('rejects malformed transfer-history responses', async () => {
    apiFetch.mockResolvedValue(response({ content: [] }));

    await expect(fetchBedTransferHistory('admission-1')).rejects.toThrow(
      'The bed transfer history response is invalid.',
    );
  });
});
