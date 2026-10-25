import { apiClient, unwrapApiResponse } from './client';
const get = async (url, params) => unwrapApiResponse(await apiClient.get(url, { params }));
const post = async (url, body) => unwrapApiResponse(await apiClient.post(url, body));
const base = '/owner/ipd-pricing';
export const ipdPricingApi = {
  branches: () => get(`${base}/branches`),
  billingServices: (params) => get(`${base}/billing-services`, params),
  paymentMethods: () => get('/payment-methods', { size: 100 }),
  packageCoverage: (id) => get(`${base}/package-coverage/${id}`),
  publishCoverage: (body) => post(`${base}/package-coverage`, body),
  activations: (id) => get(`/admissions/${id}/packages`),
  packagePreview: (admissionId, packageId) => get(`/admissions/${admissionId}/packages/${packageId}/preview`),
  clinicalConfirmations: (id) => get(`/admissions/${id}/packages/clinical-confirmations`),
  activatePackage: (id, body) => post(`/admissions/${id}/packages/activate`, body),
  catalog: (params) => get(`${base}/catalog`, params),
  overview: (params) => get(`${base}/overview`, params),
  preview: (batch) => post(`${base}/${batch.mode === 'INITIAL' ? 'bulk-initial' : 'bulk-revision'}/preview`, batch),
  adjustments: (rows) => post(`${base}/adjustments/preview`, rows),
  publish: (operationId) => post(`${base}/publish`, { operationId }),
  history: (params) => get(`${base}/history`, params),
  reconciliation: (params) => get(`${base}/reconciliation`, params),
  taxes: (params) => get(`${base}/taxes`, params),
  tax: (body) => post(`${base}/taxes`, body),
  ledger: (id) => get(`/admissions/${id}/billing/ledger`),
  entry: (id, body) => post(`/admissions/${id}/billing/ledger`, body),
  billingPreview: (id) => get(`/admissions/${id}/billing/preview`),
  admissionReconciliation: (id) => get(`/admissions/${id}/billing/reconciliation`),
  payers: (id) => get(`/admissions/${id}/billing/payers`),
  payer: (id, body) => post(`/admissions/${id}/billing/payers`, body),
};
