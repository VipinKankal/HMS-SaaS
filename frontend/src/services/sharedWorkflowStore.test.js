import test from 'node:test';
import assert from 'node:assert/strict';

import { ROLES, WORKFLOW_EVENTS, createSharedWorkflowStore } from './sharedWorkflowStore.js';
import { createDoctorAdapter, createRadiologyAdapter, createLaboratoryAdapter, createReceptionistAdapter } from './sharedWorkflowAdapters.js';

function storage() { const data = new Map(); return { getItem: (key) => data.get(key) ?? null, setItem: (key, value) => data.set(key, value) }; }

test('shared store preserves stable relationships across four adapters', () => {
  const store = createSharedWorkflowStore(storage());
  const receptionist = createReceptionistAdapter({ store, actorId: 'rx-1', branchId: 'branch-1' });
  const doctor = createDoctorAdapter({ store, actorId: 'doc-1', branchId: 'branch-1' });
  const patient = receptionist.registerPatient({ name: 'Asha', patientId: 'PAT-1' });
  const appointment = store.append('appointments', { appointmentId: 'APT-1', patientId: patient.patientId, doctorId: 'doc-1', branchId: 'branch-1', status: 'Booked' });
  const lab = doctor.createInvestigation({ orderId: 'LAB-1', patientId: patient.patientId, encounterId: 'ENC-1', branchId: 'branch-1', test: 'CBC' }, 'LAB');
  const rad = doctor.createInvestigation({ orderId: 'RAD-1', patientId: patient.patientId, encounterId: 'ENC-1', branchId: 'branch-1', examination: 'Chest X-ray' }, 'RAD');
  assert.equal(doctor.appointments()[0].appointmentId, appointment.appointmentId);
  assert.equal(createLaboratoryAdapter({ store, branchId: 'branch-1' }).orders()[0].orderId, lab.orderId);
  assert.equal(createRadiologyAdapter({ store, branchId: 'branch-1' }).studies()[0].orderId, rad.orderId);
});

test('branch isolation, deny-by-default permissions, transitions and event deduplication work', () => {
  const store = createSharedWorkflowStore(storage());
  store.append('patients', { patientId: 'PAT-1', branchId: 'branch-1' });
  assert.equal(createLaboratoryAdapter({ store, branchId: 'branch-2' }).orders().length, 0);
  assert.equal(store.can({ role: ROLES.LABORATORY_STAFF, permission: 'INVESTIGATION_ORDER' }), false);
  assert.throws(() => store.transition('Submitted', 'Released', { Submitted: ['Verified'] }));
  store.emit({ type: WORKFLOW_EVENTS.PATIENT_REGISTERED, actorId: 'rx-1', actorRole: ROLES.RECEPTIONIST, branchId: 'branch-1', targetId: 'PAT-1', payload: { dedupeKey: 'PAT-1' } });
  store.emit({ type: WORKFLOW_EVENTS.PATIENT_REGISTERED, actorId: 'rx-1', actorRole: ROLES.RECEPTIONIST, branchId: 'branch-1', targetId: 'PAT-1', payload: { dedupeKey: 'PAT-1' } });
  assert.equal(store.read().workflowEvents.length, 1);
  assert.equal(store.read().auditEvents.length, 1);
});

test('clinical release gates require explicit verifier permissions and preserve branch scope', () => {
  const store = createSharedWorkflowStore(storage());
  const lab = createLaboratoryAdapter({ store, branchId: 'branch-1', permissions: ['LAB_VERIFY', 'LAB_RELEASE'] });
  const result = lab.submitResult({ resultId: 'RES-1', branchId: 'branch-1', patientId: 'PAT-1', encounterId: 'ENC-1', value: 'Normal' });
  assert.throws(() => createLaboratoryAdapter({ store, branchId: 'branch-2', permissions: ['LAB_VERIFY'] }).verifyResult(result.resultId), /branch/);
  assert.equal(lab.verifyResult(result.resultId).status, 'Verified');
  assert.equal(lab.releaseReport(result.resultId).status, 'Released');
  assert.throws(() => lab.releaseReport(result.resultId), /Only verified/);
});

test('radiology QC and report release are separate explicit gates', () => {
  const store = createSharedWorkflowStore(storage());
  const radiology = createRadiologyAdapter({ store, branchId: 'branch-1', permissions: ['RADIOLOGY_QC', 'RADIOLOGY_VERIFY', 'RADIOLOGY_RELEASE'] });
  store.append('radiologyStudies', { orderId: 'RAD-1', branchId: 'branch-1', status: 'QC Pending' });
  assert.equal(radiology.markImagesReady('RAD-1').status, 'Images Ready');
  store.append('radiologyReports', { reportId: 'RPT-1', branchId: 'branch-1', status: 'Draft' });
  assert.equal(radiology.verifyReport('RPT-1').status, 'Verified');
  assert.equal(radiology.releaseReport('RPT-1').status, 'Released');
});
