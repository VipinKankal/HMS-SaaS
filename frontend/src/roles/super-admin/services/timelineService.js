import { apiFetch } from '../../../services/apiClient';

const BASE = '/api/v1/super-admin';

export const timelineService = {
  getHospitalTimelines: async (hospitalId) => {
    const res = await apiFetch(`${BASE}/hospitals/${hospitalId}/timelines`);
    return res.json();
  },
  getHospitalAuditEvents: async (hospitalId, { correlationId, page, size } = {}) => {
    const params = new URLSearchParams();
    if (correlationId) params.set('correlationId', correlationId);
    if (page) params.set('page', page);
    if (size) params.set('size', size);
    const query = params.toString() ? `?${params.toString()}` : '';
    const res = await apiFetch(`${BASE}/hospitals/${hospitalId}/audit-events${query}`);
    return res.json();
  },
  getBranchTimeline: async (branchId) => {
    const res = await apiFetch(`/api/v1/branches/${branchId}/timeline`);
    return res.json();
  },
};
