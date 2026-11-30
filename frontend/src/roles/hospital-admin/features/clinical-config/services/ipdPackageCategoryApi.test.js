import { it, vi, expect, describe, beforeEach } from 'vitest';

import { apiFetch } from '../../../../../services/apiClient';
import {
  createIpdPackageCategory,
  listIpdPackageCategories,
  updateIpdPackageCategory,
  archiveIpdPackageCategory,
  changeIpdPackageCategoryStatus,
  permanentlyDeleteIpdPackageCategory,
} from './ipdPackageCategoryApi';

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));

function response(data, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => ({ success: true, data }),
  };
}

describe('IPD package category API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads all pages and maps backend status values for the category tab', async () => {
    apiFetch
      .mockResolvedValueOnce(
        response({
          content: [{ id: 'category-1', code: 'IPC-001', name: 'General', status: 'ACTIVE' }],
          totalPages: 2,
        })
      )
      .mockResolvedValueOnce(
        response({
          content: [{ id: 'category-2', code: 'IPC-002', name: 'Surgical', status: 'INACTIVE' }],
          totalPages: 2,
        })
      );

    const categories = await listIpdPackageCategories();

    expect(apiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/hospital-admin/ipd-package-categories?status=ALL&page=0&size=100',
      expect.objectContaining({ method: 'GET' })
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/hospital-admin/ipd-package-categories?status=ALL&page=1&size=100',
      expect.objectContaining({ method: 'GET' })
    );
    expect(categories).toMatchObject([
      { id: 'category-1', code: 'IPC-001', status: 'Active', isLive: true },
      { id: 'category-2', code: 'IPC-002', status: 'Inactive', isLive: true },
    ]);
  });

  it('creates a category using the backend-generated code and normalized request fields', async () => {
    apiFetch.mockResolvedValue(
      response(
        {
          id: 'category-3',
          code: 'IPC-003',
          name: 'Maternity',
          description: null,
          status: 'ACTIVE',
        },
        201
      )
    );

    const category = await createIpdPackageCategory({
      name: ' Maternity ',
      description: ' ',
      status: 'Active',
    });

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/hospital-admin/ipd-package-categories',
      expect.objectContaining({ method: 'POST' })
    );
    expect(JSON.parse(apiFetch.mock.calls[0][1].body)).toEqual({
      name: 'Maternity',
      description: null,
      status: 'ACTIVE',
    });
    expect(category).toMatchObject({
      id: 'category-3',
      code: 'IPC-003',
      status: 'Active',
      isLive: true,
    });
  });

  it('surfaces API errors instead of treating failed requests as success', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      status: 409,
      json: async () => ({
        success: false,
        message: 'A package category with this name already exists.',
      }),
    });

    await expect(createIpdPackageCategory({ name: 'General', status: 'Active' })).rejects.toThrow(
      'A package category with this name already exists.'
    );
  });

  it('updates, changes status, and archives categories using their backend routes', async () => {
    apiFetch
      .mockResolvedValueOnce(
        response({
          id: 'category-1',
          code: 'IPC-001',
          name: 'General Care',
          description: 'Updated description.',
          status: 'ACTIVE',
        })
      )
      .mockResolvedValueOnce(
        response({
          id: 'category-1',
          code: 'IPC-001',
          name: 'General Care',
          description: 'Updated description.',
          status: 'INACTIVE',
        })
      )
      .mockResolvedValueOnce(
        response({
          id: 'category-1',
          code: 'IPC-001',
          name: 'General Care',
          description: 'Updated description.',
          status: 'INACTIVE',
        })
      );

    await updateIpdPackageCategory({
      id: 'category-1',
      name: 'General Care',
      description: 'Updated description.',
      status: 'Active',
    });
    await changeIpdPackageCategoryStatus('category-1', 'Inactive', 'Temporarily closed');
    await archiveIpdPackageCategory('category-1', 'Category retired');

    expect(apiFetch.mock.calls.map(([url, options]) => [url, options.method])).toEqual([
      ['/api/v1/hospital-admin/ipd-package-categories/category-1', 'PUT'],
      ['/api/v1/hospital-admin/ipd-package-categories/category-1/status', 'PATCH'],
      ['/api/v1/hospital-admin/ipd-package-categories/category-1', 'DELETE'],
    ]);
    expect(JSON.parse(apiFetch.mock.calls[0][1].body)).toEqual({
      name: 'General Care',
      description: 'Updated description.',
      status: 'ACTIVE',
    });
    expect(JSON.parse(apiFetch.mock.calls[1][1].body)).toEqual({
      status: 'INACTIVE',
      reason: 'Temporarily closed',
    });
    expect(JSON.parse(apiFetch.mock.calls[2][1].body)).toEqual({
      status: 'ARCHIVED',
      reason: 'Category retired',
    });

  });

  it('permanently deletes a category without a request body', async () => {
    apiFetch.mockResolvedValue(response(null, 204));

    await permanentlyDeleteIpdPackageCategory('category-1');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/hospital-admin/ipd-package-categories/category-1/permanent',
      { method: 'DELETE' }
    );
  });
});
