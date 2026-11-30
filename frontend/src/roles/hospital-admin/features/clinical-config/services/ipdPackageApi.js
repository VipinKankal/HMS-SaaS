import { apiFetch } from '../../../../../services/apiClient';

const PACKAGE_ENDPOINT = '/api/v1/hospital-admin/ipd-packages';
const OPTIONS_ENDPOINT = '/api/v1/hospital-admin/ipd-package-options';
const PAGE_SIZE = 100;
const PACKAGE_STATUSES = {
  DRAFT: 'Draft',
  ACTIVE: 'Active',
  INACTIVE: 'Inactive',
  ARCHIVED: 'Archived',
};

function readOptionList(value, label) {
  if (!Array.isArray(value)) {
    throw new Error(`The IPD package ${label} options response is invalid.`);
  }
  return value.map((option) => {
    if (!option?.id || !option?.name) {
      throw new Error(`An IPD package ${label} option is incomplete.`);
    }
    return option;
  });
}

function normalizePackage(record) {
  const status = String(record?.status ?? '').toUpperCase();
  if (!record?.id || !record?.code || !record?.name || !PACKAGE_STATUSES[status]) {
    throw new Error('The IPD package response is incomplete.');
  }

  const includedServices = Array.isArray(record.includedServices) ? record.includedServices : [];
  return {
    ...record,
    category: record.category || '',
    status: PACKAGE_STATUSES[status],
    duration: record.includedDays,
    inclusions: includedServices.map((service) => service.serviceName).filter(Boolean),
    includedServices,
    isLive: true,
  };
}

async function readApiResponse(response) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(
      body?.message || body?.error?.message || `IPD package request failed (${response.status}).`
    );
  }
  return body?.data ?? body;
}

export async function listIpdPackages({ signal, status = 'ALL' } = {}) {
  const packages = [];
  let page = 0;
  let totalPages = 1;

  while (page < totalPages) {
    const response = await apiFetch(`${PACKAGE_ENDPOINT}?status=${encodeURIComponent(status)}&page=${page}&size=${PAGE_SIZE}`, {
      method: 'GET',
      signal,
    });
    const result = await readApiResponse(response);
    const content = Array.isArray(result) ? result : result?.content;
    if (!Array.isArray(content)) {
      throw new Error('The IPD package list response is invalid.');
    }

    packages.push(...content.map(normalizePackage));
    totalPages = Array.isArray(result) ? 1 : Number(result.totalPages);
    if (!Number.isInteger(totalPages) || totalPages < 0) {
      throw new Error('The IPD package pagination response is invalid.');
    }
    page += 1;
  }

  return packages;
}

export async function getIpdPackageOptions({ signal } = {}) {
  const response = await apiFetch(OPTIONS_ENDPOINT, { method: 'GET', signal });
  const result = await readApiResponse(response);
  return {
    departments: readOptionList(result?.departments, 'department'),
    laboratoryTests: readOptionList(result?.laboratoryTests, 'laboratory service'),
    radiologyServices: readOptionList(result?.radiologyServices, 'radiology service'),
  };
}

function toPackageRequest(packageDraft, code = null) {
  return {
    name: packageDraft.name.trim(),
    code,
    category: packageDraft.category,
    departmentId: packageDraft.departmentId,
    description: packageDraft.description.trim(),
    roomCategory: packageDraft.roomCategory.trim(),
    bedCategory: packageDraft.bedCategory.trim() || null,
    includedDays: Number(packageDraft.includedDays),
    coverageStartRule: packageDraft.coverageStartRule.trim(),
    accommodationNotes: packageDraft.accommodationNotes.trim() || null,
    clinicalEligibilityNotes: packageDraft.clinicalEligibilityNotes.trim() || null,
    exclusions: packageDraft.exclusions.trim() || '',
    additionalChargesNotes: packageDraft.additionalChargesNotes.trim() || null,
    internalNotes: packageDraft.internalNotes.trim() || null,
    includedServices: packageDraft.includedServices.map((service) => ({
      serviceType: service.serviceType,
      serviceId: service.serviceId,
      quantity: Number(service.quantity),
      coverageNotes: service.coverageNotes.trim() || null,
    })),
    status: packageDraft.status.toUpperCase(),
  };
}

async function savePackageRequest(url, method, packageDraft, code = null) {
  const response = await apiFetch(url, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(toPackageRequest(packageDraft, code)),
  });

  return normalizePackage(await readApiResponse(response));
}

export function createIpdPackage(packageDraft) {
  return savePackageRequest(PACKAGE_ENDPOINT, 'POST', packageDraft);
}

export function createIpdPackageVersion(id, packageDraft) {
  return savePackageRequest(
    `${PACKAGE_ENDPOINT}/${encodeURIComponent(id)}/versions`,
    'POST',
    packageDraft,
    packageDraft.code
  );
}

export async function changeIpdPackageStatus(id, status, reason) {
  const response = await apiFetch(`${PACKAGE_ENDPOINT}/${encodeURIComponent(id)}/status`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status: status.toUpperCase(), reason: reason.trim() }),
  });
  return normalizePackage(await readApiResponse(response));
}

export async function archiveIpdPackage(id, reason) {
  const response = await apiFetch(`${PACKAGE_ENDPOINT}/${encodeURIComponent(id)}`, {
    method: 'DELETE',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status: 'ARCHIVED', reason: reason.trim() }),
  });
  return normalizePackage(await readApiResponse(response));
}

export async function permanentlyDeleteIpdPackage(id) {
  const response = await apiFetch(`${PACKAGE_ENDPOINT}/${encodeURIComponent(id)}/permanent`, {
    method: 'DELETE',
  });
  return readApiResponse(response);
}
