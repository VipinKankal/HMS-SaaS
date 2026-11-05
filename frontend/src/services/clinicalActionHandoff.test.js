import test from 'node:test';
import assert from 'node:assert/strict';

import { bootstrapConnectedDemoSeed } from './connectedDemoSeed.js';
import { createClinicalProviderBridge } from './clinicalDemoIntegration.js';

function storage() { const data = new Map(); return { getItem: (key) => data.get(key) ?? null, setItem: (key, value) => data.set(key, value) }; }
function bridge(local = storage()) { return { local, clinical: createClinicalProviderBridge({ storage: local, role: 'RECEPTIONIST', actorId: 'STAFF-0002', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01' }) }; }

test('booking handoff creates stable patient and appointment and remains idempotent', () => {
  const { clinical } = bridge();
  const patient = clinical.adapter.registerPatient({ patientId: 'PAT-LEGACY-PT-1001', legacyPatientId: 'PT-1001', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01', name: 'Legacy Demo Patient', status: 'ACTIVE' });
  const appointment = { appointmentId: 'APT-LEGACY-AP-1001', legacyAppointmentId: 'AP-1001', organizationId: 'DEMO-HOSP-001', patientId: patient.patientId, doctorId: 'STAFF-0001', date: '2026-11-05', status: 'Booked' };
  const first = clinical.adapter.bookAppointment(appointment);
  const second = clinical.adapter.bookAppointment(appointment);
  assert.equal(first.appointmentId, 'APT-LEGACY-AP-1001');
  assert.deepEqual(second, first);
  assert.equal(clinical.read().records.appointments.filter((item) => item.appointmentId === first.appointmentId).length, 1);
  assert.equal(first.doctorId, 'STAFF-0001');
});

test('booking rejects cross-branch and cross-tenant identities without mutation', () => {
  const { clinical } = bridge();
  assert.throws(() => clinical.adapter.bookAppointment({ appointmentId: 'APT-BAD', organizationId: 'DEMO-HOSP-002', patientId: 'PAT-1', doctorId: 'STAFF-0001', status: 'Booked' }), /branch|tenant|Permission|organization/i);
});

test('check-in creates one queue entry referencing the canonical appointment', () => {
  const { clinical } = bridge();
  clinical.adapter.registerPatient({ patientId: 'PAT-LEGACY-PT-1002', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01', name: 'Queue Patient', status: 'ACTIVE' });
  clinical.adapter.bookAppointment({ appointmentId: 'APT-LEGACY-AP-1002', organizationId: 'DEMO-HOSP-001', patientId: 'PAT-LEGACY-PT-1002', doctorId: 'STAFF-0001', status: 'Booked' });
  const first = clinical.adapter.checkInAppointment('APT-LEGACY-AP-1002');
  const second = clinical.adapter.checkInAppointment('APT-LEGACY-AP-1002');
  assert.equal(first.appointmentId, 'APT-LEGACY-AP-1002');
  assert.deepEqual(second, first);
  assert.equal(clinical.read().records.queueEntries.length, 1);
});

test('refresh preserves the canonical booking and existing seed data', () => {
  const local = storage();
  bootstrapConnectedDemoSeed(local);
  const first = bridge(local).clinical;
  first.adapter.bookAppointment({ appointmentId: 'APT-LEGACY-AP-1003', organizationId: 'DEMO-HOSP-001', patientId: 'PAT-0001', doctorId: 'STAFF-0001', status: 'Booked' });
  const second = bridge(local).clinical;
  assert.equal(second.read().records.appointments.some((item) => item.appointmentId === 'APT-LEGACY-AP-1003'), true);
  assert.equal(JSON.parse(local.getItem('hms-shared-workflow-v1')).patients.some((item) => item.patientId === 'PAT-0001'), true);
});
