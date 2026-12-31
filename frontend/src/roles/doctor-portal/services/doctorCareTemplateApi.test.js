import { it, vi, expect, describe, beforeEach } from 'vitest';

const mocks = vi.hoisted(() => ({ roleApiFetch: vi.fn() }));

vi.mock('../../../services/roleApiClient.js', () => mocks);

import {
  createDoctorCareTemplate,
  deleteDoctorCareTemplate,
  fetchDoctorCareTemplates,
  updateDoctorCareTemplateFavorite,
} from './doctorCareTemplateApi';

describe('doctor care template API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('trims and serializes template medicines without client-only IDs', async () => {
    mocks.roleApiFetch.mockResolvedValue(new Response(JSON.stringify({
      success: true,
      data: {
        id: 'template-1',
        templateName: 'Seasonal care',
        category: 'OTHER',
        customCategoryName: 'Seasonal',
        isFavorite: true,
        instructions: 'Review next week',
        medicines: [{
          medicineName: 'Cetirizine',
          dose: '1 tablet',
          frequency: '1-0-0',
          durationValue: 3,
          durationUnit: 'DAYS',
          foodTiming: 'AFTER_FOOD',
          sortOrder: 0,
          quantity: 12,
        }],
      },
    }), { status: 201 }));

    const saved = await createDoctorCareTemplate({
      templateName: ' Seasonal care ',
      category: 'OTHER',
      customCategoryName: ' Seasonal ',
      instructions: ' Review next week ',
      medicines: [{
        id: 'temporary-1',
        medicineName: ' Cetirizine ',
        dose: ' 1 tablet ',
        frequency: ' 1-0-0 ',
        durationValue: 3,
        durationUnit: 'DAYS',
        foodTiming: 'After food',
        quantity: '12',
      }],
    });

    const payload = JSON.parse(mocks.roleApiFetch.mock.calls[0][2].body);
    expect(payload.medicines).toEqual([{
      medicineName: 'Cetirizine',
      dose: '1 tablet',
      frequency: '1-0-0',
      durationValue: 3,
      durationUnit: 'DAYS',
      foodTiming: 'AFTER_FOOD',
      sortOrder: 0,
      quantity: 12,
    }]);
    expect(payload.medicines[0]).not.toHaveProperty('id');
    expect(saved.medicines[0]).toMatchObject({
      medicineName: 'Cetirizine',
      foodTiming: 'After food',
      sortOrder: 0,
      quantity: '12',
    });
    expect(saved.favorite).toBe(true);
    expect(saved).not.toHaveProperty('version');
  });

  it('surfaces a missing care-template endpoint', async () => {
    mocks.roleApiFetch.mockResolvedValue(new Response(JSON.stringify({
      success: false,
      error: { message: 'The requested resource was not found' },
    }), { status: 404 }));

    await expect(fetchDoctorCareTemplates()).rejects.toMatchObject({
      status: 404,
      message: 'The requested resource was not found',
    });
  });

  it('preserves template timestamps for card metadata', async () => {
    mocks.roleApiFetch.mockResolvedValue(new Response(JSON.stringify({
      success: true,
      data: [{
        id: 'template-1',
        templateName: 'Seasonal care',
        category: 'GENERAL_MEDICINE',
        instructions: 'Review next week',
        createdAt: '2025-01-01T00:00:00.000Z',
        updatedAt: '2025-02-01T00:00:00.000Z',
        medicines: [],
      }],
    }), { status: 200 }));

    await expect(fetchDoctorCareTemplates()).resolves.toMatchObject([{
      createdAt: '2025-01-01T00:00:00.000Z',
      updatedAt: '2025-02-01T00:00:00.000Z',
    }]);
  });

  it('deletes a template by ID', async () => {
    mocks.roleApiFetch.mockResolvedValue(new Response(null, { status: 204 }));

    await expect(deleteDoctorCareTemplate('template/1')).resolves.toBeUndefined();

    expect(mocks.roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/care-templates/template%2F1',
      { method: 'DELETE' },
    );
  });

  it('treats a 404 delete response as already removed', async () => {
    mocks.roleApiFetch.mockResolvedValue(new Response(JSON.stringify({
      success: false,
      error: { message: 'Care template not found' },
    }), { status: 404 }));

    await expect(deleteDoctorCareTemplate('template-1')).resolves.toBeUndefined();
  });

  it('sets favorite state through the doctor-scoped endpoint', async () => {
    mocks.roleApiFetch.mockResolvedValue(new Response(JSON.stringify({
      success: true,
      data: { id: 'template-1', isFavorite: true },
    }), { status: 200 }));

    await updateDoctorCareTemplateFavorite('template-1', true);

    expect(mocks.roleApiFetch).toHaveBeenCalledWith(
      'DOCTOR',
      '/api/v1/doctor/care-templates/template-1/favorite',
      { method: 'PATCH', body: JSON.stringify({ isFavorite: true }) },
    );
  });

  it('preserves independent food timing in requests and responses', async () => {
    mocks.roleApiFetch.mockResolvedValue(new Response(JSON.stringify({
      success: true,
      data: {
        id: 'template-2',
        templateName: 'Nasal care',
        category: 'GENERAL_OPD',
        instructions: 'Use as directed',
        medicines: [{
          medicineName: 'Saline nasal spray',
          dose: '2 sprays',
          frequency: '1-1-1',
          durationValue: 7,
          durationUnit: 'DAYS',
          foodTiming: 'INDEPENDENT',
          sortOrder: 0,
        }],
      },
    }), { status: 201 }));

    const saved = await createDoctorCareTemplate({
      templateName: 'Nasal care',
      category: 'GENERAL_OPD',
      instructions: 'Use as directed',
      medicines: [{
        medicineName: 'Saline nasal spray',
        dose: '2 sprays',
        frequency: '1-1-1',
        durationValue: 7,
        durationUnit: 'DAYS',
        foodTiming: 'Independent of food',
      }],
    });

    expect(JSON.parse(mocks.roleApiFetch.mock.calls[0][2].body).medicines[0].foodTiming)
      .toBe('INDEPENDENT');
    expect(saved.medicines[0].foodTiming).toBe('Independent of food');
  });
});
