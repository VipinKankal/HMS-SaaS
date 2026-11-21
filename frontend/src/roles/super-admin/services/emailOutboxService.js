import { apiFetch } from '../../../services/apiClient';

const BASE = '/api/v1/super-admin';

export const emailOutboxService = {
  listEmails: async ({ correlationId, correlationType, status } = {}) => {
    const params = new URLSearchParams();
    if (correlationId) params.set('correlationId', correlationId);
    if (correlationType) params.set('correlationType', correlationType);
    if (status) params.set('status', status);
    const query = params.toString() ? `?${params.toString()}` : '';
    const res = await apiFetch(`${BASE}/emails${query}`);
    return res.json();
  },
};
