import { apiRequest } from './apiClient';

const BASE_PATH = '/api/v1/owner/doctor-fees';

function responseData(response) {
  if (response?.success === false) throw new Error(response.message || 'The doctor fee request failed.');
  return response?.data ?? response;
}

function mapRecord(item) {
  const effective = item.effective;
  return {
    id: item.doctorId,
    doctorId: item.doctorId,
    branchId: item.branchId,
    name: item.name,
    code: item.doctorCode || `DOC-${String(item.doctorId).slice(0, 8).toUpperCase()}`,
    category: item.specialization || 'General',
    unit: 'Consultation',
    price: effective?.newFee == null ? null : Number(effective.newFee),
    followUpFee: effective?.followUpFee == null ? null : Number(effective.followUpFee),
    status: item.pricingStatus === 'PENDING_FEE_SETUP' ? 'Unpriced' : 'Priced',
    version: effective?.versionNumber == null ? null : `V${effective.versionNumber}`,
    baseVersionId: item.branchBaseVersionId ?? null,
    effectiveVersionId: effective?.versionId ?? null,
    details: effective?.effectiveFrom
      ? `Effective ${new Date(effective.effectiveFrom).toLocaleString('en-IN')}`
      : 'No current fee configured',
  };
}

export const doctorFeeApi = {
  async branches() {
    const response = responseData(await apiRequest('/api/v1/owner/ipd-pricing/branches'));
    if (!Array.isArray(response)) throw new Error('The branch list response was invalid.');
    return response.map((branch) => ({ id: String(branch.id), name: branch.name }));
  },
  async list(branchId, search = '', page = 0, size = 100) {
    const query = new URLSearchParams();
    if (branchId) query.set('branchId', branchId);
    if (search) query.set('search', search);
    query.set('page', String(page));
    query.set('size', String(size));
    const response = responseData(await apiRequest(`${BASE_PATH}?${query}`));
    if (!Array.isArray(response?.items)) throw new Error('The doctor fee catalog response was invalid.');
    return response.items.map(mapRecord);
  },
  async preview(batch) {
    const response = responseData(await apiRequest(`${BASE_PATH}/preview`, {
      method: 'POST',
      body: JSON.stringify(batch),
    }));
    if (!response?.valid) {
      throw new Error(response?.rows?.flatMap((row) => row.errors || []).join(' ') || 'The fee preview was rejected.');
    }
    return response;
  },
  async publish(operationId) {
    return responseData(await apiRequest(`${BASE_PATH}/publish`, {
      method: 'POST',
      body: JSON.stringify({ operationId }),
    }));
  },
  async history(branchId, record) {
    const query = new URLSearchParams();
    if (branchId) query.set('branchId', branchId);
    if (record?.doctorId) query.set('doctorId', record.doctorId);
    const response = responseData(await apiRequest(`${BASE_PATH}/history?${query}`));
    if (!Array.isArray(response)) throw new Error('The doctor fee history response was invalid.');
    return response;
  },
};
