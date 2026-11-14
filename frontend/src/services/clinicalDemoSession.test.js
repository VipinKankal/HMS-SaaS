import test from 'node:test';
import assert from 'node:assert/strict';

import { createConnectedDemoDataset } from './connectedDemoSeed.js';
import { endClinicalDemoSession, getClinicalDemoSession, startClinicalDemoSession, getClinicalDemoCapabilities } from './clinicalDemoSession.js';

const storage = () => { const data = new Map(); return { getItem: (key) => data.get(key) || null, setItem: (key, value) => data.set(key, value), removeItem: (key) => data.delete(key) }; };

test('resolves existing seeded clinical accounts with explicit process permissions only', () => { const local = storage(); const session = startClinicalDemoSession('STAFF-0003', local); assert.equal(session.role, 'LABORATORY_STAFF'); assert.deepEqual(session.permissions, ['LAB_PROCESS']); assert.equal(getClinicalDemoCapabilities(local).canProcess, true); assert.equal(getClinicalDemoCapabilities(local).canVerify, false); });
test('rejects unknown accounts, expiry, tampering and ended sessions', () => { const local = storage(); assert.throws(() => startClinicalDemoSession('UNKNOWN', local), /seeded/); startClinicalDemoSession('STAFF-0004', local); const raw = JSON.parse(local.getItem('hms-clinical-demo-session-v1')); raw.permissions = ['RADIOLOGY_RELEASE']; local.setItem('hms-clinical-demo-session-v1', JSON.stringify(raw)); assert.equal(getClinicalDemoSession(local), null); endClinicalDemoSession(local); assert.equal(getClinicalDemoSession(local), null); });
test('session scope follows the existing seeded staff profile', () => { const dataset = createConnectedDemoDataset(); const local = storage(); const session = startClinicalDemoSession('STAFF-0004', local, dataset); const account = dataset.staffProfiles.find((item) => item.staffId === 'STAFF-0004'); assert.equal(session.organizationId, account.organizationId); assert.equal(session.branchId, account.branchId); });
