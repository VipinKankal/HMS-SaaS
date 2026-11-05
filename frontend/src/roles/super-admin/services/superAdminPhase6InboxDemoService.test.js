import test from 'node:test';
import assert from 'node:assert/strict';

import { projectSuperAdminPhase6Inbox } from './superAdminPhase6InboxDemoService.js';

const hospital = { id: 'h1', organizationId: 'org1', registeredBranches: [{ branchId: 'b1' }] };
const item = { id: 'n1', recipient: 'SUPER_ADMIN', recipientId: 'SUPER_ADMIN', organizationId: 'org1', hospitalId: 'h1', branchId: 'b1', eventType: 'EMERGENCY_VACANCY_24H', title: 'Vacancy', createdAt: '2026-11-03T00:00:00Z' };
test('platform inbox includes branch-scoped emergency vacancy with critical priority', () => {
  assert.deepEqual(projectSuperAdminPhase6Inbox({ hospitals: [hospital], notifications: [item] }).map((x) => [x.id, x.priority]), [['n1', 'Critical']]);
});
test('platform inbox excludes other recipients, unknown branches, org mismatch and cleared records', () => {
  const records = [item, { ...item, id: 'owner', recipient: 'HOSPITAL_OWNER' }, { ...item, id: 'branch', branchId: 'b2' }, { ...item, id: 'org', organizationId: 'org2' }, { ...item, id: 'cleared', cleared: true }];
  assert.deepEqual(projectSuperAdminPhase6Inbox({ hospitals: [hospital], notifications: records }).map((x) => x.id), ['n1']);
});
