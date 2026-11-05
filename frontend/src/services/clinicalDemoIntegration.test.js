import test from 'node:test';
import assert from 'node:assert/strict';

import { bootstrapConnectedDemoSeed } from './connectedDemoSeed.js';
import { resolveCanonicalIdentity, initializeClinicalDemoIntegration } from './clinicalDemoIntegration.js';

function storage() { const data = new Map(); return { getItem: (key) => data.get(key) ?? null, setItem: (key, value) => data.set(key, value) }; }

test('clinical integration bootstraps once and resolves canonical tenant/branch scope', () => {
  const local = storage();
  const result = initializeClinicalDemoIntegration({ storage: local, role: 'RECEPTIONIST', actorId: 'STAFF-0002', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01' });
  assert.equal(result.status, 'CONNECTED');
  assert.equal(result.adapter.appointments().length > 0, true);
  const second = initializeClinicalDemoIntegration({ storage: local, role: 'DOCTOR', actorId: 'STAFF-0001', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01' });
  assert.equal(second.status, 'CONNECTED');
});

test('cross-branch and cross-organization identities fall back without adapter access', () => {
  const local = storage();
  bootstrapConnectedDemoSeed(local);
  assert.equal(resolveCanonicalIdentity({ organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-002-BR-01', dataset: JSON.parse(local.getItem('hms-shared-workflow-v1')) }).valid, false);
  assert.equal(initializeClinicalDemoIntegration({ storage: local, role: 'DOCTOR', actorId: 'STAFF-0001', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-002-BR-01' }).status, 'LEGACY_FALLBACK');
});

test('failed seed initialization preserves legacy fallback', () => {
  const local = storage();
  local.setItem('hms-connected-demo-seed-v1', JSON.stringify({ installationStatus: 'VALIDATION_FAILED', schemaVersion: 2 }));
  assert.equal(initializeClinicalDemoIntegration({ storage: local, role: 'LABORATORY_STAFF', actorId: 'LAB-1', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01' }).status, 'LEGACY_FALLBACK');
});
