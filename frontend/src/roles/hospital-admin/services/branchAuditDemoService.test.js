import test from 'node:test';
import assert from 'node:assert/strict';

import { readBranchAudit, checkTaskVersion } from './branchAuditDemoService.js';

const session = { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: 'h1', organizationId: 'o1', branchId: 'b1', adminId: 'a1' };
function store(status = 'ACTIVE') {
  const state = { version: 1, hospitals: [{ id: 'h1', organizationId: 'o1', audit: [
    { id: 'e1', type: 'PENDING_TASK_ACCEPT', taskId: 't1', organizationId: 'o1', branchId: 'b1', reason: 'Sensitive patient data', at: '2026-11-01' },
    { id: 'e2', type: 'PENDING_TASK_ACCEPT', taskId: 't2', organizationId: 'o1', branchId: 'b2', at: '2026-11-02' },
    { id: 'e3', type: 'PENDING_TASK_ACCEPT', taskId: 'missing', organizationId: 'o1', branchId: 'b1' },
  ], registeredBranches: [
    { branchId: 'b1', admin: { id: 'a1', status }, pendingTaskReviews: [{ id: 't1', version: 3, branchId: 'b1', organizationId: 'o1' }] },
    { branchId: 'b2', admin: { id: 'a2', status: 'ACTIVE' }, pendingTaskReviews: [{ id: 't2', version: 1, branchId: 'b2', organizationId: 'o1' }] },
  ] }] };
  return { getItem: () => JSON.stringify(state) };
}
test('audit is branch scoped, masks free text, and excludes orphan task events', () => {
  const events = readBranchAudit(session, store());
  assert.equal(events.length, 1);
  assert.equal(events[0].id, 'e1');
  assert.equal(events[0].reason.includes('Sensitive'), false);
});
test('revoked admin cannot read audit', () => assert.throws(() => readBranchAudit(session, store('REVOKED')), /denied/));
test('task version check rejects stale tabs and other branch tasks', () => {
  assert.equal(checkTaskVersion(session, 't1', 3, store()), true);
  assert.throws(() => checkTaskVersion(session, 't1', 2, store()), /Changed/);
  assert.throws(() => checkTaskVersion(session, 't2', 1, store()), /unavailable/);
});
