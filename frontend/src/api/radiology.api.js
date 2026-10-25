import { apiClient, unwrapApiResponse } from './client';

const get = async (path, params) => unwrapApiResponse(await apiClient.get(path, { params }));
const post = async (path, body) => unwrapApiResponse(await apiClient.post(path, body));
const put = async (path, body) => unwrapApiResponse(await apiClient.put(path, body));
const patch = async (path, body) => unwrapApiResponse(await apiClient.patch(path, body));
const del = async (path) => unwrapApiResponse(await apiClient.delete(path));

export const radiologyService = {
  async listOrders(params = {}) {
    const response = await apiClient.get('/radiology-orders', { params });
    return unwrapApiResponse(response);
  },

  async getOrder(id) {
    const response = await apiClient.get(`/radiology-orders/${id}`);
    return unwrapApiResponse(response);
  },

  async writeReport(orderId, data) {
    const response = await apiClient.post(`/radiology-orders/${orderId}/report`, data);
    return unwrapApiResponse(response);
  },

  async finalizeReport(orderId) {
    const response = await apiClient.post(`/radiology-orders/${orderId}/finalize`);
    return unwrapApiResponse(response);
  },

  async launchDicomViewer(orderId) {
    const response = await apiClient.post(`/radiology-orders/${orderId}/viewer`);
    return unwrapApiResponse(response);
  },

  // Catalog management (HOSPITAL_ADMIN): metadata only; pricing is owner-owned.
  async listProcedures(params = {}) {
    return get('/radiology/procedures', params);
  },
  async getProcedure(id) {
    return get(`/radiology/procedures/${id}`);
  },
  async createProcedure(body) {
    return post('/radiology/procedures', body);
  },
  async createProceduresBulk(body) {
    return post('/radiology/procedures/bulk', body);
  },
  async updateProcedure(id, body) {
    return put(`/radiology/procedures/${id}`, body);
  },
  async setProcedureStatus(id, status) {
    return patch(`/radiology/procedures/${id}/status`, { status });
  },
  async deleteProcedure(id) {
    return del(`/radiology/procedures/${id}`);
  },
  async procedurePricingStatus(id) {
    return get(`/radiology/procedures/${id}/pricing-status`);
  },
  // Category master data (branch-scoped read) for the catalog dropdown.
  async listProcedureCategories(params = {}) {
    return get('/radiology/procedure-categories', params);
  },
  // Modality master data (branch-scoped read) for the catalog dropdown.
  async listModalities(params = {}) {
    return get('/radiology/modalities', params);
  },
  // Bulk update (metadata only).
  async updateProceduresBulk(body) {
    return patch('/radiology/procedures/bulk', body);
  },
  // Audit history for a catalog record.
  async auditLogs(params = {}) {
    return get('/audit-logs', params);
  },
};
