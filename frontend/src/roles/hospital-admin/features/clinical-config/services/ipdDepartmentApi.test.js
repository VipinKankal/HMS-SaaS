import { it, vi, expect, describe, beforeEach } from 'vitest';

import { apiFetch } from '../../../../../services/apiClient';
import {
  listIpdDepartments,
  createIpdDepartment,
  updateIpdDepartment,
  changeIpdDepartmentStatus,
} from './ipdDepartmentApi';

const { getAuth } = vi.hoisted(() => ({
  getAuth: vi.fn(() => ({ branchId: 'branch-1' })),
}));

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: vi.fn(() => ({ getAuth })),
}));

function response(data, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => ({ success: true, data }),
  };
}

describe('IPD department API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    getAuth.mockReturnValue({ branchId: 'branch-1' });
  });

  it('loads all pages for the active branch and maps department status', async () => {
    apiFetch
      .mockResolvedValueOnce(
        response({
          content: [
            {
              id: 'department-1',
              code: 'MED',
              name: 'General Medicine',
              status: 'ACTIVE',
            },
          ],
          totalPages: 2,
        })
      )
      .mockResolvedValueOnce(
        response({
          content: [
            {
              id: 'department-2',
              code: 'SUR',
              name: 'Surgery',
              status: 'INACTIVE',
            },
          ],
          totalPages: 2,
        })
      );

    const departments = await listIpdDepartments();

    expect(apiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/departments?branchId=branch-1&page=0&size=100',
      expect.objectContaining({ method: 'GET' })
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/departments?branchId=branch-1&page=1&size=100',
      expect.objectContaining({ method: 'GET' })
    );
    expect(departments).toMatchObject([
      { id: 'department-1', status: 'Active', isLive: true },
      { id: 'department-2', status: 'Inactive', isLive: true },
    ]);
  });

  it('requires a branch in the authenticated session', async () => {
    getAuth.mockReturnValue({});

    await expect(listIpdDepartments()).rejects.toThrow(
      'The active hospital branch is unavailable.'
    );
    expect(apiFetch).not.toHaveBeenCalled();
  });

  it('reads the active branch from the hospital admin access token', async () => {
    const payload = btoa(JSON.stringify({ branchId: 'token-branch' }))
      .replace(/=/g, '')
      .replace(/\+/g, '-')
      .replace(/\//g, '_');
    getAuth.mockReturnValue({ accessToken: `header.${payload}.signature` });
    apiFetch.mockResolvedValue(response({ content: [], totalPages: 0 }));

    await listIpdDepartments();

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/departments?branchId=token-branch&page=0&size=100',
      expect.objectContaining({ method: 'GET' })
    );
  });

  it('creates and updates department details with normalized fields', async () => {
    apiFetch
      .mockResolvedValueOnce(
        response(
          {
            id: 'department-1',
            code: 'MED',
            name: 'General Medicine',
            description: 'Adult medical care.',
            status: 'ACTIVE',
          },
          201
        )
      )
      .mockResolvedValueOnce(
        response({
          id: 'department-1',
          code: 'MED',
          name: 'Internal Medicine',
          description: null,
          status: 'INACTIVE',
        })
      );

    await createIpdDepartment({
      name: ' General Medicine ',
      code: ' MED ',
      description: ' Adult medical care. ',
      status: 'Active',
    });
    await updateIpdDepartment({
      id: 'department-1',
      name: ' Internal Medicine ',
      code: 'MED',
      description: ' ',
      status: 'Inactive',
    });

    expect(apiFetch.mock.calls.map(([url, options]) => [url, options.method])).toEqual([
      ['/api/v1/departments', 'POST'],
      ['/api/v1/departments/department-1', 'PUT'],
    ]);
    expect(JSON.parse(apiFetch.mock.calls[0][1].body)).toEqual({
      name: 'General Medicine',
      code: 'MED',
      description: 'Adult medical care.',
      status: 'ACTIVE',
    });
    expect(JSON.parse(apiFetch.mock.calls[1][1].body)).toEqual({
      name: 'Internal Medicine',
      code: 'MED',
      description: null,
      status: 'INACTIVE',
    });
  });

  it('changes department status through the branch department endpoint', async () => {
    apiFetch.mockResolvedValue(
      response({
        id: 'department-1',
        code: 'MED',
        name: 'General Medicine',
        status: 'INACTIVE',
      })
    );

    const department = await changeIpdDepartmentStatus('department-1', 'Inactive');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/departments/department-1/status',
      expect.objectContaining({
        method: 'PATCH',
        body: JSON.stringify({ status: 'INACTIVE' }),
      })
    );
    expect(department.status).toBe('Inactive');
  });
});
