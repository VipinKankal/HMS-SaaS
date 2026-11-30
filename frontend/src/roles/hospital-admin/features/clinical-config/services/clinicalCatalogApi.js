import { apiFetch } from '../../../../../services/apiClient';

const PAGE_SIZE = 100;
const ENDPOINTS = {
  labTests: '/api/v1/lab-test-masters',
  labCategories: '/api/v1/lab-test-categories',
  labSamples: '/api/v1/sample-types',
  radiologyServices: '/api/v1/radiology/procedures',
  radiologyCategories: '/api/v1/radiology/procedure-categories',
  radiologyModalities: '/api/v1/radiology/modalities',
  equipment: '/api/v1/clinical-equipment',
};

function normalizeStatus(value) {
  const status = String(value ?? '').toUpperCase();
  if (status === 'ACTIVE') return 'Active';
  if (status === 'INACTIVE') return 'Inactive';
  if (status === 'ARCHIVED') return 'Archived';
  throw new Error(`Unsupported clinical configuration status: ${value || 'empty'}.`);
}

function apiStatus(value) {
  return String(value ?? '').toUpperCase();
}

async function readApiResponse(response, label) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(body?.message || body?.error?.message || `${label} request failed (${response.status}).`);
  }
  return body?.data ?? body;
}

async function listPages(endpoint, label, params = {}) {
  const rows = [];
  let page = 0;
  let totalPages = 1;
  while (page < totalPages) {
    const query = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE), ...params });
    const response = await apiFetch(`${endpoint}?${query.toString()}`, { method: 'GET' });
    const result = await readApiResponse(response, label);
    const content = Array.isArray(result) ? result : result?.content;
    if (!Array.isArray(content)) throw new Error(`The ${label.toLowerCase()} list response is invalid.`);
    rows.push(...content);
    if (!Array.isArray(result)) {
      totalPages = Number(result.totalPages);
      if (!Number.isInteger(totalPages) || totalPages < 0) {
        throw new Error(`The ${label.toLowerCase()} pagination response is invalid.`);
      }
    }
    page += 1;
  }
  return rows;
}

async function listArray(endpoint, label, params = {}) {
  const query = new URLSearchParams(params);
  const url = query.size ? `${endpoint}?${query.toString()}` : endpoint;
  const response = await apiFetch(url, { method: 'GET' });
  const result = await readApiResponse(response, label);
  if (!Array.isArray(result)) throw new Error(`The ${label.toLowerCase()} list response is invalid.`);
  return result;
}

function normalizeCategory(record) {
  if (!record?.id || !record?.name || !record?.code) {
    throw new Error('A clinical category response is incomplete.');
  }
  return { ...record, status: normalizeStatus(record.status), isLive: true };
}

function normalizeSample(record) {
  if (!record?.id || !record?.name || !record?.code) {
    throw new Error('A sample type response is incomplete.');
  }
  return {
    ...record,
    description: record.description ?? '',
    status: normalizeStatus(record.status),
    isLive: true,
  };
}

function normalizeLabTest(record, categories, samples, fallback = {}) {
  if (!record?.id || !record?.name || !record?.code) {
    throw new Error('A laboratory test response is incomplete.');
  }
  const category = categories.find((item) => item.id === record.categoryId);
  const sample = samples.find((item) => item.id === record.sampleTypeId);
  return {
    ...fallback,
    ...record,
    category: category?.name ?? fallback.category ?? '',
    sampleType: sample?.name ?? fallback.sampleType ?? '',
    container: record.sampleContainer ?? fallback.container ?? '',
    method: record.methodology ?? record.collectionMethod ?? fallback.method ?? '',
    turnaround: record.turnaroundHours ?? (record.turnaroundMinutes ? record.turnaroundMinutes / 60 : ''),
    priority: record.priority ?? fallback.priority ?? 'Routine',
    preparation: record.patientPreparation ?? record.preparationInstructions ?? fallback.preparation ?? '',
    description: record.description ?? '',
    status: normalizeStatus(record.status),
    isLive: true,
  };
}

