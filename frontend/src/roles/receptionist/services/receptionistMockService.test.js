import test from 'node:test';
import assert from 'node:assert/strict';

import { today } from '../mock/seed.js';
import { createMockService } from './receptionistMockService.js';

function fixture() {
  const memory = new Map();
  const storage = { getItem: (k) => memory.get(k), setItem: (k, v) => memory.set(k, v) };
  return { service: createMockService(storage), storage };
}
const patientData = {
  name: 'Nisha Kulkarni',
  gender: 'Female',
  dob: '1992-04-10',
  age: '34',
  mobile: '9876543210',
  address: '12, MG Road, Pune',
  emergencyName: 'Ravi Kulkarni',
  emergencyMobile: '9876543211',
  relationship: 'Spouse',
  documents: [],
};
test('seed references, dataset counts, bed occupancy and payments reconcile', () => {
  const { service } = fixture();
  const s = service.getSnapshot();
  assert.equal(s.patients.length, 160);
  assert.equal(s.doctors.length, 15);
  assert.equal(new Set(s.doctors.map((d) => d.department)).size, 8);
  assert.equal(s.beds.length, 40);
  assert.equal(s.ipd.length, 15);
  assert.equal(s.appointments.length, 120);
  for (const a of [...s.appointments, ...s.ipd]) {
    assert.ok(s.patients.some((p) => p.id === a.patientId));
    assert.ok(s.doctors.some((d) => d.id === a.doctorId));
    assert.equal(
      s.payments.filter((p) => p.targetId === a.id).reduce((sum, p) => sum + p.amount, 0),
      a.paid
    );
  }
  assert.equal(
    s.beds.filter((b) => b.status === 'Occupied').length,
    s.ipd.filter((i) => i.status === 'Admitted').length
  );
});
test('registration persists; same mobile never merges and validation is atomic', () => {
  const { service, storage } = fixture();
  const first = service.act('register', patientData);
  const second = service.act('register', patientData);
  assert.notEqual(first.id, second.id);
  assert.equal(createMockService(storage).getSnapshot().patients.length, 162);
  const before = service.getSnapshot();
  assert.throws(() => service.act('register', { ...patientData, mobile: '123' }), /mobile/);
  assert.equal(service.getSnapshot(), before);
  assert.ok(before.audit.some((a) => a.text.includes(second.id)));
});
test('appointment/payment/check-in, slot conflict and queue events stay connected', () => {
  const { service } = fixture();
  const a = service.act('book', {
    patientId: 'PT-1001',
    doctorId: 'DR-1',
    date: today(),
    time: '16:30',
    type: 'Walk-in',
  });
  assert.throws(
    () =>
      service.act('book', {
        patientId: 'PT-1002',
        doctorId: 'DR-1',
        date: today(),
        time: '16:30',
        type: 'Walk-in',
      }),
    /conflict/
  );
  assert.throws(() => service.act('appointment', { id: a.id, status: 'Checked-in' }), /payment/);
  service.act('payment', { targetId: a.id, amount: '200', method: 'Cash' });
  assert.equal(service.getSnapshot().appointments.find((r) => r.id === a.id).paid, 200);
  assert.throws(
    () => service.act('payment', { targetId: a.id, amount: 5000, method: 'Cash' }),
    /balance/
  );
  service.act('payment', { targetId: a.id, amount: '300', method: 'UPI', reference: 'DEMO-123' });
  const checked = service.act('appointment', { id: a.id, status: 'Checked-in' });
  assert.ok(checked.token);
  service.simulate('queue', { id: 'DR-1' });
  const queues = service
    .getSnapshot()
    .appointments.filter((r) => r.doctorId === 'DR-1' && r.date === today());
  assert.equal(queues.filter((r) => r.status === 'Serving').length, 1);
  assert.ok(queues.some((r) => r.status === 'Completed'));
  service.act('print', { id: checked.id });
  assert.match(service.getSnapshot().audit[0].text, /print/);
});
test('IPD gates: request does not occupy, authorized admission occupies, checkout cleans, release frees', () => {
  const { service } = fixture();
  const available = () => service.getSnapshot().beds.filter((b) => b.status === 'Available').length;
  const before = available();
  const request = service.act('requestAdmission', {
    patientId: 'PT-1081',
    doctorId: 'DR-6',
    reason: 'Observation for advised treatment',
    ward: 'General',
    attendant: 'Ravi Sharma',
    mobile: '9876543210',
    deposit: '3000',
  });
  assert.equal(available(), before);
  assert.throws(() => service.act('simulate:admission', { id: request.id }), /Role/);
  const admission = service.simulate('admission', { id: request.id });
  assert.equal(available(), before - 1);
  assert.throws(() => service.act('checkout', { id: admission.id }), /required/);
  service.act('payment', { targetId: admission.id, amount: '15000', method: 'Cash' });
  assert.equal(service.getSnapshot().ipd.find((i) => i.id === admission.id).clearance, false);
  assert.throws(() => service.simulate('clearance', { id: admission.id }), /Clinical/);
  service.simulate('clinical', { id: admission.id });
  service.simulate('clearance', { id: admission.id });
  assert.throws(() => service.act('checkout', { id: admission.id }), /handover/);
  service.act('handover', { id: admission.id });
  service.act('checkout', { id: admission.id });
  assert.equal(
    service.getSnapshot().beds.find((b) => b.id === admission.bedId).status,
    'Cleaning Pending'
  );
  assert.equal(available(), before - 1);
  service.simulate('release', { id: admission.bedId });
  assert.equal(available(), before);
  assert.throws(() => service.simulate('release', { id: admission.bedId }), /cleaning/);
});
test('follow-up eligibility, corrections, tasks, notifications and reset', () => {
  const { service } = fixture();
  const a = service.act('book', {
    patientId: 'PT-1001',
    doctorId: 'DR-1',
    date: today(),
    time: '16:45',
    type: 'Follow-up',
    followupId: 'FU-1',
  });
  assert.equal(a.fee, 0);
  assert.equal(service.getSnapshot().followups[0].status, 'Booked');
  service.act('correction', {
    patientId: 'PT-1001',
    id: 'PT-1001',
    reason: 'Please correct spelling',
  });
  assert.equal(service.getSnapshot().corrections[0].recordId, 'PT-1001');
  service.act('task', { text: 'Verify documents' });
  service.act('shift', { text: 'All documents verified and ready' });
  assert.ok(service.getSnapshot().notifications.filter((n) => !n.read).length > 1);
  service.act('read');
  assert.equal(service.getSnapshot().notifications.filter((n) => !n.read).length, 0);
  service.reset();
  assert.equal(service.getSnapshot().appointments.length, 120);
});

