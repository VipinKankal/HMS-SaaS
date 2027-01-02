import { it, vi, expect, describe, beforeEach } from 'vitest';

vi.mock('./doctorPortalGet.js', () => ({ doctorPortalGet: vi.fn() }));

import { doctorPortalGet } from './doctorPortalGet.js';
import { fetchDoctorPatientHistory } from './doctorPatientHistoryApi.js';

const response = (data, status = 200) => ({
  ok: status >= 200 && status < 300,
  status,
  json: async () => ({ data }),
});

describe('fetchDoctorPatientHistory', () => {
  beforeEach(() => vi.clearAllMocks());

  it('joins scoped visit, prescription, vital, lab order, result, and report data', async () => {
    const visit = { id: 'visit-1', patientId: 'patient-1', completedAt: '2025-04-26T10:30:00Z' };
    const order = { id: 'order-1', opdVisitId: 'visit-1', items: [{ id: 'item-1' }] };
    doctorPortalGet.mockImplementation(async (path) => {
      if (path.includes('/opd-visits?')) return response({ content: [visit] });
      if (path.includes('/lab-orders?')) return response({ content: [order] });
      if (path.includes('/vitals?')) return response({ content: [] });
      if (path.endsWith('/visit-1/consultations')) return response([{ chiefComplaint: 'Fever' }]);
      if (path.endsWith('/visit-1/prescriptions')) return response([{ id: 'rx-1' }]);
      if (path.endsWith('/lab-reports/order/order-1')) return response({ id: 'report-1' });
      if (path.endsWith('/lab-results/orders/order-1/results')) return response([{ id: 'result-1' }]);
      throw new Error(`Unexpected API request: ${path}`);
    });

    const { visits, labReportsError } = await fetchDoctorPatientHistory('patient-1');

    expect(visits).toHaveLength(1);
    expect(labReportsError).toBe('');
    expect(visits[0]).toMatchObject({
      ...visit,
      consultation: { chiefComplaint: 'Fever' },
      prescriptions: [{ id: 'rx-1' }],
      vitals: [],
      labOrders: [order],
      labReports: [{ order, report: { id: 'report-1' }, results: [{ id: 'result-1' }] }],
    });
    expect(doctorPortalGet).toHaveBeenCalledWith(
      '/api/v1/opd-visits?patientId=patient-1&page=0&size=100',
      { signal: undefined, cache: 'no-store' },
    );
  });

  it('allows a missing report record but still reports other history API errors', async () => {
    doctorPortalGet.mockImplementation(async (path) => {
      if (path.includes('/opd-visits?')) return response({ content: [{
        id: 'visit-1', patientId: 'patient-1',
      }] });
      if (path.includes('/lab-orders?')) return response({ content: [{
        id: 'order-1', opdVisitId: 'visit-1', items: [],
      }] });
      if (path.includes('/vitals?')) return response({ content: [] });
      if (path.endsWith('/visit-1/consultations') || path.endsWith('/visit-1/prescriptions')) {
        return response([]);
      }
      if (path.endsWith('/lab-reports/order/order-1')) return response(null, 404);
      if (path.endsWith('/lab-results/orders/order-1/results')) return response([]);
      throw new Error(`Unexpected API request: ${path}`);
    });
    await expect(fetchDoctorPatientHistory('patient-1')).resolves.toMatchObject({
      visits: [{ id: 'visit-1', labReports: [] }],
      labReportsError: '',
    });

    doctorPortalGet.mockImplementation(async (path) => {
      if (path.includes('/opd-visits?')) return response({ content: [{
        id: 'visit-1', patientId: 'patient-1',
      }] });
      if (path.includes('/lab-orders?')) return response({ content: [] });
      if (path.includes('/vitals?')) return response({ content: [] });
      return response({ message: 'Forbidden' }, 403);
    });
    await expect(fetchDoctorPatientHistory('patient-1')).rejects.toMatchObject({ status: 403 });
    await expect(fetchDoctorPatientHistory('')).rejects.toThrow('Patient ID is required');
  });

  it('keeps visit history and prescriptions when lab-result access is forbidden', async () => {
    const visit = { id: 'visit-1', patientId: 'patient-1', createdAt: '2025-04-26T10:30:00Z' };
    doctorPortalGet.mockImplementation(async (path) => {
      if (path.includes('/opd-visits?')) return response({ content: [visit] });
      if (path.includes('/lab-orders?')) return response({ content: [{
        id: 'order-1', opdVisitId: 'visit-1', items: [],
      }] });
      if (path.includes('/vitals?')) return response({ content: [] });
      if (path.endsWith('/visit-1/consultations')) return response([]);
      if (path.endsWith('/visit-1/prescriptions')) return response([{ id: 'rx-1' }]);
      if (path.endsWith('/lab-reports/order/order-1')) return response({ id: 'report-1' });
      if (path.endsWith('/lab-results/orders/order-1/results')) {
        return response({ message: 'Missing required permission: LAB_RESULT_VIEW' }, 403);
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    await expect(fetchDoctorPatientHistory('patient-1')).resolves.toMatchObject({
      visits: [{
        id: 'visit-1',
        prescriptions: [{ id: 'rx-1' }],
        labReports: [],
      }],
      labReportsError: 'permission',
    });
  });

  it('exposes linked appointment type fields for visit-history filtering', async () => {
    doctorPortalGet.mockImplementation(async (path) => {
      if (path.includes('/opd-visits?')) return response({ content: [{
        id: 'visit-1', patientId: 'patient-1', appointmentId: 'appointment-1',
      }] });
      if (path.includes('/vitals?') || path.includes('/lab-orders?')) return response({ content: [] });
      if (path.endsWith('/visit-1/consultations') || path.endsWith('/visit-1/prescriptions')) {
        return response([]);
      }
      if (path.endsWith('/appointments/appointment-1')) {
        return response({ type: 'FOLLOW_UP', appointmentTypeName: 'Follow up' });
      }
      throw new Error(`Unexpected API request: ${path}`);
    });

    await expect(fetchDoctorPatientHistory('patient-1')).resolves.toMatchObject({
      visits: [{
        appointmentType: 'FOLLOW_UP',
        appointmentTypeName: 'Follow up',
      }],
    });
  });

  it('fetches all pages of long patient histories', async () => {
    doctorPortalGet.mockImplementation(async (path) => {
      if (path.includes('/opd-visits?')) {
        return response({
          content: [{
            id: path.includes('page=1') ? 'visit-2' : 'visit-1',
            createdAt: path.includes('page=1') ? '2025-02-01T00:00:00Z' : '2025-01-01T00:00:00Z',
          }],
          totalPages: 2,
          totalElements: 2,
        });
      }
      if (path.includes('/lab-orders?') || path.includes('/vitals?')) {
        return response({ content: [], totalPages: 1, totalElements: 0 });
      }
      if (/\/visit-[12]\/(consultations|prescriptions)$/.test(path)) return response([]);
      throw new Error(`Unexpected API request: ${path}`);
    });

    const { visits } = await fetchDoctorPatientHistory('patient-1');

    expect(visits.map((visit) => visit.id)).toEqual(['visit-2', 'visit-1']);
    expect(doctorPortalGet).toHaveBeenCalledWith(
      '/api/v1/opd-visits?patientId=patient-1&page=1&size=100',
      { signal: undefined, cache: 'no-store' },
    );
  });
});
