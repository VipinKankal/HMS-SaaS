export const staffBase = '/api/v1/staff';
export async function read(api, path, params) {
  const response = await api.get(path, { params });
  if (response?.data?.success !== true)
    throw new Error(response?.data?.message || 'The request was not confirmed.');
  return response.data.data;
}
export async function write(api, method, path, payload, params) {
  const requestMethod = String(method || 'post').toLowerCase();
  const response = typeof api.request === 'function'
    ? await api.request({ method: requestMethod, url: path, data: payload, params })
    : await api[requestMethod](path, payload, { params });
  if (response?.data?.success !== true) {
    const error = new Error(response?.data?.error?.message || response?.data?.message || 'The request was not confirmed.');
    error.details = response?.data?.error?.details || response?.data?.details || [];
    throw error;
  }
  return response.data.data;
}
export async function readAll(api, path, params = {}) {
  const result = [];
  for (let page = 0; ; page += 1) {
    const value = await read(api, path, { ...params, page, size: 100 });
    if (Array.isArray(value)) return value;
    if (!value || !Array.isArray(value.content) || !Number.isInteger(value.totalElements))
      throw new Error('Invalid list response.');
    result.push(...value.content);
    if (result.length >= value.totalElements) return result;
    if (!value.content.length) throw new Error('Incomplete list response.');
  }
}
export function assertScope(rows, session, branch) {
  if (!Array.isArray(rows)) throw new Error('Invalid scoped records.');
  for (const row of rows) {
    if (row.organizationId && row.organizationId !== session.user.organizationId)
      throw new Error('Organization access denied.');
    if (row.branchId && row.branchId !== branch.id) throw new Error('Branch access denied.');
    if (row.branchIds && !row.branchIds.includes(branch.id))
      throw new Error('Branch access denied.');
  }
  return rows;
}
export function requireAdmin(session, branch) {
  if (
    !session?.roles?.includes('HOSPITAL_ADMIN') ||
    !session?.user?.organizationId ||
    !branch?.id ||
    !session.branches?.some((item) => item.id === branch.id)
  )
    throw new Error('Sign in as an assigned-branch Hospital Admin.');
}