test('invalid dates, slots, role escalation and mismatched follow-ups fail without mutation', () => {
  const { service } = fixture();
  const before = service.getSnapshot();
  const draft = {
    patientId: 'PT-1001',
    doctorId: 'DR-1',
    date: today(),
    time: '16:30',
    type: 'Walk-in',
  };
  assert.throws(() => service.act('book', { ...draft, date: '2027-02-30' }), /date/);
  assert.throws(() => service.act('book', { ...draft, time: '16:59' }), /slot/);
  assert.throws(
    () => service.act('book', { ...draft, followupId: 'FU-2', type: 'Follow-up' }),
    /Follow-up/
  );
  assert.throws(
    () => service.act('appointment', { id: 'AP-1016', status: 'Serving' }),
    /Invalid status/
  );
  for (const action of [
    'approveAdmission',
    'assignBed',
    'clinical',
    'clearance',
    'release',
    'simulate:queue',
  ])
    assert.throws(() => service.act(action, { id: 'IPD-1001' }), /Role/);
  assert.equal(service.getSnapshot(), before);
});

test('reschedule and cancellation update slot usage; cancelled payments fund limited advance credit', () => {
  const { service } = fixture();
  const draft = {
    patientId: 'PT-1001',
    doctorId: 'DR-1',
    date: today(),
    time: '16:30',
    type: 'Walk-in',
  };
  const a = service.act('book', draft);
  service.act('payment', { targetId: a.id, amount: '500', method: 'Cash' });
  service.act('appointment', { id: a.id, status: 'Rescheduled', date: today(), time: '16:45' });
  const b = service.act('book', draft);
  service.act('appointment', { id: a.id, status: 'Cancelled' });
  assert.throws(
    () => service.act('payment', { targetId: a.id, amount: '1', method: 'Cash' }),
    /cannot receive/
  );
  service.act('payment', {
    targetId: b.id,
    amount: '500',
    method: 'Advance adjustment',
    reference: a.id,
  });
  const c = service.act('book', { ...draft, time: '16:45' });
  assert.throws(
    () =>
      service.act('payment', {
        targetId: c.id,
        amount: '1',
        method: 'Advance adjustment',
        reference: a.id,
      }),
    /Insufficient/
  );
});

test('storage quota failures retain the previously committed snapshot', () => {
  const storage = {
    getItem: () => null,
    setItem: () => {
      throw new Error('Storage full');
    },
  };
  const service = createMockService(storage);
  const before = service.getSnapshot();
  assert.throws(() => service.act('register', patientData), /Storage full/);
  assert.equal(service.getSnapshot(), before);
});