function normalizeRadiologyService(record, categories, modalities, fallback = {}) {
  if (!record?.id || !record?.name || !record?.code) {
    throw new Error('A radiology service response is incomplete.');
  }
  return {
    ...fallback,
    ...record,
    category: categories.find((item) => item.id === record.categoryId)?.name ?? fallback.category ?? '',
    modality: modalities.find((item) => item.id === record.modalityId)?.name ?? fallback.modality ?? '',
    region: record.bodyPart ?? fallback.region ?? '',
    contrast: record.contrastRequirement ?? fallback.contrast ?? '',
    preparation: record.patientPreparation ?? fallback.preparation ?? '',
    status: normalizeStatus(record.status),
    isLive: true,
  };
}

function normalizeEquipment(record) {
  if (!record?.id || !record?.name || !record?.code || !record?.discipline) {
    throw new Error('An equipment response is incomplete.');
  }
  return { ...record, status: normalizeStatus(record.status), isLive: true };
}

async function listRadiologyModalities() {
  const records = await listPages(ENDPOINTS.radiologyModalities, 'Radiology modalities', { status: 'ALL' });
  return records.map((record) => normalizeCategory(record));
}

export async function loadClinicalCatalog(module) {
  if (module === 'laboratory') {
    const [categoriesRaw, samplesRaw, testsRaw, equipmentRaw] = await Promise.all([
      listArray(ENDPOINTS.labCategories, 'Laboratory categories', { status: 'ALL' }),
      listPages(ENDPOINTS.labSamples, 'Sample types', { status: 'ALL' }),
      listPages(ENDPOINTS.labTests, 'Laboratory tests', { status: 'ALL' }),
      listArray(ENDPOINTS.equipment, 'Laboratory equipment', { discipline: 'LABORATORY', status: 'ALL' }),
    ]);
    const categories = categoriesRaw.map(normalizeCategory);
    const samples = samplesRaw.map(normalizeSample);
    return {
      records: {
        'lab-tests': testsRaw.map((record) => normalizeLabTest(record, categories, samples)),
        'lab-categories': categories,
        'lab-samples': samples,
        'lab-equipment': equipmentRaw.map(normalizeEquipment),
      },
      options: {
        labCategories: categories.filter((item) => item.status === 'Active'),
        labSamples: samples.filter((item) => item.status === 'Active'),
      },
    };
  }
  if (module === 'radiology') {
    const ensureDefaults = await apiFetch(`${ENDPOINTS.radiologyModalities}/ensure-defaults`, {
      method: 'POST',
    });
    await readApiResponse(ensureDefaults, 'Radiology modality defaults');
    const [categoriesRaw, modalities, servicesRaw, equipmentRaw] = await Promise.all([
      listPages(ENDPOINTS.radiologyCategories, 'Radiology categories', { status: 'ALL' }),
      listRadiologyModalities(),
      listPages(ENDPOINTS.radiologyServices, 'Radiology services', { status: 'ALL' }),
      listArray(ENDPOINTS.equipment, 'Radiology equipment', { discipline: 'RADIOLOGY', status: 'ALL' }),
    ]);
    const categories = categoriesRaw.map(normalizeCategory);
    return {
      records: {
        'radiology-services': servicesRaw.map((record) =>
          normalizeRadiologyService(record, categories, modalities)
        ),
        'radiology-categories': categories,
        'radiology-modalities': modalities,
        'radiology-equipment': equipmentRaw.map(normalizeEquipment),
      },
      options: {
        radiologyCategories: categories.filter((item) => item.status === 'Active'),
        radiologyModalities: modalities.filter((item) => item.status === 'Active'),
      },
    };
  }
  throw new Error(`Unsupported clinical catalog module: ${module}.`);
}

async function saveRequest(endpoint, method, request, label) {
  const response = await apiFetch(endpoint, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  });
  return readApiResponse(response, label);
}

function resolveName(record, primaryKey, customKey) {
  if (record[primaryKey] === 'Other') {
    const custom = String(record[customKey] ?? '').trim();
    if (!custom) throw new Error('Enter a name for the custom option.');
    return custom;
  }
  return String(record[primaryKey] ?? '').trim();
}

