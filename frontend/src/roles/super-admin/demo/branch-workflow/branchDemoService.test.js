import test from 'node:test';
import assert from 'node:assert/strict';

import {
  submitInspectionReport,
  publishReviewedInspectionRecommendation,
} from './branchDemoService.js';

const storageKey = 'hms-super-admin-branch-workflow-v1';

function memoryStorage() {
  const data = new Map();
  return { getItem: (key) => data.get(key) || null, setItem: (key, value) => data.set(key, value) };
}

test('inspection report waits for SUPER_ADMIN review before its site visit is approved', () => {
  const storage = memoryStorage();
  const originalStorage = Object.getOwnPropertyDescriptor(globalThis, 'localStorage');
  const originalWindow = globalThis.window;
  Object.defineProperty(globalThis, 'localStorage', { value: storage, configurable: true });
  globalThis.window = { dispatchEvent: () => {} };
  storage.setItem(storageKey, JSON.stringify({
    requests: [{ id: 'REQ-1', hospital: 'City Care', branch: 'North', siteVisitStatus: 'COMPLETED', status: 'ELIGIBLE_FOR_PLAN', timeline: [] }],
    visits: [{ id: 'VISIT-1', requestId: 'REQ-1', status: 'COMPLETED', result: 'ELIGIBLE', inspectionReport: { checklist: [] } }],
    recommendations: [], approved: [], notifications: [],
  }));

  try {
    submitInspectionReport('REQ-1', { ownerPlanId: 'basic', recommendedPlanId: 'basic', recommendationReason: 'Verified.' });
    let state = JSON.parse(storage.getItem(storageKey));
    assert.equal(state.requests[0].siteVisitStatus, 'REPORT_PENDING_REVIEW');
    assert.equal(state.requests[0].inspectionReport.review, undefined);

    publishReviewedInspectionRecommendation('REQ-1', 'Approved after review.');
    state = JSON.parse(storage.getItem(storageKey));
    assert.equal(state.requests[0].siteVisitStatus, 'INSPECTION_APPROVED');
    assert.equal(state.requests[0].inspectionReport.review.status, 'APPROVED');
    assert.equal(state.requests[0].timeline.at(-1).type, 'SUPER_ADMIN_REVIEW_APPROVED');
  } finally {
    if (originalStorage) {
      Object.defineProperty(globalThis, 'localStorage', originalStorage);
    } else {
      delete globalThis.localStorage;
    }
    globalThis.window = originalWindow;
  }
});
