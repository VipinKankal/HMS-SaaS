import { it, vi, expect, describe, beforeEach } from 'vitest';

import { apiFetch } from '../../../../../services/apiClient';
import { permanentlyDeleteClinicalRecord } from './clinicalCatalogApi';

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));

describe('clinical catalog permanent deletion API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    apiFetch.mockResolvedValue({
      ok: true,
      status: 204,
      json: async () => null,
    });
  });

  it.each([
    ['lab-tests', '/api/v1/lab-test-masters/id-1/permanent'],
    ['lab-categories', '/api/v1/lab-test-categories/id-1/permanent'],
    ['lab-samples', '/api/v1/sample-types/id-1/permanent'],
    ['lab-equipment', '/api/v1/clinical-equipment/id-1/permanent?discipline=LABORATORY'],
    ['radiology-services', '/api/v1/radiology/procedures/id-1/permanent'],
    ['radiology-categories', '/api/v1/radiology/procedure-categories/id-1/permanent'],
    ['radiology-modalities', '/api/v1/radiology/modalities/id-1/permanent'],
    ['radiology-equipment', '/api/v1/clinical-equipment/id-1/permanent?discipline=RADIOLOGY'],
  ])('deletes %s through its reasonless permanent endpoint', async (type, endpoint) => {
    await permanentlyDeleteClinicalRecord(type, { id: 'id-1' });

    expect(apiFetch).toHaveBeenCalledWith(endpoint, { method: 'DELETE' });
  });
});
