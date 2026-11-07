import { roleApiFetch } from '../../../services/roleApiClient.js';

export const radiologyApi = {
  listOrders() {
    return roleApiFetch('RADIOLOGY', '/api/v1/radiology/orders');
  },
  createOrder(payload) {
    return roleApiFetch('RADIOLOGY', '/api/v1/radiology/orders', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listStudies() {
    return roleApiFetch('RADIOLOGY', '/api/v1/radiology/studies');
  },
  getStudy(studyId) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/studies/${encodeURIComponent(studyId)}`);
  },
  startStudy(studyId) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/studies/${encodeURIComponent(studyId)}/start`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  completeStudy(studyId) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/studies/${encodeURIComponent(studyId)}/complete`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  getStudyReport(studyId) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/studies/${encodeURIComponent(studyId)}/report`);
  },
  createStudyReport(studyId, payload) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/studies/${encodeURIComponent(studyId)}/report`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  updateReport(reportId, payload) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/reports/${encodeURIComponent(reportId)}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  finalizeReport(reportId) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/reports/${encodeURIComponent(reportId)}/finalize`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
  amendReport(reportId, payload) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/reports/${encodeURIComponent(reportId)}/amend`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
  },
  listProcedures() {
    return roleApiFetch('RADIOLOGY', '/api/v1/radiology/procedures');
  },
  listModalities() {
    return roleApiFetch('RADIOLOGY', '/api/v1/radiology/modalities');
  },
  listProcedureCategories() {
    return roleApiFetch('RADIOLOGY', '/api/v1/radiology/procedure-categories');
  },
  uploadImages(studyId, formData) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/studies/${encodeURIComponent(studyId)}/images`, {
      method: 'POST',
      body: formData,
    });
  },

  getPacsStudies() {
    return roleApiFetch('RADIOLOGY', '/api/v1/pacs/studies');
  },
  getPacsHealth() {
    return roleApiFetch('RADIOLOGY', '/api/v1/pacs/health');
  },
  getBillingPreview(orderId) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/billing/orders/${encodeURIComponent(orderId)}/preview`);
  },
  chargeOrder(orderId) {
    return roleApiFetch('RADIOLOGY', `/api/v1/radiology/billing/orders/${encodeURIComponent(orderId)}/charge`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
  },
};
