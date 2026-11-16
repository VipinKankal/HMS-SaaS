import test from 'node:test';
import assert from 'node:assert/strict';

import { reconcilePhase6Reminders } from './phase6ReminderDemoService.js';
import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';

const t = Date.parse('2026-11-03T12:00:00Z');
const context = { authenticated: true, role: 'SUPER_ADMIN', organizationId: 'ORG', adminId: 'SA' };
function fixture({ vacant = false, closed = false } = {}) {
  const values = new Map(); const storage = { getItem: (key) => values.get(key) ?? null, setItem: (key, value) => values.set(key, value) };
  const branch = { branchId: 'B', name: 'Main', admin: vacant ? null : { id: 'A', status: 'ACTIVE', assignmentActivatedAt: new Date(t - 80 * 3600000).toISOString() },
    pendingTaskReviews: [{ id: 'T', title: 'Staff request', organizationId: 'ORG', branchId: 'B', status: 'UNDER_REVIEW', followUpAt: new Date(t - 2 * 86400000).toISOString() }],
    emergencyRecoveries: vacant ? [{ id: 'R', incidentId: 'I', status: 'ADMIN_VACANT' }] : [] };
  const hospital = { id: 'H', hospitalName: 'Hospital', organizationId: 'ORG', ownerReferenceId: 'OWNER', registeredBranches: [branch],
    emergencyIncidents: vacant ? [{ id: 'I', status: closed ? 'CLOSED' : 'OPEN', revokedAt: new Date(t - 50 * 3600000).toISOString() }] : [] };
  storage.setItem(hospitalOnboardingStorageKey(), JSON.stringify({ version: 1, hospitals: [hospital], notifications: [] }));
  return { storage, state: () => readHospitalOnboarding(storage) };
}
test('pending task reminder is deduplicated, branch scoped and does not mutate subscription', () => {
  const { storage, state } = fixture(); const result = reconcilePhase6Reminders(context, storage, t);
  assert.equal(result.created, 3); assert.deepEqual(result.notifications.map((n) => n.eventType).sort(), ['PENDING_TASK_24H','PENDING_TASK_OVERDUE','PENDING_TASK_OWNER_72H']);
  assert.equal(reconcilePhase6Reminders(context, storage, t).created, 0);
  assert.equal(state().notifications.every((n) => n.branchId === 'B' && n.organizationId === 'ORG'), true);
});
test('emergency vacancy continues after incident closure and stops when Admin active', () => {
  const { storage, state } = fixture({ vacant: true, closed: true });
  assert.equal(reconcilePhase6Reminders(context, storage, t).created, 4);
  state().hospitals[0].registeredBranches[0].emergencyRecoveries[0].status = 'ADMIN_VACANT';
  const changed = state(); changed.hospitals[0].registeredBranches[0].admin = { id: 'NEW', status: 'ACTIVE' }; changed.hospitals[0].registeredBranches[0].pendingTaskReviews = [];
  storage.setItem(hospitalOnboardingStorageKey(), JSON.stringify(changed));
  assert.equal(reconcilePhase6Reminders(context, storage, t + 86400000).created, 0);
});
test('unauthorized user cannot reconcile reminders', () => {
  const { storage } = fixture(); const before = storage.getItem(hospitalOnboardingStorageKey());
  assert.throws(() => reconcilePhase6Reminders({ ...context, role: 'HOSPITAL_OWNER' }, storage, t), /SUPER_ADMIN/);
  assert.equal(storage.getItem(hospitalOnboardingStorageKey()), before);
});
