import { apiRequest } from './apiClient';
import { servicePricingApi } from './servicePricingApi';

function responseData(response) {
  if (response?.success === false) throw new Error(response.message || 'The pricing request failed.');
  return response?.data ?? response;
}

function mapRecord(item) {
  const price = item.current_price ?? item.selling_price ?? item.latest_price ?? item.price;
  return {
    id: item.id,
    testId: item.id,
    name: item.name,
    code: item.code,
    category: item.category_name || 'Laboratory',
    unit: item.unit || 'Per test',
    price: price == null ? null : Number(price),
    status: item.status !== 'ACTIVE'
      ? 'Inactive'
      : item.pricing_status === 'PRICING_PENDING'
        ? 'Unpriced'
        : 'Priced',
    version: null,
    baseVersionId: item.latest_version_id ?? item.current_version_id ?? null,
    currentVersionId: item.current_version_id ?? null,
    details: item.pricing_status === 'SCHEDULED'
      ? `Scheduled price ${item.scheduled_price ?? ''}`
      : '',
  };
}

export const laboratoryPricingApi = {
  list: async (branchId, search = '') => {
    const response = responseData(await servicePricingApi.getLaboratoryPricing(branchId, search));
    if (!Array.isArray(response)) throw new Error('The laboratory pricing catalog response was invalid.');
    return response.map(mapRecord);
  },
  preview: async (rows) => {
    const response = responseData(await apiRequest('/api/v1/laboratory/pricing/preview', {
      method: 'POST',
      body: JSON.stringify(rows),
    }));
    if (!response?.valid) {
      throw new Error(response?.rows?.flatMap((row) => row.errors || []).join(' ') || 'The price preview was rejected.');
    }
    return response;
  },
  publish: async (operationId) => responseData(await apiRequest(
    `/api/v1/laboratory/pricing/operations/${encodeURIComponent(operationId)}/publish`,
    { method: 'POST' }
  )),
  history: async (branchId, record) => {
    const query = branchId ? `?branchId=${encodeURIComponent(branchId)}` : '';
    const response = responseData(await apiRequest(
      `/api/v1/laboratory/pricing/history/${encodeURIComponent(record.testId)}${query}`
    ));
    if (!Array.isArray(response)) throw new Error('The laboratory price history response was invalid.');
    return response;
  },
};
