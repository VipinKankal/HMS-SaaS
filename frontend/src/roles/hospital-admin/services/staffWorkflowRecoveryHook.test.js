import test from 'node:test';
import assert from 'node:assert/strict';

import { registerPersistedStaffWorkflowResponse } from './staffWorkflowRecoveryHook.js';

const response = { pendingTaskRecovery: { category: 'STAFF_INVITATION', id: 'inv-1', creatorId: 'admin-1', persisted: true, status: 'PENDING', organizationId: 'org-1', branchId: 'branch-1' } };

test('ignores ordinary successful API responses without an explicit recovery record', () => {
  assert.equal(registerPersistedStaffWorkflowResponse(null, 'post', '/api/v1/staff/onboarding', { staffId: 's1' }), null);
});
test('ignores unrelated API paths even when a recovery record is present', () => {
  assert.equal(registerPersistedStaffWorkflowResponse(null, 'post', '/api/v1/staff/catalog', response), null);
});
test('ignores GET and other read-only requests', () => {
  assert.equal(registerPersistedStaffWorkflowResponse(null, 'get', '/api/v1/staff/onboarding', response), null);
});
test('rejects missing authenticated Admin for explicit recovery records', () => {
  assert.throws(() => registerPersistedStaffWorkflowResponse(null, 'post', '/api/v1/staff/onboarding', response), /Authenticated Hospital Admin/);
});
