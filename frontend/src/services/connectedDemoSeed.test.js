import test from 'node:test';
import assert from 'node:assert/strict';

import { INSTALLATION_STATUS, CONNECTED_DEMO_SEED_KEY, installConnectedDemoSeed, validateConnectedDemoSeed, createConnectedDemoDataset } from './connectedDemoSeed.js';

function storage() { const data = new Map(); return { getItem: (key) => data.get(key) ?? null, setItem: (key, value) => data.set(key, value) }; }

test('connected demo seed installs five organizations and ten branches idempotently', () => {
  const local = storage();
  const first = installConnectedDemoSeed(local);
  const second = installConnectedDemoSeed(local);
  assert.equal(first.recordCounts.organizations, 5);
  assert.equal(first.recordCounts.branches, 10);
  assert.equal(first.installationStatus, INSTALLATION_STATUS.INSTALLED);
  assert.equal(second.installationStatus, INSTALLATION_STATUS.INSTALLED);
  assert.equal(validateConnectedDemoSeed(local).valid, true);
  assert.equal(JSON.parse(local.getItem(CONNECTED_DEMO_SEED_KEY)).installationStatus, INSTALLATION_STATUS.INSTALLED);
});

test('connected demo seed preserves unrelated existing workflow records', () => {
  const local = storage();
  installConnectedDemoSeed(local);
  const raw = JSON.parse(local.getItem('hms-shared-workflow-v1'));
  raw.patients.push({ patientId: 'PAT-USER-1', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01' });
  local.setItem('hms-shared-workflow-v1', JSON.stringify(raw));
  installConnectedDemoSeed(local);
  assert.equal(JSON.parse(local.getItem('hms-shared-workflow-v1')).patients.some((item) => item.patientId === 'PAT-USER-1'), true);
});

test('connected demo seed detects deterministic ID collisions and does not overwrite', () => {
  const local = storage();
  const raw = { schemaVersion: 2, organizations: [{ organizationId: 'DEMO-HOSP-001', name: 'User record' }], branches: [], staffProfiles: [], patients: [], appointments: [], queueEntries: [], encounters: [], consultations: [], prescriptions: [], investigations: [], laboratoryOrders: [], laboratorySamples: [], laboratoryResults: [], radiologyStudies: [], radiologyImages: [], radiologyReports: [], ipdAdmissions: [], beds: [], bedAssignments: [], payments: [], notifications: [], auditEvents: [], workflowEvents: [] };
  local.setItem('hms-shared-workflow-v1', JSON.stringify(raw));
  const result = installConnectedDemoSeed(local);
  assert.equal(result.installationStatus, INSTALLATION_STATUS.VALIDATION_FAILED);
  assert.equal(JSON.parse(local.getItem('hms-shared-workflow-v1')).organizations[0].name, 'User record');
});

test('connected demo seed checksum and record counts are deterministic', () => {
  const first = installConnectedDemoSeed(storage());
  const second = installConnectedDemoSeed(storage());
  assert.equal(first.checksum, second.checksum);
  assert.deepEqual(first.recordCounts, second.recordCounts);
  assert.equal(first.recordCounts.patients, 100);
  assert.equal(first.recordCounts.appointments, 50);
  assert.equal(first.recordCounts.laboratoryOrders, 40);
  assert.equal(first.recordCounts.radiologyStudies, 30);
});

test('failed manifest storage returns validation failure without role-local mutation', () => {
  const writes = [];
  const failing = { getItem: () => null, setItem: (key, value) => { writes.push([key, value]); if (key === CONNECTED_DEMO_SEED_KEY) throw new Error('quota'); } };
  const result = installConnectedDemoSeed(failing);
  assert.equal(result.installationStatus, INSTALLATION_STATUS.VALIDATION_FAILED);
  assert.equal(writes.some(([key]) => key === 'city-care-receptionist-v2'), false);
});

test('canonical clinical child records preserve laboratory and radiology relationships without authorization identities', () => {
  const dataset = createConnectedDemoDataset();
  assert.equal(dataset.laboratorySamples.length, 40);
  assert.equal(dataset.laboratoryResults.length, 40);
  assert.equal(dataset.laboratoryReports.length, 40);
  assert.equal(dataset.radiologyImages.length, 30);
  assert.equal(dataset.radiologyReports.length, 30);
  assert.equal(dataset.laboratoryReports.some((item) => item.status === 'Released'), false);
  assert.equal(dataset.radiologyReports.some((item) => item.status === 'Released'), false);
  assert.equal(dataset.laboratoryReports.every((report) => dataset.laboratoryResults.some((result) => result.resultId === report.resultId && result.sampleId === report.sampleId)), true);
  assert.equal(dataset.radiologyReports.every((report) => dataset.radiologyStudies.some((study) => study.studyId === report.studyId)), true);
});