async function resolveLabCategory(name, options) {
  const existing = options.labCategories.find((item) => item.name.toLowerCase() === name.toLowerCase());
  if (existing) return existing;
  const created = await saveRequest(ENDPOINTS.labCategories, 'POST', { name, status: 'ACTIVE' }, 'Laboratory category');
  if (!created?.id) throw new Error('The laboratory category was created without an identifier.');
  return normalizeCategory(created);
}

async function resolveLabSample(name, options) {
  const existing = options.labSamples.find((item) => item.name.toLowerCase() === name.toLowerCase());
  if (existing) return existing;
  const created = await saveRequest(ENDPOINTS.labSamples, 'POST', { name, status: 'ACTIVE' }, 'Sample type');
  return normalizeSample(created);
}

async function resolveRadiologyCategory(name, options) {
  const existing = options.radiologyCategories.find((item) => item.name.toLowerCase() === name.toLowerCase());
  if (existing) return existing;
  const created = await saveRequest(
    ENDPOINTS.radiologyCategories,
    'POST',
    { name, description: '', status: 'ACTIVE' },
    'Radiology category'
  );
  return normalizeCategory(created);
}

async function resolveRadiologyModality(name, options) {
  const existing = options.radiologyModalities.find((item) => item.name.toLowerCase() === name.toLowerCase());
  if (existing) return existing;
  const created = await saveRequest(
    ENDPOINTS.radiologyModalities,
    'POST',
    { name, status: 'ACTIVE' },
    'Radiology modality'
  );
  return normalizeCategory(created);
}

