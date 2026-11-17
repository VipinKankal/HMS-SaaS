import { unwrapOwnerResponse } from './ownerPortalClient.js';

const get = async (api, path, params) => {
  if (!api)
    throw new Error(
      'Authenticated backend connection is not configured. Live metrics are unavailable.'
    );
  return unwrapOwnerResponse(await api.get(path, { params }));
};
export const ownerBackendApi = {
  ipdBranches: (api) => get(api, '/api/v1/owner/ipd-pricing/branches'),
  pricingCatalog: async (api, module, branchId) => {
    if (module === 'laboratory') return get(api, '/api/v1/laboratory/pricing', { branchId });
    if (module === 'radiology') return get(api, '/api/v1/owner/radiology-pricing/services', { branchId });
    if (['ward', 'room', 'bed', 'package'].includes(module)) {
      const items = [];
      for (let page = 0; ; page += 1) {
        const result = await get(api, '/api/v1/owner/ipd-pricing/catalog', {
          branchId, kind: `IPD_${module.toUpperCase()}`, size: 100, page,
        });
        items.push(...result.items);
        if (items.length >= result.totalElements || !result.items.length) break;
      }
      return items;
    }
    throw new Error('Unsupported pricing category.');
  },
  pricingHistory: async (api, module, serviceId, branchId) => {
    if (module === 'laboratory')
      return get(api, `/api/v1/laboratory/pricing/history/${encodeURIComponent(serviceId)}`, { branchId });
    if (module === 'radiology')
      return get(api, '/api/v1/owner/radiology-pricing/history', { procedureId: serviceId, branchId });
    if (['ward', 'room', 'bed', 'package'].includes(module)) {
      const items = [];
      for (let page = 0; ; page += 1) {
        const result = await get(api, '/api/v1/owner/ipd-pricing/history', {
          kind: `IPD_${module.toUpperCase()}`, serviceId, branchId, size: 100, page,
        });
        items.push(...result.items);
        if (items.length >= result.totalElements || !result.items.length) break;
      }
      return items;
    }
    throw new Error('Unsupported pricing category.');
  },
  async previewPricing(api, module, item, change) {
    const { serviceId, branchId, baseVersionId, definitionVersionId } = item;
    const { price, effectiveFrom, reason } = change;
    if (module === 'laboratory')
      return unwrapOwnerResponse(await api.post('/api/v1/laboratory/pricing/preview', [{
        testId: serviceId, branchId, price, sellingPrice: price, effectiveFrom, reason, baseVersionId,
      }]));
    if (module === 'radiology')
      return unwrapOwnerResponse(await api.post('/api/v1/owner/radiology-pricing/preview', {
        mode: baseVersionId ? 'REVISION' : 'INITIAL', adjustment: 'EXACT',
        rows: [{ procedureId: serviceId, branchId, amount: price, effectiveFrom, reason, baseVersionId }],
      }));
    if (['ward', 'room', 'bed', 'package'].includes(module))
      return unwrapOwnerResponse(await api.post('/api/v1/owner/ipd-pricing/initial/preview', {
        mode: baseVersionId ? 'REVISION' : 'INITIAL',
        rows: [{ kind: `IPD_${module.toUpperCase()}`, serviceId, branchId,
          price, effectiveFrom, reason, baseVersionId, definitionVersionId }],
      }));
    throw new Error('Unsupported pricing category.');
  },
  async publishPricing(api, module, operationId) {
    if (module === 'laboratory')
      return unwrapOwnerResponse(await api.post(`/api/v1/laboratory/pricing/operations/${encodeURIComponent(operationId)}/publish`));
    if (module === 'radiology')
      return unwrapOwnerResponse(await api.post(`/api/v1/owner/radiology-pricing/operations/${encodeURIComponent(operationId)}/publish`));
    if (['ward', 'room', 'bed', 'package'].includes(module))
      return unwrapOwnerResponse(await api.post('/api/v1/owner/ipd-pricing/publish', { operationId }));
    throw new Error('Unsupported pricing category.');
  },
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
