import { unwrapOwnerResponse } from './ownerPortalClient.js';

const get = async (api, path, params) => {
  if (!api)
    throw new Error(
      'Authenticated backend connection is not configured. Live metrics are unavailable.'
    );
  return unwrapOwnerResponse(await api.get(path, { params }));
};
export const ownerBackendApi = {
  dashboard: (api) => get(api, '/api/v1/owner/dashboard'),
  organization: (api) => get(api, '/api/v1/owner/organization'),
  reports: (api, params) => get(api, '/api/v1/owner/reports', params),
  operations: (api, params) => get(api, '/api/v1/owner/monitoring/opd-ipd', params),
  doctors: (api, params) => get(api, '/api/v1/owner/monitoring/doctors', params),
  plans: (api) => get(api, '/api/v1/owner/available-branch-plans'),
  onboardingByBranch: (api, branchId) => get(api, `/api/v1/owner/onboarding/branch/${encodeURIComponent(branchId)}`),
  async decideSiteVisitRecommendation(api, onboardingId, decision, reason) {
    return unwrapOwnerResponse(await api.post(`/api/v1/owner/onboarding/${encodeURIComponent(onboardingId)}/plan-recommendation/decision`, { decision, reason }));
  },
  catalog: (api, params) => get(api, '/api/v1/owner/pricing/catalog', params),
  versions: (api, params) => get(api, '/api/v1/owner/pricing/versions', params),
  audit: (api, params) => get(api, '/api/v1/audit-logs', params),
  async createVersion(api, payload) {
    return unwrapOwnerResponse(await api.post('/api/v1/owner/pricing/versions', payload));
  },
  async cancelVersion(api, id) {
    return unwrapOwnerResponse(
      await api.post(`/api/v1/owner/pricing/versions/${encodeURIComponent(id)}/cancel`)
    );
  },
  notifications: (api, params) => get(api, '/api/v1/notifications', params),
  unreadCount: (api) => get(api, '/api/v1/notifications/unread-count'),
  async notificationAction(api, action, id) {
    const suffix = {
      'read-all': 'read-all',
      'clear-all': 'clear-all',
      read: `${encodeURIComponent(id)}/read`,
      clear: `${encodeURIComponent(id)}/clear`,
    }[action];
    if (!suffix) throw new Error('Unsupported notification action.');
    return unwrapOwnerResponse(await api.post(`/api/v1/notifications/${suffix}`));
  },
};
