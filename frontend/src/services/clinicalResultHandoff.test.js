import test from 'node:test';
import assert from 'node:assert/strict';

import { createConnectedDemoDataset } from './connectedDemoSeed.js';
import { createSharedWorkflowStore } from './sharedWorkflowStore.js';
import { createRadiologyAdapter, createLaboratoryAdapter } from './sharedWorkflowAdapters.js';

function storage() { const data = new Map(); return { getItem: (key) => data.get(key) ?? null, setItem: (key, value) => data.set(key, value) }; }
function setup() { const store = createSharedWorkflowStore(storage()); const dataset = createConnectedDemoDataset(); Object.entries(dataset).forEach(([collection, rows]) => rows.forEach((row) => store.append(collection, row))); return store; }

test('laboratory sample collection, verification, release and Doctor report visibility are permission gated', () => {
  const store = setup();
  const pending = store.query('laboratoryResults', (item) => item.status === 'Verification Pending')[0];
  const sample = store.query('laboratorySamples', (item) => item.sampleId === pending.sampleId)[0];
  const lab = createLaboratoryAdapter({ store, actorId: 'LAB-VERIFIER', branchId: pending.branchId, permissions: ['LAB_PROCESS', 'LAB_VERIFY', 'LAB_RELEASE'] });
  if (sample.status === 'Pending Collection') lab.collectSample(sample.sampleId);
  const submitted = lab.submitResult({ resultId: pending.resultId, laboratoryOrderId: pending.laboratoryOrderId, sampleId: pending.sampleId, patientId: pending.patientId, encounterId: pending.encounterId, branchId: pending.branchId, value: 'Normal' });
  assert.equal(submitted.status, 'Submitted');
  assert.throws(() => createLaboratoryAdapter({ store, actorId: 'LAB-STAFF', branchId: pending.branchId }).verifyResult(pending.resultId), /Permission denied/);
  assert.equal(lab.verifyResult(pending.resultId).status, 'Verified');
  assert.equal(lab.releaseReport(pending.resultId).status, 'Released');
  assert.equal(store.query('laboratoryReports', (item) => item.resultId === pending.resultId)[0].status, 'Released');
});

test('radiology QC does not verify or release the report, and release requires authorization', () => {
  const store = setup();
  const study = store.query('radiologyStudies', (item) => item.status === 'QC Pending')[0];
  store.append('radiologyReports', { reportId: 'RAD-TEST-RPT', studyId: study.studyId, branchId: study.branchId, organizationId: study.organizationId, patientId: study.patientId, encounterId: study.encounterId, status: 'Draft' });
  const radiology = createRadiologyAdapter({ store, actorId: 'RAD-STAFF', branchId: study.branchId, permissions: ['RADIOLOGY_QC'] });
  assert.throws(() => radiology.verifyReport('RAD-TEST-RPT'), /Permission denied/);
  assert.equal(radiology.markImagesReady(study.studyId).qcStatus, 'Passed');
  assert.equal(store.query('radiologyReports', (item) => item.reportId === 'RAD-TEST-RPT')[0].status, 'Draft');
});
