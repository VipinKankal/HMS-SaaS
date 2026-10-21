import { apiClient, unwrapApiResponse } from '../api/client';

export async function login({ email, password, rememberMe, organizationId, mfaCode }) {
  // The backend derives the organization from the trusted hospital hostname. `organizationId`
  // is retained only for the platform login and can never override a hospital hostname.
  const response = await apiClient.post('/auth/login', { email, password, organizationId, mfaCode });
  const authData = unwrapApiResponse(response);
  return authData;
}

export async function refreshToken() {
  const response = await apiClient.post('/auth/refresh');
  const data = unwrapApiResponse(response);
  return data;
}

export async function forgotPassword({ email }) {
  const response = await apiClient.post('/auth/forgot-password', { email });
  return unwrapApiResponse(response);
}

export async function resetPassword({ token, password }) {
  const response = await apiClient.post('/auth/reset-password', { token, password });
  return unwrapApiResponse(response);
}
