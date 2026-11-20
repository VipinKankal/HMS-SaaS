import { apiFetch } from '../../../services/apiClient';

const BASE = '/api/v1/super-admin';

export const hospitalUrlService = {
  getUrl: async (hospitalId) => {
    const res = await apiFetch(`${BASE}/hospitals/${hospitalId}/url`);
    return res.json();
  },
  reserveUrl: async (hospitalId, { urlSlug, fullUrl }, idempotencyKey) => {
    const res = await apiFetch(`${BASE}/hospitals/${hospitalId}/url`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        'Idempotency-Key': idempotencyKey,
      },
      body: JSON.stringify({ urlSlug, fullUrl }),
    });
    return res.json();
  },
  lockUrl: async (hospitalId, idempotencyKey) => {
    const res = await apiFetch(`${BASE}/hospitals/${hospitalId}/url/lock`, {
      method: 'POST',
      headers: { 'Idempotency-Key': idempotencyKey },
    });
    return res.json();
  },
  unlockUrl: async (hospitalId, idempotencyKey) => {
    const res = await apiFetch(`${BASE}/hospitals/${hospitalId}/url/unlock`, {
      method: 'POST',
      headers: { 'Idempotency-Key': idempotencyKey },
    });
    return res.json();
  },
  getUrlHistory: async (hospitalId) => {
    const urlRes = await apiFetch(`${BASE}/hospitals/${hospitalId}/url`);
    const urlData = await urlRes.json();
    const urlId = urlData.data?.id;
    if (!urlId) return { success: true, data: [] };
    const res = await apiFetch(`${BASE}/hospitals/${hospitalId}/url/history`);
    return res.json();
  },
};
