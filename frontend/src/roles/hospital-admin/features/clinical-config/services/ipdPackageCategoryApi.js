import { apiFetch } from '../../../../../services/apiClient';

const CATEGORY_ENDPOINT = '/api/v1/hospital-admin/ipd-package-categories';
const PAGE_SIZE = 100;

function normalizeCategory(category) {
  const status = String(category?.status ?? '').toUpperCase();
  if (
    !category?.id ||
    !category?.code ||
    !category?.name ||
    !['ACTIVE', 'INACTIVE', 'ARCHIVED'].includes(status)
  ) {
    throw new Error('The IPD package category response is incomplete.');
  }

  return {
    ...category,
    status: status === 'ACTIVE' ? 'Active' : status === 'INACTIVE' ? 'Inactive' : 'Archived',
    isLive: true,
  };
}

async function readApiResponse(response) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(
      body?.message ||
        body?.error?.message ||
        `IPD package category request failed (${response.status}).`
    );
  }
  return body?.data ?? body;
}

export async function listIpdPackageCategories({ signal, status = 'ALL' } = {}) {
  const categories = [];
  let page = 0;
  let totalPages = 1;

  while (page < totalPages) {
    const response = await apiFetch(`${CATEGORY_ENDPOINT}?status=${encodeURIComponent(status)}&page=${page}&size=${PAGE_SIZE}`, {
      method: 'GET',
      signal,
    });
    const result = await readApiResponse(response);
    const content = Array.isArray(result) ? result : result?.content;
    if (!Array.isArray(content)) {
      throw new Error('The IPD package category list response is invalid.');
    }

    categories.push(...content.map(normalizeCategory));
    totalPages = Array.isArray(result) ? 1 : Number(result.totalPages);
    if (!Number.isInteger(totalPages) || totalPages < 0) {
      throw new Error('The IPD package category pagination response is invalid.');
    }
    page += 1;
  }

  return categories;
}

export async function createIpdPackageCategory(category) {
  const response = await apiFetch(CATEGORY_ENDPOINT, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      name: category.name.trim(),
      description: category.description?.trim() || null,
      status: String(category.status || 'Active').toUpperCase(),
    }),
  });

  return normalizeCategory(await readApiResponse(response));
}

export async function updateIpdPackageCategory(category) {
  const response = await apiFetch(`${CATEGORY_ENDPOINT}/${category.id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      name: category.name.trim(),
      description: category.description?.trim() || null,
      status: String(category.status || 'Active').toUpperCase(),
    }),
  });

  return normalizeCategory(await readApiResponse(response));
}

export async function changeIpdPackageCategoryStatus(id, status, reason) {
  const response = await apiFetch(`${CATEGORY_ENDPOINT}/${id}/status`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status: String(status).toUpperCase(), reason: reason.trim() }),
  });

  return normalizeCategory(await readApiResponse(response));
}

export async function archiveIpdPackageCategory(id, reason) {
  const response = await apiFetch(`${CATEGORY_ENDPOINT}/${id}`, {
    method: 'DELETE',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status: 'ARCHIVED', reason: reason.trim() }),
  });
  return normalizeCategory(await readApiResponse(response));
}

export async function permanentlyDeleteIpdPackageCategory(id) {
  const response = await apiFetch(`${CATEGORY_ENDPOINT}/${encodeURIComponent(id)}/permanent`, {
    method: 'DELETE',
  });
  return readApiResponse(response);
}
