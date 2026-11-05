import test from 'node:test';
import assert from 'node:assert/strict';

import { createDoctorAdapter } from './sharedWorkflowAdapters.js';
import { createConnectedDemoDataset } from './connectedDemoSeed.js';
import { createSharedWorkflowStore } from './sharedWorkflowStore.js';

function storage() { const data = new Map(); return { getItem: (key) => data.get(key) ?? null, setItem: (key, value) => data.set(key, value) }; }
function setup() { const local = storage(); const dataset = createConnectedDemoDataset(); const store = createSharedWorkflowStore(local); Object.entries(dataset).forEach(([collection, rows]) => rows.forEach((row) => store.append(collection, row))); return { local, store, dataset, doctor: createDoctorAdapter({ store, actorId: 'STAFF-0001', branchId: 'DEMO-HOSP-001-BR-01', permissions: ['INVESTIGATION_ORDER'] }) }; }

test('Doctor laboratory order is canonical, scoped, visible to Laboratory, and idempotent', () => {
  const { doctor, store } = setup();
  const input = { orderId: 'LAB-LEGACY-1001', legacyInvestigationId: 'INV-1001', patientId: 'PAT-0001', encounterId: 'ENC-0001', catalogId: 'CBC', name: 'Complete Blood Count' };
  const first = doctor.createInvestigation(input, 'LAB');
  const second = doctor.createInvestigation(input, 'LAB');
  assert.equal(first.orderId, 'LAB-LEGACY-1001');
  assert.deepEqual(second, first);
  assert.equal(store.query('laboratoryOrders', (item) => item.orderId === first.orderId).length, 1);
  assert.equal(first.status, 'Ordered');
});

test('Doctor radiology order is canonical, scoped, idempotent, and not QC-approved', () => {
  const { doctor, store } = setup();
  const first = doctor.createInvestigation({ orderId: 'RAD-LEGACY-1001', patientId: 'PAT-0001', encounterId: 'ENC-0001', studyCode: 'CXR', name: 'Chest X-Ray' }, 'RADIOLOGY');
  const second = doctor.createInvestigation({ orderId: 'RAD-LEGACY-1001', patientId: 'PAT-0001', encounterId: 'ENC-0001', studyCode: 'CXR', name: 'Chest X-Ray' }, 'RADIOLOGY');
  assert.equal(first.studyId, 'RAD-LEGACY-1001');
  assert.deepEqual(second, first);
  assert.equal(first.qcStatus, 'Pending');
  assert.equal(store.query('radiologyStudies', (item) => item.orderId === first.orderId).length, 1);
});

test('same clinical test supports distinct intentional order instances while retrying one instance', () => {
  const { doctor, store } = setup();
  const base = { patientId: 'PAT-0001', encounterId: 'ENC-0001', catalogId: 'CBC', name: 'Complete Blood Count' };
  const first = doctor.createInvestigation({ ...base, orderId: 'DOC-LAB-PAT-0001-ENC-0001-CBC-INSTANCE-1' }, 'LAB');
  const retry = doctor.createInvestigation({ ...base, orderId: 'DOC-LAB-PAT-0001-ENC-0001-CBC-INSTANCE-1' }, 'LAB');
  const second = doctor.createInvestigation({ ...base, orderId: 'DOC-LAB-PAT-0001-ENC-0001-CBC-INSTANCE-2' }, 'LAB');
  assert.equal(retry.orderId, first.orderId);
  assert.notEqual(second.orderId, first.orderId);
  assert.equal(store.query('laboratoryOrders', (item) => item.patientId === 'PAT-0001' && item.orderId.startsWith('DOC-LAB-')).length, 2);
});

test('Doctor investigation rejects missing encounter, invalid modality, and cross-branch records', () => {
  const { doctor } = setup();
  assert.throws(() => doctor.createInvestigation({ orderId: 'BAD-1', patientId: 'PAT-0001', encounterId: 'MISSING', name: 'CBC' }, 'LAB'), /scope|encounter/i);
  assert.throws(() => doctor.createInvestigation({ orderId: 'BAD-2', patientId: 'PAT-0001', encounterId: 'ENC-0001', name: 'CBC' }, 'OTHER'), /modality/i);
  assert.throws(() => doctor.createInvestigation({ orderId: 'BAD-3', patientId: 'PAT-0002', encounterId: 'ENC-0002', name: 'CBC' }, 'LAB'), /scope/i);
});