export async function saveClinicalRecord(type, draft, isEdit, options) {
  const id = isEdit ? encodeURIComponent(draft.id) : '';
  if (type === 'lab-tests') {
    const categoryName = resolveName(draft, 'category', 'customCategory');
    const sampleName = resolveName(draft, 'sampleType', 'customSampleType');
    const [category, sample] = await Promise.all([
      resolveLabCategory(categoryName, options),
      resolveLabSample(sampleName, options),
    ]);
    const container = resolveName(draft, 'container', 'customContainer');
    const methodology = resolveName(draft, 'method', 'customMethod');
    const request = {
      name: draft.name.trim(),
      description: draft.description?.trim() || null,
      categoryId: category.id,
      sampleTypeId: sample.id,
      sampleContainer: container || null,
      methodology: methodology || null,
      turnaroundHours: Number(draft.turnaround),
      priority: draft.priority || 'Routine',
      patientPreparation: draft.preparation?.trim() || null,
      status: apiStatus(draft.status),
    };
    const saved = await saveRequest(
      `${ENDPOINTS.labTests}${isEdit ? `/${id}` : ''}`,
      isEdit ? 'PUT' : 'POST',
      request,
      'Laboratory test'
    );
    return normalizeLabTest(saved, [category, ...options.labCategories], [sample, ...options.labSamples], draft);
  }
  if (type === 'lab-categories') {
    const request = { name: draft.name.trim(), description: draft.description?.trim() || null, status: apiStatus(draft.status) };
    const saved = await saveRequest(
      `${ENDPOINTS.labCategories}${isEdit ? `/${id}` : ''}`,
      isEdit ? 'PUT' : 'POST',
      request,
      'Laboratory category'
    );
    return normalizeCategory(saved);
  }
  if (type === 'lab-samples') {
    const request = {
      name: draft.name.trim(),
      description: draft.description?.trim() || null,
      status: apiStatus(draft.status),
    };
    const saved = await saveRequest(
      `${ENDPOINTS.labSamples}${isEdit ? `/${id}` : ''}`,
      isEdit ? 'PUT' : 'POST',
      request,
      'Sample type'
    );
    return normalizeSample(saved);
  }
  if (type === 'lab-equipment' || type === 'radiology-equipment') {
    const discipline = type === 'lab-equipment' ? 'LABORATORY' : 'RADIOLOGY';
    const request = {
      discipline,
      name: draft.name.trim(),
      equipmentType: draft.equipmentType.trim(),
      description: draft.description?.trim() || null,
      status: apiStatus(draft.status),
    };
    const saved = await saveRequest(
      `${ENDPOINTS.equipment}${isEdit ? `/${id}` : ''}`,
      isEdit ? 'PUT' : 'POST',
      request,
      'Clinical equipment'
    );
    return normalizeEquipment(saved);
  }
  if (type === 'radiology-services') {
    const categoryName = resolveName(draft, 'category', 'customCategory');
    const modalityName = resolveName(draft, 'modality', 'customModality');
    const [category, modality] = await Promise.all([
      resolveRadiologyCategory(categoryName, options),
      resolveRadiologyModality(modalityName, options),
    ]);
    const request = {
      name: draft.name.trim(),
      categoryId: category.id,
      modalityId: modality.id,
      bodyPart: resolveName(draft, 'region', 'customRegion') || null,
      contrastRequirement: draft.contrast || null,
      patientPreparation: draft.preparation?.trim() || null,
      description: draft.description?.trim() || null,
      status: apiStatus(draft.status),
    };
    const saved = await saveRequest(
      `${ENDPOINTS.radiologyServices}${isEdit ? `/${id}` : ''}`,
      isEdit ? 'PUT' : 'POST',
      request,
      'Radiology service'
    );
    return normalizeRadiologyService(saved, [category, ...options.radiologyCategories],
      [modality, ...options.radiologyModalities], draft);
  }
  if (type === 'radiology-categories') {
    const request = {
      name: draft.name.trim(),
      code: isEdit ? draft.code : undefined,
      description: draft.description?.trim() || null,
      status: apiStatus(draft.status),
    };
    const saved = await saveRequest(
      `${ENDPOINTS.radiologyCategories}${isEdit ? `/${id}` : ''}`,
      isEdit ? 'PUT' : 'POST',
      request,
      'Radiology category'
    );
    return normalizeCategory(saved);
  }
  if (type === 'radiology-modalities') {
    const request = {
      name: draft.name.trim(),
      code: isEdit ? draft.code : undefined,
      description: draft.description?.trim() || null,
      status: apiStatus(draft.status),
    };
    const saved = await saveRequest(
      `${ENDPOINTS.radiologyModalities}${isEdit ? `/${id}` : ''}`,
      isEdit ? 'PUT' : 'POST',
      request,
      'Radiology modality'
    );
    return normalizeCategory(saved);
  }
  throw new Error(`Unsupported clinical configuration type: ${type}.`);
}

export async function changeClinicalRecordStatus(type, record, status, reason) {
  const nextStatus = apiStatus(status);
  const body = JSON.stringify({ status: nextStatus, reason: reason.trim() });
  if (type === 'lab-tests') {
    const response = await apiFetch(`${ENDPOINTS.labTests}/${encodeURIComponent(record.id)}/status`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body,
    });
    return normalizeLabTest(await readApiResponse(response, 'Laboratory test status'), [], [], record);
  }
  if (type === 'lab-categories') {
    const saved = await saveRequest(`${ENDPOINTS.labCategories}/${encodeURIComponent(record.id)}/status`,
      'PATCH', { status: nextStatus, reason: reason.trim() }, 'Laboratory category status');
    return normalizeCategory(saved);
  }
  if (type === 'lab-samples') {
    const saved = await saveRequest(
      `${ENDPOINTS.labSamples}/${encodeURIComponent(record.id)}/status`,
      'PATCH',
      { status: nextStatus, reason: reason.trim() },
      'Sample type status'
    );
    return normalizeSample(saved);
  }
  if (type === 'radiology-services') {
    const response = await apiFetch(`${ENDPOINTS.radiologyServices}/${encodeURIComponent(record.id)}/status`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body,
    });
    return normalizeRadiologyService(await readApiResponse(response, 'Radiology service status'), [], [], record);
  }
  if (type === 'radiology-categories' || type === 'radiology-modalities') {
    const endpoint = type === 'radiology-categories'
      ? ENDPOINTS.radiologyCategories
      : ENDPOINTS.radiologyModalities;
    const saved = await saveRequest(`${endpoint}/${encodeURIComponent(record.id)}/status`,
      'PATCH', { status: nextStatus, reason: reason.trim() }, 'Radiology catalog status');
    return normalizeCategory(saved);
  }
  if (type === 'lab-equipment' || type === 'radiology-equipment') {
    const discipline = type === 'lab-equipment' ? 'LABORATORY' : 'RADIOLOGY';
    const response = await apiFetch(
      `${ENDPOINTS.equipment}/${encodeURIComponent(record.id)}/status?discipline=${discipline}`,
      {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body,
      }
    );
    return normalizeEquipment(await readApiResponse(response, 'Clinical equipment status'));
  }
  throw new Error(`Unsupported clinical configuration type: ${type}.`);
}

