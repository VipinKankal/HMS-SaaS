import { apiClient, unwrapApiResponse } from './client';
const get = async (url, params) => unwrapApiResponse(await apiClient.get(url, { params }));
const post = async (url, body) => unwrapApiResponse(await apiClient.post(url, body));
const put = async (url, body) => unwrapApiResponse(await apiClient.put(url, body));
const del = async (url) => unwrapApiResponse(await apiClient.delete(url));
const patch = async (url, body) => unwrapApiResponse(await apiClient.patch(url, body));

export const laboratoryApi = {
  analytics: (params) => get('/laboratory/pricing/analytics', params),
  importPreview: async (file) => { const form = new FormData(); form.append('file', file); return unwrapApiResponse(await apiClient.post('/laboratory/pricing/import/preview', form)); },
  download: async (path, params) => (await apiClient.get('/laboratory/pricing/' + path, { params, responseType: 'blob' })).data,
  catalog: (params) => get('/laboratory/pricing', params),
  previewAdjustments: (rows) => post('/laboratory/pricing/adjustments/preview', rows),
  preview: (rows) => post('/laboratory/pricing/preview', rows),
  publish: (id) => post(`/laboratory/pricing/operations/${id}/publish`),
  history: (id, branchId) => get(`/laboratory/pricing/history/${id}`, { branchId: branchId || undefined }),
  tests: (params) => get('/lab-test-masters', params),
  createTest: (body) => post('/lab-test-masters', body),
  createTestsBulk: (body) => post('/lab-test-masters/bulk', body),
  updateTestsBulk: (body) => patch('/lab-test-masters/bulk', body),
  updateTest: async (id, body) => unwrapApiResponse(await apiClient.put(`/lab-test-masters/${id}`, body)),
  status: async (id, status) => unwrapApiResponse(await apiClient.patch(`/lab-test-masters/${id}/status`, { status })),
  samples: () => get('/sample-types', { size: 100 }),
  categories: (params) => get('/lab-test-categories', params),
  billingUnits: () => get('/lab-billing-units', { size: 100 }),
  // Laboratory packages (Hospital Admin catalog)
  packages: (params) => get('/laboratory/packages', params),
  createPackage: (body) => post('/laboratory/packages', body),
  updatePackage: async (id, body) => unwrapApiResponse(await apiClient.put(`/laboratory/packages/${id}`, body)),
  packageStatus: async (id, status) => unwrapApiResponse(await apiClient.patch(`/laboratory/packages/${id}/status`, null, { params: { status } })),
  getPackage: (id) => get(`/laboratory/packages/${id}`),
  packageComposition: (id) => get(`/laboratory/packages/${id}/composition`),
  selectPackageTests: (id, body) => post(`/laboratory/packages/${id}/composition`, body),
  // Laboratory package pricing (Hospital Owner)
  packagePricingCatalog: (params) => get('/laboratory/package-pricing', params),
  publishPackagePrice: (body) => post('/laboratory/package-pricing', body),
  getPackagePrice: (id) => get(`/laboratory/package-pricing/${id}`),
  packagePriceHistory: (packageId, params) => get(`/laboratory/package-pricing/history/${packageId}`, params),
  // Laboratory discounts (Hospital Owner, draft config)
  discounts: (params) => get('/laboratory/discounts', params),
  createDiscount: (body) => post('/laboratory/discounts', body),
  getDiscount: (id) => get(`/laboratory/discounts/${id}`),
  activateDiscount: (id) => post(`/laboratory/discounts/${id}/activate`),
  // Laboratory tax rules (Hospital Owner, safe config)
  taxRules: (params) => get('/laboratory/tax-rules', params),
  createTaxRule: (body) => post('/laboratory/tax-rules', body),
  getTaxRule: (id) => get(`/laboratory/tax-rules/${id}`),
  publishTaxRule: (id) => post(`/laboratory/tax-rules/${id}/publish`),
  // Laboratory order-item billing (Receptionist)
  chargePreview: (orderItemId) => get(`/laboratory/billing/order-items/${orderItemId}/charge-preview`),
  createCharge: (orderItemId) => post(`/laboratory/billing/order-items/${orderItemId}/charge`),
  isBillable: (orderItemId) => get(`/laboratory/billing/order-items/${orderItemId}/billable`),
  // Lab orders
  orders: (params) => get('/lab-orders', params),
  getOrder: (id) => get(`/lab-orders/${id}`),
  // Audit history for a catalog record.
  auditLogs: (params = {}) => get('/audit-logs', params),
};
