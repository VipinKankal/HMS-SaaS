import test from 'node:test';
import assert from 'node:assert/strict';

import { resolveClinicalLegacyIdentity } from './clinicalLegacyIdentityResolver.js';

const scope = { organizationId: 'ORG-1', branchId: 'BR-1' };
const canonical = { id: 'CAN-1', patientId: 'PAT-1', encounterId: 'ENC-1', ...scope };

test('accepts a validated explicit mapping', () => {
  assert.equal(resolveClinicalLegacyIdentity({ legacyId: 'LEG-1', legacyRecord: { patientId: 'PAT-1', encounterId: 'ENC-1' }, canonicalRecords: [canonical], explicitMappings: [{ legacyId: 'LEG-1', canonicalId: 'CAN-1', ...scope }], ...scope }).status, 'RESOLVED');
});

test('rejects unknown, ambiguous, cross-branch and cross-patient identities', () => {
  assert.equal(resolveClinicalLegacyIdentity({ legacyId: 'UNKNOWN', legacyRecord: { patientId: 'PAT-X' }, canonicalRecords: [canonical], ...scope }).status, 'UNRESOLVED');
  assert.equal(resolveClinicalLegacyIdentity({ legacyId: 'AMB', legacyRecord: { patientId: 'PAT-1' }, canonicalRecords: [canonical, { ...canonical, id: 'CAN-2' }], ...scope }).status, 'AMBIGUOUS');
  assert.equal(resolveClinicalLegacyIdentity({ legacyId: 'BR', legacyRecord: { patientId: 'PAT-1' }, canonicalRecords: [{ ...canonical, branchId: 'BR-2' }], ...scope }).status, 'UNRESOLVED');
  assert.equal(resolveClinicalLegacyIdentity({ legacyId: 'PAT', legacyRecord: { patientId: 'PAT-2' }, canonicalRecords: [canonical], ...scope }).status, 'UNRESOLVED');
});

test('does not resolve existing role-local records without provenance', () => {
  for (const [legacyId, legacyRecord] of [['SMP-00142', { id: 'SMP-00142', orderId: 'LAB-1042', patientId: 'P000123' }], ['LAB-1042', { id: 'LAB-1042', patientId: 'P000123' }], ['XR-1001', { id: 'XR-1001', patientId: 'P000123' }]]) {
    assert.equal(resolveClinicalLegacyIdentity({ legacyId, legacyRecord, canonicalRecords: [canonical], ...scope }).status, 'UNRESOLVED');
  }
});
