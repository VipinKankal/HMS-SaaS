import { apiFetch } from '../../../../../services/apiClient';

const PAGE_SIZE = 100;

async function readApiResponse(response, label) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(body?.message || body?.error?.message || `${label} request failed (${response.status}).`);
  }
  return body?.data ?? body;
}

async function listAll(endpoint, label, params = {}) {
  const items = [];
  let page = 0;
  let totalPages = 1;
  while (page < totalPages) {
    const query = new URLSearchParams({ ...params, page: String(page), size: String(PAGE_SIZE) });
    const response = await apiFetch(`${endpoint}?${query.toString()}`, { method: 'GET' });
    const result = await readApiResponse(response, label);
    if (!Array.isArray(result?.content)) throw new Error(`The ${label.toLowerCase()} response is invalid.`);
    items.push(...result.content);
    totalPages = Number(result.totalPages);
    if (!Number.isInteger(totalPages) || totalPages < 0) {
      throw new Error(`The ${label.toLowerCase()} pagination response is invalid.`);
    }
    page += 1;
  }
  return items;
}

export async function getHospitalAdminDashboard() {
  const [dashboardResponse, branchesResponse, labTests, radiologyServices] = await Promise.all([
    apiFetch('/api/v1/staff/dashboard', { method: 'GET' }),
    apiFetch('/api/v1/me/branches', { method: 'GET' }),
    listAll('/api/v1/lab-test-masters', 'Laboratory services', { status: 'ACTIVE' }),
    listAll('/api/v1/radiology/procedures', 'Radiology services', { status: 'ACTIVE' }),
  ]);
  const dashboard = await readApiResponse(dashboardResponse, 'Dashboard');
  const branches = await readApiResponse(branchesResponse, 'Branch assignments');
  if (!Array.isArray(branches) || !Array.isArray(dashboard?.branchIds)) {
    throw new Error('The Hospital Admin dashboard response is incomplete.');
  }
  return {
    dashboard,
    branches,
    activeServices: labTests.length + radiologyServices.length,
  };
}
