import { apiRequest } from './apiClient';

const BASE_PATH = '/api/v1/owner/doctor-fees';

function responseData(response) {
  if (response?.success === false) throw new Error(response.message || 'The doctor fee request failed.');
  return response?.data ?? response;
}

function mapRecord(item) {
  const effective = item.effective || {};
  const scheduled = item.scheduled || {};
  const newFeeSource = effective.newFee != null
    ? effective
    : scheduled.newFee != null ? scheduled : null;
  const followUpFeeSource = effective.followUpFee != null
    ? effective
    : scheduled.followUpFee != null ? scheduled : null;
  const effectiveDates = [
    effective.newFee != null && effective.effectiveFrom
      ? `New consultation ${new Date(effective.effectiveFrom).toLocaleString('en-IN')}`
      : null,
    effective.followUpFee != null && effective.followUpEffectiveFrom
      ? `Follow-up ${new Date(effective.followUpEffectiveFrom).toLocaleString('en-IN')}`
      : null,
  ].filter(Boolean);
  const scheduledDates = [
    scheduled.newFee != null && scheduled.effectiveFrom
      ? `Next new consultation ${new Date(scheduled.effectiveFrom).toLocaleString('en-IN')}`
      : null,
    scheduled.followUpFee != null && scheduled.followUpEffectiveFrom
      ? `Next follow-up ${new Date(scheduled.followUpEffectiveFrom).toLocaleString('en-IN')}`
      : null,
  ].filter(Boolean);
  return {
    id: item.doctorId,
    doctorId: item.doctorId,
    branchId: item.branchId,
    name: item.name,
    code: item.doctorCode || `DOC-${String(item.doctorId).slice(0, 8).toUpperCase()}`,
    category: item.specialization || 'General',
    unit: 'Consultation',
    price: newFeeSource?.newFee == null ? null : Number(newFeeSource.newFee),
    followUpFee: followUpFeeSource?.followUpFee == null
      ? null
      : Number(followUpFeeSource.followUpFee),
    followUpValidityDays: followUpFeeSource?.followUpValidityDays == null
      ? null
      : Number(followUpFeeSource.followUpValidityDays),
    status: item.pricingStatus === 'PENDING_FEE_SETUP'
      ? 'Unpriced'
      : item.pricingStatus === 'SCHEDULED' || scheduledDates.length ? 'Scheduled' : 'Priced',
    version: newFeeSource?.versionNumber == null
      ? followUpFeeSource?.versionNumber == null ? null : `V${followUpFeeSource.versionNumber}`
      : `V${newFeeSource.versionNumber}`,
    baseVersionId: item.branchBaseVersionId ?? null,
    effectiveVersionId: newFeeSource?.versionId ?? followUpFeeSource?.versionId ?? null,
    newVersionId: newFeeSource?.newVersionId ?? newFeeSource?.versionId ?? null,
    followUpVersionId: followUpFeeSource?.followUpVersionId
      ?? followUpFeeSource?.versionId ?? null,
    effectiveFrom: newFeeSource?.effectiveFrom ?? null,
    followUpEffectiveFrom: followUpFeeSource?.followUpEffectiveFrom ?? null,
    newEffectiveTo: newFeeSource?.newEffectiveTo ?? null,
    followUpEffectiveTo: followUpFeeSource?.followUpEffectiveTo ?? null,
    details: effectiveDates.length || scheduledDates.length
      ? [
          effectiveDates.length ? `Effective ${effectiveDates.join(' · ')}` : null,
          ...scheduledDates,
        ].filter(Boolean).join(' · ')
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
  async drafts() {
    const response = responseData(await apiRequest(`${BASE_PATH}/drafts`));
    if (!Array.isArray(response)) throw new Error('The doctor fee drafts response was invalid.');
    return response;
  },
  async draft(operationId) {
    return responseData(await apiRequest(`${BASE_PATH}/drafts/${encodeURIComponent(operationId)}`));
  },
  async saveDraft(batch) {
    return responseData(await apiRequest(`${BASE_PATH}/drafts`, {
      method: 'POST',
      body: JSON.stringify(batch),
    }));
  },
  async updateDraft(operationId, batch) {
    return responseData(await apiRequest(`${BASE_PATH}/drafts/${encodeURIComponent(operationId)}`, {
      method: 'PUT',
      body: JSON.stringify(batch),
    }));
  },
  async publishDraft(operationId) {
    return responseData(await apiRequest(`${BASE_PATH}/drafts/${encodeURIComponent(operationId)}/publish`, {
      method: 'POST',
    }));
  },
  async deactivate(versionId, consultationType) {
    return responseData(await apiRequest(`${BASE_PATH}/${encodeURIComponent(versionId)}/deactivate`, {
      method: 'POST',
      body: JSON.stringify({ consultationType }),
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
