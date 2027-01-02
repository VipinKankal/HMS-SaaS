import { apiFetch } from '../../../services/apiClient';

const TESTS_ENDPOINT = '/api/v1/lab-test-masters';
const CATEGORIES_ENDPOINT = '/api/v1/lab-test-categories';
const SAMPLE_TYPES_ENDPOINT = '/api/v1/sample-types';
const PRICING_ENDPOINT = '/api/v1/laboratory/pricing/effective';
const TEMPLATE_STORAGE_KEY = 'hms-laboratory-result-templates-v1';
const PAGE_SIZE = 100;

export function getSavedTestTemplates(storage = globalThis.localStorage) {
  if (!storage || typeof storage.getItem !== 'function') {
    throw new Error('Browser storage is unavailable for result templates.');
  }
  const saved = storage.getItem(TEMPLATE_STORAGE_KEY);
  if (saved == null) return [];

  let templates;
  try {
    templates = JSON.parse(saved);
  } catch {
    throw new Error('Saved laboratory templates are invalid JSON.');
  }
  if (!Array.isArray(templates) || templates.some(template => (
    typeof template?.testId !== 'string'
    || !Number.isInteger(template.version)
    || template.version < 1
    || !template.template
    || typeof template.template !== 'object'
    || Array.isArray(template.template)
  ))) {
    throw new Error('Saved laboratory templates have an invalid format.');
  }
  return templates;
}

export function saveTestTemplate(testId, template, storage = globalThis.localStorage) {
  if (typeof testId !== 'string' || !testId || !template || typeof template !== 'object' || Array.isArray(template)) {
    throw new Error('A test ID and valid template details are required.');
  }
  if (!storage || typeof storage.setItem !== 'function') {
    throw new Error('Browser storage is unavailable for result templates.');
  }

  const templates = getSavedTestTemplates(storage);
  const existing = templates.find(saved => saved.testId === testId);
  const saved = { testId, version: (existing?.version ?? 0) + 1, template };
  const updated = existing
    ? templates.map(item => item.testId === testId ? saved : item)
    : [...templates, saved];
  storage.setItem(TEMPLATE_STORAGE_KEY, JSON.stringify(updated));
  return saved;
}

async function readApiResponse(response, label) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(body?.message || body?.error?.message || `${label} request failed (${response.status}).`);
  }
  return body?.data ?? body;
}

async function listAllPages(endpoint, label) {
  const rows = [];
  let page = 0;
  let totalPages = 1;
  while (page < totalPages) {
    const query = new URLSearchParams({ status: 'ALL', page: String(page), size: String(PAGE_SIZE) });
    const response = await apiFetch(`${endpoint}?${query.toString()}`, { method: 'GET' });
    const result = await readApiResponse(response, label);
    if (!Array.isArray(result?.content)) {
      throw new Error(`The ${label.toLowerCase()} list response is invalid.`);
    }
    totalPages = Number(result.totalPages);
    if (!Number.isInteger(totalPages) || totalPages < 0) {
      throw new Error(`The ${label.toLowerCase()} pagination response is invalid.`);
    }
    rows.push(...result.content);
    page += 1;
  }
  return rows;
}

async function listArray(endpoint, label) {
  const query = new URLSearchParams({ status: 'ALL' });
  const response = await apiFetch(`${endpoint}?${query.toString()}`, { method: 'GET' });
  const result = await readApiResponse(response, label);
  if (!Array.isArray(result)) throw new Error(`The ${label.toLowerCase()} list response is invalid.`);
  return result;
}

function formatTurnaround(test) {
  if (test.turnaroundHours != null) return `${test.turnaroundHours}h`;
  if (test.turnaroundMinutes != null) return `${test.turnaroundMinutes}m`;
  return '—';
}

export async function getInHouseTests() {
  const records = await listAllPages(TESTS_ENDPOINT, 'Laboratory tests');
  const [sampleTypes, categories] = records.length
    ? await Promise.all([
        listAllPages(SAMPLE_TYPES_ENDPOINT, 'Sample types'),
        listArray(CATEGORIES_ENDPOINT, 'Laboratory categories'),
      ])
    : [[], []];
  const samplesById = new Map(sampleTypes.map(sample => [sample.id, sample.name]));
  const categoriesById = new Map(categories.map(category => [category.id, category.name]));

  return records.map(record => {
    if (!record?.id || !record?.code || !record?.name) {
      throw new Error('A laboratory test response is incomplete.');
    }
    if (record.sampleTypeId && !samplesById.has(record.sampleTypeId)) {
      throw new Error(`Sample type not found for laboratory test ${record.code}.`);
    }
    const status = String(record.status ?? '').toUpperCase();
    if (!['ACTIVE', 'INACTIVE', 'ARCHIVED'].includes(status)) {
      throw new Error(`Unsupported laboratory test status: ${record.status || 'empty'}.`);
    }
    return {
      id: record.id,
      code: record.code,
      name: record.name,
      department: record.reportingDepartment || categoriesById.get(record.categoryId) || '—',
      sample: samplesById.get(record.sampleTypeId) || '—',
      tat: formatTurnaround(record),
      active: status === 'ACTIVE',
      method: record.methodology || '',
      version: record.version,
    };
  });
}

export async function getBranchTestPricing(tests) {
  return Promise.all(tests.map(async test => {
    if (!test.active) return { code: test.code, testId: test.id, price: null, active: false };

    const response = await apiFetch(`${PRICING_ENDPOINT}/${encodeURIComponent(test.id)}`, { method: 'GET' });
    const body = await response.json().catch(() => null);
    if (response.status === 400 && body?.error?.code === 'PRICING_NOT_CONFIGURED') {
      return { code: test.code, testId: test.id, price: null, active: false };
    }
    if (!response.ok || body?.success === false) {
      throw new Error(body?.message || body?.error?.message || `Laboratory pricing request failed (${response.status}).`);
    }

    const effectivePrice = body?.data ?? body;
    const price = Number(effectivePrice?.rate);
    if (effectivePrice?.rate == null || !Number.isFinite(price)) {
      throw new Error(`The effective price response is invalid for laboratory test ${test.code}.`);
    }
    return { code: test.code, testId: test.id, price, active: true };
  }));
}
