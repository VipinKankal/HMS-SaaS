import { apiRequest } from './apiClient';
import { servicePricingApi } from './servicePricingApi';

const BASE_PATH = '/api/v1/owner/ipd-pricing';

function responseData(response) {
  if (response?.success === false) throw new Error(response.message || 'The pricing request failed.');
  return response?.data ?? response;
}

function mapRecord(item) {
  return {
    id: item.service_id,
    serviceId: item.service_id,
    kind: item.kind || 'IPD_PACKAGE',
    name: item.name,
    code: item.code,
    category: item.category || 'IPD Package',
    unit: 'Per admission',
    price: item.current_price == null
      ? item.applicable_price == null ? null : Number(item.applicable_price)
      : Number(item.current_price),
    status: item.status === 'INACTIVE'
      ? 'Inactive'
      : item.pricing_status === 'PRICING_REQUIRED'
        ? 'Unpriced'
        : 'Priced',
    version: item.version_number == null ? null : `V${item.version_number}`,
    baseVersionId: item.base_version_id ?? null,
    definitionVersionId: item.definition_version_id ?? null,
    currentVersionId: item.current_version_id ?? null,
  };
}

export const ipdPricingApi = {
  async branches() {
    const response = responseData(await apiRequest(`${BASE_PATH}/branches`));
    if (!Array.isArray(response)) throw new Error('The branch list response was invalid.');
    return response.map((branch) => ({ id: String(branch.id), name: branch.name }));
  },
  async list(branchId, search = '') {
    if (!branchId) throw new Error('Select a branch to load IPD package pricing.');
    const response = responseData(await servicePricingApi.getIpdPricing(branchId, search));
    if (!Array.isArray(response?.items)) throw new Error('The IPD package catalog response was invalid.');
    return response.items.map(mapRecord);
  },
  preview: async (batch) => {
    const response = responseData(await apiRequest(`${BASE_PATH}/revisions/preview`, {
      method: 'POST',
      body: JSON.stringify(batch),
    }));
    if (!response?.valid) {
      throw new Error(response?.rows?.flatMap((row) => row.errors || []).join(' ') || 'The price preview was rejected.');
    }
    return response;
  },
  publish: async (operationId) => responseData(await apiRequest(`${BASE_PATH}/publish`, {
    method: 'POST',
    body: JSON.stringify({ operationId }),
  })),
  history: async (branchId, record) => {
    const query = new URLSearchParams({
      kind: record.kind || 'IPD_PACKAGE',
      serviceId: record.serviceId,
      branchId,
    });
    const response = responseData(await apiRequest(`${BASE_PATH}/history?${query}`));
    if (!Array.isArray(response?.items)) throw new Error('The IPD price history response was invalid.');
    return response.items;
  },
};
