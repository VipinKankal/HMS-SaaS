import { roleApiFetch } from '../../../services/roleApiClient.js';

const path = (p) => `/api/v1/laboratory${p}`;

export const laboratoryApi = {
  listOrders(params) {
    const qs = new URLSearchParams(params).toString();
    return roleApiFetch('LABORATORY', path(`/orders?${qs}`));
  },
  getOrder(orderId) {
    return roleApiFetch('LABORATORY', path(`/orders/${encodeURIComponent(orderId)}`));
  },
  createOrder(payload) {
    return roleApiFetch('LABORATORY', '/api/v1/lab-orders', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listSamples() {
    return roleApiFetch('LABORATORY', '/api/v1/lab-samples');
  },
  getSamplesByOrder(orderId) {
    return roleApiFetch('LABORATORY', path(`/order/${encodeURIComponent(orderId)}`));
  },
  collectSample(orderId, payload) {
    return roleApiFetch('LABORATORY', path(`/${encodeURIComponent(orderId)}`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  markCollected(sampleId) {
    return roleApiFetch('LABORATORY', path(`/samples/${encodeURIComponent(sampleId)}/collect`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  listResults(orderId) {
    return roleApiFetch('LABORATORY', path(`/${encodeURIComponent(orderId)}`));
  },
  getResultByOrderItem(orderItemId) {
    return roleApiFetch('LABORATORY', path(`/order-item/${encodeURIComponent(orderItemId)}`));
  },
  enterResult(orderItemId, payload) {
    return roleApiFetch('LABORATORY', path(`/order-item/${encodeURIComponent(orderItemId)}/enter`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  verifyResult(resultId) {
    return roleApiFetch('LABORATORY', path(`/results/${encodeURIComponent(resultId)}/verify`), {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  finalizeResult(resultId) {
    return roleApiFetch('LABORATORY', path(`/results/${encodeURIComponent(resultId)}/finalize`), {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  amendResult(resultId, payload) {
    return roleApiFetch('LABORATORY', path(`/results/${encodeURIComponent(resultId)}/amend`), {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  getReport(orderId) {
    return roleApiFetch('LABORATORY', path(`/reports/${encodeURIComponent(orderId)}`));
  },
  generateReport(orderId) {
    return roleApiFetch('LABORATORY', path(`/reports/${encodeURIComponent(orderId)}/generate`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  finalizeReport(reportId) {
    return roleApiFetch('LABORATORY', path(`/reports/${encodeURIComponent(reportId)}/finalize`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  amendReport(reportId, payload) {
    return roleApiFetch('LABORATORY', path(`/reports/${encodeURIComponent(reportId)}/amend`), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listTestMasters() {
    return roleApiFetch('LABORATORY', '/api/v1/lab-test-masters');
  },
  listSampleTypes() {
    return roleApiFetch('LABORATORY', '/api/v1/sample-types');
  },
  listLabPackages() {
    return roleApiFetch('LABORATORY', '/api/v1/laboratory/packages');
  },
  listCatalogOptions() {
    return roleApiFetch('LABORATORY', '/api/v1/laboratory/catalog/options');
  },
};
