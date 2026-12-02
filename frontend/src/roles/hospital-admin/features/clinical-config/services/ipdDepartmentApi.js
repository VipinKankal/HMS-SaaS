import { apiFetch } from '../../../../../services/apiClient';
import { getSessionManager } from '../../../../../services/sessionManager';

const DEPARTMENT_ENDPOINT = '/api/v1/departments';
const PAGE_SIZE = 100;

function readBranchId() {
  const auth = getSessionManager('HOSPITAL_ADMIN').getAuth();
  if (auth?.branchId) return auth.branchId;

  if (auth?.accessToken) {
    try {
      const payload = auth.accessToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      const claims = JSON.parse(atob(payload.padEnd(4 * Math.ceil(payload.length / 4), '=')));
      if (claims?.branchId) return claims.branchId;
    } catch {
      throw new Error('The active hospital branch could not be read from your session.');
    }
  }

  throw new Error('The active hospital branch is unavailable.');
}

function normalizeDepartment(department) {
  const status = String(department?.status ?? '').toUpperCase();
  if (!department?.id || !department?.code || !department?.name || !['ACTIVE', 'INACTIVE'].includes(status)) {
    throw new Error('The department response is incomplete.');
  }

  return {
    ...department,
    status: status === 'ACTIVE' ? 'Active' : 'Inactive',
    isLive: true,
  };
}

async function readApiResponse(response) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(
      body?.message || body?.error?.message || `Department request failed (${response.status}).`
    );
  }
  return body?.data ?? body;
}

export async function listIpdDepartments({ signal } = {}) {
  const departments = [];
  let page = 0;
  let totalPages = 1;
  const branchId = readBranchId();

  while (page < totalPages) {
    const params = new URLSearchParams({
      branchId,
      page: String(page),
      size: String(PAGE_SIZE),
    });
    const response = await apiFetch(`${DEPARTMENT_ENDPOINT}?${params.toString()}`, {
      method: 'GET',
      signal,
    });
    const result = await readApiResponse(response);
    if (!Array.isArray(result?.content)) {
      throw new Error('The department list response is invalid.');
    }

    departments.push(...result.content.map(normalizeDepartment));
    totalPages = Number(result.totalPages);
    if (!Number.isInteger(totalPages) || totalPages < 0) {
      throw new Error('The department pagination response is invalid.');
    }
    page += 1;
  }

  return departments;
}

function toDepartmentRequest(department) {
  return {
    name: department.name.trim(),
    code: department.code.trim(),
    description: department.description?.trim() || null,
    status: String(department.status || 'Active').toUpperCase(),
  };
}

export async function createIpdDepartment(department) {
  const response = await apiFetch(DEPARTMENT_ENDPOINT, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(toDepartmentRequest(department)),
  });
  return normalizeDepartment(await readApiResponse(response));
}

export async function updateIpdDepartment(department) {
  const response = await apiFetch(`${DEPARTMENT_ENDPOINT}/${encodeURIComponent(department.id)}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(toDepartmentRequest(department)),
  });
  return normalizeDepartment(await readApiResponse(response));
}

export async function changeIpdDepartmentStatus(id, status) {
  const response = await apiFetch(`${DEPARTMENT_ENDPOINT}/${encodeURIComponent(id)}/status`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status: String(status).toUpperCase() }),
  });
  return normalizeDepartment(await readApiResponse(response));
}
