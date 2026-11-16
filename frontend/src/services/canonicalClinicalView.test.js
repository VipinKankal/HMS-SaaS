import test from 'node:test';
import assert from 'node:assert/strict';

import { getCanonicalRadiologyViews, getCanonicalLaboratoryViews } from './canonicalClinicalView.js';

const scope = { organizationId: 'ORG-1', branchId: 'BR-1' };
const snapshot = { patients: [{ patientId: 'PAT-1', name: 'Canonical Patient', ...scope }], laboratoryOrders: [{ orderId: 'LAB-1', patientId: 'PAT-1', encounterId: 'ENC-1', catalogId: 'CBC', ...scope }], laboratorySamples: [{ sampleId: 'SMP-1', laboratoryOrderId: 'LAB-1', patientId: 'PAT-1', encounterId: 'ENC-1', status: 'Pending Collection', ...scope }], radiologyStudies: [{ studyId: 'RAD-1', orderId: 'RAD-ORDER-1', patientId: 'PAT-1', encounterId: 'ENC-1', studyCode: 'CXR', status: 'Ordered', ...scope }] };

test('projects only verified canonical laboratory relationships', () => {
  const [view] = getCanonicalLaboratoryViews(snapshot, scope);
  assert.deepEqual({ origin: view.origin, canonicalOrderId: view.canonicalOrderId, canonicalSampleId: view.canonicalSampleId, displayPatientName: view.displayPatientName }, { origin: 'CANONICAL', canonicalOrderId: 'LAB-1', canonicalSampleId: 'SMP-1', displayPatientName: 'Canonical Patient' });
  assert.equal(getCanonicalLaboratoryViews({ ...snapshot, laboratorySamples: [{ ...snapshot.laboratorySamples[0], patientId: 'PAT-X' }] }, scope).length, 0);
});

test('projects scoped canonical radiology relationships and rejects missing encounter', () => {
  const [view] = getCanonicalRadiologyViews(snapshot, scope);
  assert.deepEqual({ canonicalStudyId: view.canonicalStudyId, canonicalOrderId: view.canonicalOrderId, lifecycleStatus: view.lifecycleStatus }, { canonicalStudyId: 'RAD-1', canonicalOrderId: 'RAD-ORDER-1', lifecycleStatus: 'Ordered' });
  assert.equal(getCanonicalRadiologyViews({ ...snapshot, radiologyStudies: [{ ...snapshot.radiologyStudies[0], encounterId: '' }] }, scope).length, 0);
});