async function deleteWithReason(endpoint, label, reason) {
  const response = await apiFetch(endpoint, {
    method: 'DELETE',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status: 'ARCHIVED', reason: reason.trim() }),
  });
  return readApiResponse(response, label);
}

export async function removeClinicalRecord(type, record, reason) {
  const id = encodeURIComponent(record.id);
  if (type === 'lab-tests') {
    return deleteWithReason(`${ENDPOINTS.labTests}/${id}`, 'Laboratory test', reason);
  }
  if (type === 'lab-categories') {
    return deleteWithReason(`${ENDPOINTS.labCategories}/${id}`, 'Laboratory category', reason);
  }
  if (type === 'lab-samples') {
    return deleteWithReason(`${ENDPOINTS.labSamples}/${id}`, 'Sample type', reason);
  }
  if (type === 'radiology-services') {
    return deleteWithReason(`${ENDPOINTS.radiologyServices}/${id}`, 'Radiology service', reason);
  }
  if (type === 'radiology-categories') {
    return deleteWithReason(`${ENDPOINTS.radiologyCategories}/${id}`, 'Radiology category', reason);
  }
  if (type === 'radiology-modalities') {
    return deleteWithReason(`${ENDPOINTS.radiologyModalities}/${id}`, 'Radiology modality', reason);
  }
  if (type === 'lab-equipment' || type === 'radiology-equipment') {
    const discipline = type === 'lab-equipment' ? 'LABORATORY' : 'RADIOLOGY';
    return deleteWithReason(`${ENDPOINTS.equipment}/${id}?discipline=${discipline}`, 'Clinical equipment', reason);
  }
  throw new Error(`Unsupported clinical configuration type: ${type}.`);
}

export async function permanentlyDeleteClinicalRecord(type, record) {
  const id = encodeURIComponent(record.id);
  const endpoints = {
    'lab-tests': [ENDPOINTS.labTests, 'Laboratory test'],
    'lab-categories': [ENDPOINTS.labCategories, 'Laboratory category'],
    'lab-samples': [ENDPOINTS.labSamples, 'Sample type'],
    'radiology-services': [ENDPOINTS.radiologyServices, 'Radiology service'],
    'radiology-categories': [ENDPOINTS.radiologyCategories, 'Radiology category'],
    'radiology-modalities': [ENDPOINTS.radiologyModalities, 'Radiology modality'],
  };
  const [baseEndpoint, label] = endpoints[type] ?? (
    type === 'lab-equipment' || type === 'radiology-equipment'
      ? [
          ENDPOINTS.equipment,
          type === 'lab-equipment' ? 'Laboratory equipment' : 'Radiology equipment',
        ]
      : []
  );
  if (!baseEndpoint) throw new Error(`Unsupported clinical configuration type: ${type}.`);

  const query =
    type === 'lab-equipment'
      ? '?discipline=LABORATORY'
      : type === 'radiology-equipment'
        ? '?discipline=RADIOLOGY'
        : '';
  const response = await apiFetch(`${baseEndpoint}/${id}/permanent${query}`, { method: 'DELETE' });
  return readApiResponse(response, label);
}
