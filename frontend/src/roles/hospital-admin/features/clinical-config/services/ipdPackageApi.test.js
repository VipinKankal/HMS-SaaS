import { it, vi, expect, describe, beforeEach } from 'vitest';

import { apiFetch } from '../../../../../services/apiClient';
import {
  listIpdPackages,
  createIpdPackage,
  archiveIpdPackage,
  getIpdPackageOptions,
  changeIpdPackageStatus,
  createIpdPackageVersion,
  permanentlyDeleteIpdPackage,
} from './ipdPackageApi';

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));

function response(data, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => ({ success: true, data }),
  };
}

describe('IPD package API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads departments and active service options from the backend', async () => {
    apiFetch.mockResolvedValue(
      response({
        departments: [{ id: 'department-1', name: 'General', code: 'GEN' }],
        laboratoryTests: [{ id: 'lab-1', name: 'CBC', code: 'LAB-001' }],
        radiologyServices: [{ id: 'rad-1', name: 'Chest X-Ray', code: 'RAD-001' }],
      })
    );

    const options = await getIpdPackageOptions();

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/hospital-admin/ipd-package-options',
      expect.objectContaining({ method: 'GET' })
    );
    expect(options.departments[0].name).toBe('General');
    expect(options.laboratoryTests[0].id).toBe('lab-1');
    expect(options.radiologyServices[0].id).toBe('rad-1');
  });

  it('loads live packages and maps backend fields into the package table shape', async () => {
    apiFetch.mockResolvedValue(
      response({
        content: [
          {
            id: 'package-1',
            code: 'IPD-001',
            status: 'DRAFT',
            name: 'General Admission',
            category: 'GENERAL IPD',
            includedDays: 3,
            includedServices: [{ serviceName: 'CBC' }],
          },
        ],
        totalPages: 1,
      })
    );

    const packages = await listIpdPackages();

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/hospital-admin/ipd-packages?status=ALL&page=0&size=100',
      expect.objectContaining({ method: 'GET' })
    );
    expect(packages[0]).toMatchObject({
      id: 'package-1',
      code: 'IPD-001',
      status: 'Draft',
      duration: 3,
      inclusions: ['CBC'],
      isLive: true,
    });
  });

  it('submits the package definition with backend field names and returns its generated code', async () => {
    apiFetch.mockResolvedValue(
      response(
        {
          id: 'package-2',
          code: 'IPD-002',
          status: 'DRAFT',
          name: 'Surgical Admission',
          category: 'SURGICAL',
          includedDays: 4,
          includedServices: [{ serviceName: 'CBC' }],
        },
        201
      )
    );

    const created = await createIpdPackage({
      name: ' Surgical Admission ',
      category: 'Surgical',
      departmentId: 'department-1',
      description: 'Surgical care.',
      roomCategory: 'General',
      bedCategory: '',
      includedDays: '4',
      coverageStartRule: 'From admission',
      accommodationNotes: '',
      clinicalEligibilityNotes: '',
      exclusions: '',
      additionalChargesNotes: '',
      internalNotes: '',
      includedServices: [
        { serviceType: 'LAB', serviceId: 'lab-1', quantity: '1', coverageNotes: '' },
      ],
      status: 'DRAFT',
    });

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/hospital-admin/ipd-packages',
      expect.objectContaining({ method: 'POST' })
    );
    expect(JSON.parse(apiFetch.mock.calls[0][1].body)).toEqual({
      name: 'Surgical Admission',
      code: null,
      category: 'Surgical',
      departmentId: 'department-1',
      description: 'Surgical care.',
      roomCategory: 'General',
      bedCategory: null,
      includedDays: 4,
      coverageStartRule: 'From admission',
      accommodationNotes: null,
      clinicalEligibilityNotes: null,
      exclusions: '',
      additionalChargesNotes: null,
      internalNotes: null,
      includedServices: [
        { serviceType: 'LAB', serviceId: 'lab-1', quantity: 1, coverageNotes: null },
      ],
      status: 'DRAFT',
    });
    expect(created).toMatchObject({ id: 'package-2', code: 'IPD-002', status: 'Draft' });
  });

  it('creates a new package version without changing the existing code', async () => {
    apiFetch.mockResolvedValue(
      response({
        id: 'package-1',
        code: 'IPD-001',
        status: 'ACTIVE',
        currentVersion: 2,
        name: 'Updated Admission',
        includedServices: [],
      })
    );

    await createIpdPackageVersion('package-1', {
      code: 'IPD-001',
      name: 'Updated Admission',
      category: 'General',
      departmentId: 'department-1',
      description: 'Updated package.',
      roomCategory: 'General',
      bedCategory: '',
      includedDays: '4',
      coverageStartRule: 'From admission',
      accommodationNotes: '',
      clinicalEligibilityNotes: '',
      exclusions: '',
      additionalChargesNotes: '',
      internalNotes: '',
      includedServices: [
        { serviceType: 'LAB', serviceId: 'lab-1', quantity: '1', coverageNotes: '' },
      ],
      status: 'ACTIVE',
    });

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/hospital-admin/ipd-packages/package-1/versions',
      expect.objectContaining({ method: 'POST' })
    );
    expect(JSON.parse(apiFetch.mock.calls[0][1].body)).toMatchObject({
      code: 'IPD-001',
      name: 'Updated Admission',
      status: 'ACTIVE',
    });
  });

  it('updates package status and archives through the package endpoints', async () => {
    apiFetch
      .mockResolvedValueOnce(
        response({
          id: 'package-1',
          code: 'IPD-001',
          status: 'INACTIVE',
          name: 'General Admission',
          includedServices: [],
        })
      )
      .mockResolvedValueOnce(
        response({
          id: 'package-1',
          code: 'IPD-001',
          status: 'INACTIVE',
          name: 'General Admission',
          includedServices: [],
        })
      );

    await changeIpdPackageStatus('package-1', 'INACTIVE', 'Temporarily closed');
    await archiveIpdPackage('package-1', 'Package retired');

    expect(apiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/hospital-admin/ipd-packages/package-1/status',
      expect.objectContaining({
        method: 'PATCH',
        body: JSON.stringify({ status: 'INACTIVE', reason: 'Temporarily closed' }),
      })
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/hospital-admin/ipd-packages/package-1',
      expect.objectContaining({
        method: 'DELETE',
        body: JSON.stringify({ status: 'ARCHIVED', reason: 'Package retired' }),
      })
    );
  });

  it('permanently deletes a package without a request body', async () => {
    apiFetch.mockResolvedValue(response(null, 204));

    await permanentlyDeleteIpdPackage('package-1');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/hospital-admin/ipd-packages/package-1/permanent',
      { method: 'DELETE' }
    );
  });
});
