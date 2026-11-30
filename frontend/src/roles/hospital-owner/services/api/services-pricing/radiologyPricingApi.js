import { apiRequest } from './apiClient';
import { servicePricingApi } from './servicePricingApi';

function responseData(response) {
  if (response?.success === false) throw new Error(response.message || 'The pricing request failed.');
  return response?.data ?? response;
}

function mapRecord(item) {
  return {
    id: item.id,
    procedureId: item.id,
    name: item.name,
    code: item.code,
    category: item.category || item.modality || 'Radiology',
    unit: 'Per procedure',
    price: item.current_price == null ? null : Number(item.current_price),
    status: item.status !== 'ACTIVE'
      ? 'Inactive'
      : item.pricing_status === 'PRICING_PENDING' || item.current_price == null
        ? 'Unpriced'
        : 'Priced',
    version: null,
    baseVersionId: item.latest_version_id ?? item.current_version_id ?? null,
    currentVersionId: item.current_version_id ?? null,
    scheduledPrice: item.scheduled_price == null ? null : Number(item.scheduled_price),
    scheduledFrom: item.scheduled_from ?? null,
  };
}

export const radiologyPricingApi = {
  list: async (branchId, search = '') => {
    const response = responseData(await servicePricingApi.getRadiologyPricing(branchId, search));
    if (!Array.isArray(response)) throw new Error('The radiology pricing catalog response was invalid.');
    return response.map(mapRecord);
  },
  preview: async (batch) => {
    const response = responseData(await apiRequest('/api/v1/owner/radiology-pricing/preview', {
      method: 'POST',
      body: JSON.stringify(batch),
    }));
    if (!response?.valid) {
      throw new Error(response?.rows?.flatMap((row) => row.errors || []).join(' ') || 'The price preview was rejected.');
    }
    return response;
  },
  publish: async (operationId) => responseData(await apiRequest(
    `/api/v1/owner/radiology-pricing/operations/${encodeURIComponent(operationId)}/publish`,
    { method: 'POST' }
  )),
  history: async (branchId, record) => {
    const query = new URLSearchParams();
    if (record?.procedureId) query.set('procedureId', record.procedureId);
    if (branchId) query.set('branchId', branchId);
    const response = responseData(await apiRequest(
      `/api/v1/owner/radiology-pricing/history${query.size ? `?${query}` : ''}`
    ));
    if (!Array.isArray(response)) throw new Error('The radiology price history response was invalid.');
    return response;
  },
};
