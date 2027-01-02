import { it, vi, expect, describe, afterEach } from 'vitest';

import { apiFetch } from '../../../services/apiClient';
import { getInHouseTests, saveTestTemplate, getBranchTestPricing, getSavedTestTemplates } from './testMasterService';

vi.mock('../../../services/apiClient', () => ({ apiFetch: vi.fn() }));

function page(content, totalPages = 1) {
  return {
    ok: true,
    json: async () => ({ success: true, data: { content, totalPages } }),
  };
}

function arrayResponse(data) {
  return {
    ok: true,
    json: async () => ({ success: true, data }),
  };
}

describe('getInHouseTests', () => {
  afterEach(() => vi.clearAllMocks());

  it('reads every page of the live catalog and resolves sample names', async () => {
    apiFetch
      .mockResolvedValueOnce(page([{
        id: 'test-1',
        code: 'SODIUM',
        name: 'Sodium',
        categoryId: 'category-1',
        sampleTypeId: 'sample-1',
        turnaroundHours: 2,
        turnaroundMinutes: 120,
        methodology: 'ISE',
        status: 'ACTIVE',
        version: 3,
      }], 2))
      .mockResolvedValueOnce(page([{
        id: 'test-2',
        code: 'URINE',
        name: 'Urine Culture',
        categoryId: 'category-2',
        sampleTypeId: 'sample-2',
        turnaroundMinutes: 30,
        status: 'INACTIVE',
        version: 1,
      }], 2))
      .mockResolvedValueOnce(page([
        { id: 'sample-1', name: 'Serum' },
        { id: 'sample-2', name: 'Urine' },
      ]))
      .mockResolvedValueOnce(arrayResponse([
        { id: 'category-1', name: 'Biochemistry' },
        { id: 'category-2', name: 'Microbiology' },
      ]));

    await expect(getInHouseTests()).resolves.toEqual([
      {
        id: 'test-1',
        code: 'SODIUM',
        name: 'Sodium',
        department: 'Biochemistry',
        sample: 'Serum',
        tat: '2h',
        active: true,
        method: 'ISE',
        version: 3,
      },
      {
        id: 'test-2',
        code: 'URINE',
        name: 'Urine Culture',
        department: 'Microbiology',
        sample: 'Urine',
        tat: '30m',
        active: false,
        method: '',
        version: 1,
      },
    ]);

    expect(apiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/lab-test-masters?status=ALL&page=0&size=100',
      { method: 'GET' },
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/lab-test-masters?status=ALL&page=1&size=100',
      { method: 'GET' },
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      3,
      '/api/v1/sample-types?status=ALL&page=0&size=100',
      { method: 'GET' },
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      4,
      '/api/v1/lab-test-categories?status=ALL',
      { method: 'GET' },
    );
  });

  it('rejects invalid responses rather than substituting test data', async () => {
    apiFetch.mockResolvedValueOnce(page([{
      id: 'test-1',
      code: 'UNKNOWN',
      name: 'Unknown Sample Test',
      sampleTypeId: 'missing-sample',
      status: 'ACTIVE',
    }]));
    apiFetch
      .mockResolvedValueOnce(page([]))
      .mockResolvedValueOnce(arrayResponse([]));

    await expect(getInHouseTests()).rejects.toThrow('Sample type not found for laboratory test UNKNOWN.');
  });
});

describe('getBranchTestPricing', () => {
  afterEach(() => vi.clearAllMocks());

  it('uses the branch-scoped effective endpoint and treats unpriced tests as pending', async () => {
    apiFetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: { rate: '199', branchId: 'branch-1' } }),
      })
      .mockResolvedValueOnce({
        ok: false,
        status: 400,
        json: async () => ({
          success: false,
          error: { code: 'PRICING_NOT_CONFIGURED', message: 'No effective laboratory price is configured' },
        }),
      });

    await expect(getBranchTestPricing([
      { id: 'test-1', code: 'CBC', active: true },
      { id: 'test-2', code: 'LFT', active: true },
      { id: 'test-3', code: 'ARCHIVE', active: false },
    ])).resolves.toEqual([
      { code: 'CBC', testId: 'test-1', price: 199, active: true },
      { code: 'LFT', testId: 'test-2', price: null, active: false },
      { code: 'ARCHIVE', testId: 'test-3', price: null, active: false },
    ]);
    expect(apiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/laboratory/pricing/effective/test-1',
      { method: 'GET' },
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/laboratory/pricing/effective/test-2',
      { method: 'GET' },
    );
    expect(apiFetch).toHaveBeenCalledTimes(2);
  });

  it('surfaces access failures instead of treating them as missing prices', async () => {
    apiFetch.mockResolvedValueOnce({
      ok: false,
      status: 403,
      json: async () => ({ code: 'FORBIDDEN', message: 'Forbidden' }),
    });

    await expect(getBranchTestPricing([{ id: 'test-1', code: 'CBC', active: true }]))
      .rejects.toThrow('Forbidden');
  });
});

describe('saved result templates', () => {
  it('persists templates across reads and increments their version on each save', () => {
    let value = null;
    const storage = {
      getItem: () => value,
      setItem: (_key, nextValue) => { value = nextValue; },
    };
    const initial = { test: { instructions: 'Handle gently' }, analytes: [] };

    expect(getSavedTestTemplates(storage)).toEqual([]);
    expect(saveTestTemplate('test-1', initial, storage)).toEqual({
      testId: 'test-1',
      version: 1,
      template: initial,
    });
    expect(saveTestTemplate('test-1', { ...initial, test: { instructions: 'Keep refrigerated' } }, storage).version).toBe(2);
    expect(getSavedTestTemplates(storage)).toEqual([{
      testId: 'test-1',
      version: 2,
      template: { ...initial, test: { instructions: 'Keep refrigerated' } },
    }]);
  });
});
