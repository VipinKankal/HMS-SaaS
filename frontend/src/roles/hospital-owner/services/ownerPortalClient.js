import axios from 'axios';

// The frontend currently has no authenticated session. Both pages explicitly use this demo identity.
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
export function createOwnerApiClient({ baseURL, accessToken }) {
  if (!accessToken) throw new Error('An authenticated access token is required for API mode.');
  return axios.create({
    baseURL,
    timeout: 15000,
    headers: { Authorization: `Bearer ${accessToken}` },
  });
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
