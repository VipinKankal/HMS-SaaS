import { roleApiFetch } from '../../../services/roleApiClient.js';

const categoryLabels = {
  GENERAL_OPD: 'General OPD',
  GENERAL_MEDICINE: 'General Medicine',
  CHRONIC_CARE: 'Chronic Care',
  PEDIATRICS: 'Pediatrics',
  ENT: 'ENT',
  DERMATOLOGY: 'Dermatology',
  OPHTHALMOLOGY: 'Ophthalmology',
  ORTHOPEDICS: 'Orthopedics',
  OBSTETRICS_GYNECOLOGY: 'Obstetrics & Gynecology',
  CARDIOLOGY: 'Cardiology',
  PULMONOLOGY: 'Pulmonology',
  POST_OP_DISCHARGE: 'Post-Op / Discharge',
  PREVENTIVE_HEALTH: 'Preventive Health',
};

const durationUnitLabels = { DAYS: 'Days', WEEKS: 'Weeks', MONTHS: 'Months' };
const foodTimingValues = {
  'Before food': 'BEFORE_FOOD',
  'After food': 'AFTER_FOOD',
  'With food': 'WITH_FOOD',
  'Any time': 'ANY_TIME',
  'Independent of food': 'INDEPENDENT',
};
const foodTimingLabels = {
  BEFORE_FOOD: 'Before food',
  AFTER_FOOD: 'After food',
  WITH_FOOD: 'With food',
  ANY_TIME: 'Any time',
  INDEPENDENT: 'Independent of food',
};

function toTemplateMedicine(medicine, templateId, index) {
  return {
    id: `${templateId}-medicine-${index}`,
    medicineName: medicine.medicineName,
    dose: medicine.dose || '',
    frequency: medicine.frequency || '',
    durationValue: medicine.durationValue ?? '',
    durationUnit: medicine.durationUnit || 'DAYS',
    foodTiming: foodTimingLabels[medicine.foodTiming] || medicine.foodTiming || '',
    quantity: medicine.quantity == null ? '' : String(medicine.quantity),
    sortOrder: medicine.sortOrder ?? index,
  };
}

function toTemplateCard(template) {
  return {
    id: template.id,
    name: template.templateName,
    category: template.category === 'OTHER'
      ? template.customCategoryName
      : categoryLabels[template.category] || template.category,
    categoryCode: template.category,
    customCategoryName: template.customCategoryName || '',
    description: template.instructions,
    instructions: template.instructions,
    medicines: (template.medicines || []).map((medicine, index) =>
      toTemplateMedicine(medicine, template.id, index)),
    favorite: Boolean(template.isFavorite),
    createdAt: template.createdAt,
    updatedAt: template.updatedAt,
  };
}

function toRequest(template) {
  return {
    templateName: template.templateName.trim(),
    category: template.category,
    customCategoryName: template.customCategoryName?.trim() || null,
    instructions: template.instructions.trim(),
    medicines: (template.medicines || []).map((medicine, sortOrder) => ({
      medicineName: medicine.medicineName.trim(),
      dose: medicine.dose.trim() || null,
      frequency: medicine.frequency.trim() || null,
      durationValue: medicine.durationValue === '' ? null : Number(medicine.durationValue),
      durationUnit: medicine.durationValue === '' ? null : medicine.durationUnit,
      foodTiming: foodTimingValues[medicine.foodTiming] || medicine.foodTiming || null,
      sortOrder,
      quantity: medicine.quantity === '' || medicine.quantity == null
        ? null
        : Number(medicine.quantity),
    })),
  };
}

async function request(path, options) {
  const response = await roleApiFetch('DOCTOR', path, options);
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const details = body?.error?.details || body?.details || [];
    const fieldErrors = {};
    for (const detail of details) {
      const match = typeof detail === 'string'
        ? detail.match(/^customCategoryName\s*:\s*(.+)$/i)
        : null;
      if (match) fieldErrors.customCategoryName = match[1];
    }
    const error = new Error(
      body?.error?.message || body?.message || `Care templates request failed (${response.status}).`,
    );
    error.status = response.status;
    error.fieldErrors = fieldErrors;
    throw error;
  }
  return body?.data ?? body;
}

export async function fetchDoctorCareTemplates(options = {}) {
  const templates = await request(
    '/api/v1/doctor/care-templates',
    options.signal ? { signal: options.signal } : undefined,
  );
  if (!Array.isArray(templates)) {
    throw new Error('Care templates response was invalid.');
  }
  return templates.map(toTemplateCard);
}

export async function createDoctorCareTemplate(template) {
  const created = await request('/api/v1/doctor/care-templates', {
    method: 'POST',
    body: JSON.stringify(toRequest(template)),
  });
  return toTemplateCard(created);
}

export async function updateDoctorCareTemplate(id, template) {
  const updated = await request(`/api/v1/doctor/care-templates/${encodeURIComponent(id)}`, {
    method: 'PUT',
    body: JSON.stringify(toRequest(template)),
  });
  return toTemplateCard(updated);
}

export async function updateDoctorCareTemplateFavorite(id, isFavorite) {
  await request(`/api/v1/doctor/care-templates/${encodeURIComponent(id)}/favorite`, {
    method: 'PATCH',
    body: JSON.stringify({ isFavorite }),
  });
}

export async function deleteDoctorCareTemplate(id) {
  try {
    await request(`/api/v1/doctor/care-templates/${encodeURIComponent(id)}`, {
      method: 'DELETE',
    });
  } catch (error) {
    if (error.status === 404) return;
    throw error;
  }
}
