import { it, vi, expect, describe, afterEach } from 'vitest';

import { apiFetch } from '../../../../../services/apiClient';
import { getSessionManager } from '../../../../../services/sessionManager';
import {
  fetchRoom,
  fetchAllAdmissions,
  fetchAvailableBeds,
  fetchAdmissionsPage,
  fetchEligibleDoctors,
  fetchAdmissionBillingLedger,
  fetchAdmissionBillingPreview,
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

  it('rejects a response without pagination metadata', async () => {
    apiFetch.mockResolvedValue(response({ content: [] }));

    await expect(fetchAdmissionsPage()).rejects.toThrow(
      'The IPD census response has invalid pagination metadata.',
    );
  });

  it('loads all available-bed pages through the explicitly selected session', async () => {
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

    await expect(fetchAvailableBeds('RECEPTIONIST')).resolves.toEqual([
      { id: 'bed-1', status: 'AVAILABLE' },
      { id: 'bed-2', status: 'AVAILABLE' },
    ]);

    expect(sessionApiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/beds/available?page=0&size=100',
      expect.any(Object),
    );
    expect(sessionApiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/beds/available?page=1&size=100',
      expect.any(Object),
    );
  });

  it('loads eligible doctors using the current role session', async () => {
    const doctors = [{ doctorId: 'doctor-1', firstName: 'Asha' }];
    sessionApiFetch.mockResolvedValue(response(doctors));

    await expect(fetchEligibleDoctors('HOSPITAL_ADMIN')).resolves.toEqual(doctors);

    expect(getSessionManager).toHaveBeenCalledWith('HOSPITAL_ADMIN');
    expect(sessionApiFetch).toHaveBeenCalledWith(
      '/api/v1/doctors/booking-options',
      expect.any(Object),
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
});
