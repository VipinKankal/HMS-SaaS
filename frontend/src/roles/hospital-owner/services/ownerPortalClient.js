export const ownerDemoContext = Object.freeze({
  role: 'HOSPITAL_OWNER',
  organizationId: 'demo-aarogya-001',
});
export function requireOwner(context) {
  if (
    context?.role !== 'HOSPITAL_OWNER' ||
    typeof context.organizationId !== 'string' ||
    !context.organizationId.trim()
  )
    throw new Error('Authorized Hospital Owner context is required.');
}
export function requireOwned(records, context) {
  requireOwner(context);
  if (
    !Array.isArray(records) ||
    records.some((record) => record.organizationId !== context.organizationId)
  )
    throw new Error('Organization access denied.');
  return records;
}
export function createOwnerApiClient({ accessToken }) {
  if (!accessToken) throw new Error('An authenticated access token is required for API mode.');
  const request = async (path, options = {}) => {
    const { apiFetch } = await import('../../../services/apiClient.js');
    const response = await apiFetch(path, options);
    const data = await response.json().catch(() => ({}));
    const result = { data, status: response.status, ok: response.ok };
    if (!response.ok) {
      const apiError = data.error || {};
      const message = apiError.message || data.message || 'The server rejected this request.';
      const failure = new Error(message);
      failure.code = apiError.code;
      failure.response = result;
      throw failure;
    }
    return result;
  };
  const withParams = (path, params) => {
    if (!params || Object.keys(params).length === 0) return path;
    const query = new URLSearchParams(
      Object.entries(params).filter(([, value]) => value !== undefined && value !== null)
    ).toString();
    return query ? `${path}${path.includes('?') ? '&' : '?'}${query}` : path;
  };
  return {
    get: (path, config = {}) => request(withParams(path, config.params), { signal: config.signal }),
    post: (path, body, config = {}) => request(path, {
      method: 'POST',
      signal: config.signal,
      headers: { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    }),
    put: (path, body, config = {}) => request(path, {
      method: 'PUT',
      signal: config.signal,
      headers: { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    }),
    patch: (path, body, config = {}) => request(path, {
      method: 'PATCH',
      signal: config.signal,
      headers: { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    }),
    delete: (path, config = {}) => request(path, { method: 'DELETE', signal: config.signal }),
  };
}
export function unwrapOwnerResponse(response) {
  if (response.data?.success !== true)
    throw new Error(response.data?.message || 'The server did not confirm this request.');
  return response.data.data;
}
export function ownerErrorMessage(error) {
  return (
    error?.response?.data?.message ||
    error?.message ||
    'Unable to complete the request. Please try again.'
  );
}
