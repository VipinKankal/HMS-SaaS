import { apiClient, unwrapApiResponse } from '../lib/axios';

export async function login({ email, password, rememberMe }) {
  const response = await apiClient.post('/auth/login', { email, password, rememberMe });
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