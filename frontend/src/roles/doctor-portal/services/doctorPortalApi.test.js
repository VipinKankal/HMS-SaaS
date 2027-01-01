import { it, vi, expect, describe, beforeEach } from 'vitest';

vi.mock('../../../services/roleApiClient.js', () => ({
  roleApiFetch: vi.fn(),
}));

import { roleApiFetch } from '../../../services/roleApiClient.js';
import {
  fetchDoctorProfile,
  fetchDoctorPatientsPage,
  fetchDoctorDiagnosticsPage,
  recordDoctorDiagnosticView,
  fetchDoctorDashboardSummary,
} from './doctorPortalApi.js';

describe('doctor portal API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe('fetchDoctorProfile', () => {
    it('returns the authenticated doctor profile from the current-user endpoint', async () => {
      roleApiFetch.mockResolvedValue({
        ok: true,
        json: async () => ({
          success: true,
          data: { fullName: 'Dr. Aniket Kankal', department: 'Cardiology' },
        }),
      });
      await expect(fetchDoctorProfile()).resolves.toEqual({
        fullName: 'Dr. Aniket Kankal',
        department: 'Cardiology',
      });
      expect(roleApiFetch).toHaveBeenCalledWith('DOCTOR', '/api/v1/me/profile');
    });
  });

  it('fetches unpaged dashboard totals and branch timezone', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          assignedPatients: 12,
          appointments: 140,
          pendingConsults: 4,
          completedToday: 3,
          timeZone: 'Asia/Kolkata',
        },
      }),
    });

    await expect(fetchDoctorDashboardSummary()).resolves.toMatchObject({
      appointments: 140,
      completedToday: 3,
      timeZone: 'Asia/Kolkata',
    });
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/portal/summary',
      { cache: 'no-store' },
    );
  });

  it('requests the server-paginated assigned patient list', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          content: [{ id: 'UHID-1', patientId: 'patient-1', name: 'Patient One' }],
          page: 0,
          size: 7,
          totalElements: 9,
          totalPages: 2,
        },
      }),
    });

    await expect(fetchDoctorPatientsPage({ page: 1, size: 7, query: 'Patient One' }))
      .resolves.toMatchObject({ totalElements: 9, totalPages: 2 });
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/portal/patients?page=0&size=7&q=Patient+One',
    );
  });

  it('sends the selected patient filter to the server page query', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: { content: [], page: 0, size: 7, totalElements: 0, totalPages: 0 },
      }),
    });

    await fetchDoctorPatientsPage({ page: 1, status: 'FOLLOW_UP_DUE' });

    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/portal/patients?page=0&size=7&status=FOLLOW_UP_DUE',
    );
  });

  it('maps patient-grouped diagnostics and sends enum-cased filters', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          resultPermissionGranted: true,
          page: {
            content: [{
              id: 'patient-1',
              patientId: 'patient-1',
              patientName: 'Patient One',
              patientMrn: 'UHID-1',
              patientAge: 38,
              patientGender: 'Female',
              latestTest: 'Complete Blood Count',
              department: 'PATHOLOGY',
              latestResult: 'Normal',
              status: 'Completed',
              latestReportDate: '2025-04-26T00:00:00Z',
              recordCount: 4,
              reportCount: 3,
              reportId: 'report-1',
              orderId: 'order-1',
              orderingDoctorId: 'doctor-2',
              orderingDoctorName: 'Dr. Other',
              crossDoctor: true,
            }],
            page: 0,
            size: 7,
            totalElements: 1,
            totalPages: 1,
          },
        },
      }),
    });

    const result = await fetchDoctorDiagnosticsPage({ page: 1, department: 'Pathology' });

    expect(result.content[0]).toMatchObject({
      id: 'patient-1',
      name: 'Complete Blood Count',
      latestTest: 'Complete Blood Count',
      recordCount: 4,
      reportCount: 3,
      department: 'PATHOLOGY',
      reportId: 'report-1',
      orderId: 'order-1',
      crossDoctor: true,
      orderingDoctorName: 'Dr. Other',
      patient: { id: 'UHID-1', name: 'Patient One' },
    });
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/portal/diagnostics?page=0&size=7&department=PATHOLOGY&scope=MY_PATIENTS',
      { cache: 'no-store' },
    );
  });

  it('posts cross-doctor report context for access auditing', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: null }),
    });

    await recordDoctorDiagnosticView({
      patientId: 'patient-1',
      reportId: 'report-1',
      orderId: 'order-1',
      department: 'RADIOLOGY',
    });

    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/portal/diagnostics/view',
      {
        method: 'POST',
        body: JSON.stringify({
          patientId: 'patient-1',
          reportId: 'report-1',
          orderId: 'order-1',
          department: 'RADIOLOGY',
        }),
      },
    );
  });

  it('sends the selected All Branch scope instead of using the default', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          resultPermissionGranted: false,
          page: { content: [], page: 0, size: 7, totalElements: 0, totalPages: 0 },
        },
      }),
    });

    const result = await fetchDoctorDiagnosticsPage({ scope: 'ALL_BRANCH' });

    expect(result.resultPermissionGranted).toBe(false);
    expect(roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/portal/diagnostics?page=0&size=7&scope=ALL_BRANCH',
      { cache: 'no-store' },
    );
  });

  it('normalizes optional grouped-report fields without throwing', async () => {
    roleApiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          resultPermissionGranted: true,
          page: {
            content: [{
              id: 'patient-2',
              patientId: 'patient-2',
              patientName: null,
              patientMrn: null,
              patientAge: null,
              patientGender: null,
              latestTest: null,
              department: null,
              latestResult: null,
              status: null,
              latestReportDate: null,
              recordCount: null,
              reportCount: null,
            }],
            page: 0,
            size: 7,
            totalElements: 1,
            totalPages: 1,
          },
        },
      }),
    });

    const result = await fetchDoctorDiagnosticsPage();

    expect(result.content[0]).toMatchObject({
      name: 'Diagnostic report',
      department: '—',
      result: null,
      status: 'Pending',
      date: '—',
      recordCount: 0,
      reportCount: 0,
      patient: { id: 'patient-2', name: 'Unknown patient', age: '—', gender: '—' },
    });
  });
});
