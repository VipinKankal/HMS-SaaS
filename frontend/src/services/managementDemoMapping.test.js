import test from 'node:test';
import assert from 'node:assert/strict';

import { MANAGEMENT_MAPPING_KEY, installManagementDemoMapping, validateManagementDemoMapping, isConnectedManagementBranchAllowed } from './managementDemoMapping.js';

function storage() { const data = new Map(); return { getItem: (key) => data.get(key) ?? null, setItem: (key, value) => data.set(key, value) }; }

test('management mapping links Owner and Admin to the same canonical organization and primary branch', () => {
  const local = storage();
  const mapping = installManagementDemoMapping(local);
  assert.equal(validateManagementDemoMapping(mapping).valid, true);
  assert.equal(mapping.mappings.owner.canonicalOrganizationId, 'DEMO-HOSP-001');
  assert.equal(mapping.mappings.hospitalAdmin.canonicalBranchId, 'DEMO-HOSP-001-BR-01');
  assert.equal(JSON.parse(local.getItem(MANAGEMENT_MAPPING_KEY)).version, 1);
});

test('management mapping preserves unresolved legacy branch conflicts instead of merging them', () => {
  const mapping = installManagementDemoMapping(storage());
  assert.equal(mapping.conflicts.length, 1);
  assert.match(mapping.conflicts[0].reason, /unambiguous/);
  assert.equal(mapping.branchDecisions.length, 5);
  assert.ok(mapping.branchDecisions.every((item) => item.decision === 'UNRESOLVED'));
  assert.equal(isConnectedManagementBranchAllowed(mapping, 'demo-east'), false);
});

test('duplicate verified canonical targets are rejected', () => {
  const mapping = installManagementDemoMapping(storage());
  const duplicate = { ...mapping, branchDecisions: [{ decision: 'VERIFIED', canonicalBranchId: 'BR-1' }, { decision: 'VERIFIED', canonicalBranchId: 'BR-1' }] };
  assert.equal(validateManagementDemoMapping(duplicate).valid, false);
});

test('management mapping installation is idempotent', () => {
  const local = storage();
  installManagementDemoMapping(local);
  assert.equal(installManagementDemoMapping(local).reused, true);
});

