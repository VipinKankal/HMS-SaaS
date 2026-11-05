import fs from 'node:fs';
import path from 'node:path';
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { fileURLToPath } from 'node:url';

import { modules } from '../constants/modules.js';
import { createDemoApi } from './mockAdminApi.js';
import { demoUuid } from '../../../utils/demo-uuid.js';
import { saveCatalog } from '../services/catalogService.js';
import { DEMO_KEY, readDemo, resetDemo } from './mockStorage.js';
import { catalogs, catalogPayload } from '../schemas/catalogSchema.js';
import { demoId, demoBranch, demoSession } from '../demo-data/seedDemo.js';
import { managementSchema, managementPayload } from '../schemas/managementSchema.js';
import { roleFields, staffSchema, buildStaffPayload } from '../schemas/staffSchema.js';

function setup() {
  const map = new Map();
  const storage = {
    getItem: (key) => map.get(key) ?? null,
    setItem: (key, value) => map.set(key, value),
  };
  const api = createDemoApi(storage);
  return { storage, api, map };
}
const data = (response) => response.data.data;
const formValues = (roleCode = 'DOCTOR') => ({
  roleCode,
  fullName: 'Demo Verification Staff',
  email: `${roleCode.toLowerCase()}@example.test`,
  phone: '+919876543210',
  branchId: demoBranch.id,
  departmentId: demoId(10),
  gender: 'FEMALE',
  dateOfBirth: '1990-01-01',
  joiningDate: '2026-11-01',
  employmentType: 'FULL_TIME',
  qualification: 'Professional qualification',
  designation: 'Consultant',
  registrationNumber: 'DEMO-1000',
  medicalCouncil: 'Demo Council',
  registrationJurisdiction: 'Maharashtra',
  specialization: 'General Medicine',
  experienceYears: '5',
  assignedDesk: 'Counter 1',
  laboratorySection: 'Pathology',
  imagingExpertise: 'MRI',
  consultationModes: 'In person',
  shiftDefinitionId: '',
  notes: 'Demo only',
  workUnit: 'Main Building',
  emergencyContact: '+919876543211',
});
test('controlled seed persists valid edits, preserves malformed storage and resets only its own key', () => {
  const { storage, map } = setup();
  const first = readDemo(storage);
  first.staff[0].firstName = 'Saved';
  storage.setItem(DEMO_KEY, JSON.stringify(first));
  assert.equal(readDemo(storage).staff[0].firstName, 'Saved');
  storage.setItem('unrelated', 'keep');
  resetDemo(storage);
  assert.equal(map.get('unrelated'), 'keep');
  storage.setItem(DEMO_KEY, 'invalid');
  assert.throws(() => readDemo(storage), /preserved|invalid/);
  assert.equal(map.get(DEMO_KEY), 'invalid');
});
test('all five role forms validate and omit stale professional fields from a different role', () => {
  for (const role of Object.keys(roleFields)) {
    const values = formValues(role);
    assert.equal(staffSchema.safeParse(values).success, true, role);
    const payload = buildStaffPayload(values, demoUuid());
    assert.equal(payload.roleCode, role);
    assert.equal(payload.demoDetails.workUnit, 'Main Building');
    if (role === 'RECEPTIONIST')
      assert.equal(payload.professionalDetails.registrationNumber, undefined);
  }
  assert.equal(staffSchema.safeParse({ ...formValues(), email: 'invalid' }).success, false);
  assert.equal(staffSchema.safeParse({ ...formValues(), registrationNumber: '' }).success, false);
});
test('adding staff creates linked invitation, profile, audit and notification, without activating the account', async () => {
  const { api, storage } = setup();
  const initial = readDemo(storage);
  const payload = buildStaffPayload(formValues(), demoUuid());
  const created = data(await api.post('/api/v1/staff/onboarding', payload));
  const current = readDemo(storage);
  assert.equal(current.staff.length, initial.staff.length + 1);
  assert.equal(current.invitations.length, initial.invitations.length + 1);
  assert.equal(created.accountStatus, 'PENDING_ACTIVATION');
  assert.equal(current.professional[created.staffId].registrationNumber, 'DEMO-1000');
  assert.equal(current.audit.length, initial.audit.length + 1);
  assert.equal(current.notifications.length, initial.notifications.length + 1);
  const retry = data(await api.post('/api/v1/staff/onboarding', payload));
  assert.equal(retry.staffId, created.staffId);
  assert.equal(readDemo(storage).staff.length, current.staff.length);
  await assert.rejects(
    api.post('/api/v1/staff/onboarding', { ...payload, requestKey: demoUuid() }),
    /email already exists/
  );
});
test('invitation resend/cancel remains local and rejects accepted lifecycle actions', async () => {
  const { api, storage } = setup();
  const pending = readDemo(storage).invitations.find((row) => row.status === 'SENT');
  await api.post(`/api/v1/staff/invitations/${pending.id}/resend`);
  assert.equal(readDemo(storage).invitations.find((row) => row.id === pending.id).resendCount, 1);
  await assert.rejects(api.post(`/api/v1/staff/invitations/${pending.id}/resend`), /wait/);
  await api.post(`/api/v1/staff/invitations/${pending.id}/revoke`);
  assert.equal(
    readDemo(storage).invitations.find((row) => row.id === pending.id).status,
    'REVOKED'
  );
  const accepted = readDemo(storage).invitations.find((row) => row.status === 'ACCEPTED');
  await assert.rejects(
    api.post(`/api/v1/staff/invitations/${accepted.id}/revoke`),
    /current state/
  );
});
test('shift assignment rejects overlaps and cancellation preserves the original record', async () => {
  const { api, storage } = setup();
  const state = readDemo(storage);
  const shift = state.shifts[0];
  await assert.rejects(
    api.post('/api/v1/staff/shifts/assignments', {
      userId: shift.userId,
      shiftDefinitionId: shift.shiftDefinitionId,
      shiftDate: shift.shiftDate,
    }),
    /overlapping/
  );
  await api.post(`/api/v1/staff/shifts/assignments/${shift.id}/cancel`);
  assert.equal(readDemo(storage).shifts.find((row) => row.id === shift.id).status, 'CANCELLED');
});
test('Ward to Room to Bed hierarchy is linked and occupied beds cannot be changed through metadata', async () => {
  const { api, storage } = setup();
  const ward = data(
    await api.post('/api/v1/wards', {
      name: 'Demo Ward',
      code: 'DEMO-W',
      wardType: 'GENERAL',
      status: 'ACTIVE',
    })
  );
  const room = data(
    await api.post('/api/v1/rooms', {
      wardId: ward.id,
      roomNumber: 'DEMO-1',
      roomType: 'GENERAL',
      status: 'ACTIVE',
      location: '2',
    })
  );
  const bed = data(
    await api.post('/api/v1/beds', {
      roomId: room.id,
      bedNumber: 'DEMO-B1',
      bedType: 'STANDARD',
      status: 'AVAILABLE',
      active: true,
    })
  );
  assert.equal(bed.wardId, ward.id);
  assert.equal(room.capacity, 4);
  const occupied = readDemo(storage).catalogs.beds.find((row) => row.status === 'OCCUPIED');
  await assert.rejects(
    api.request({
      method: 'put',
      url: `/api/v1/beds/${occupied.id}`,
      data: { ...occupied, status: 'AVAILABLE' },
    }),
    /occupancy/
  );
  await assert.rejects(
    api.request({
      method: 'put',
      url: `/api/v1/wards/${occupied.wardId}`,
      data: {
        ...readDemo(storage).catalogs.wards.find((row) => row.id === occupied.wardId),
        status: 'INACTIVE',
      },
    }),
    /occupied/
  );
});
test('catalog payloads contain no prices and approved demo forms have required field counts', () => {
  assert.equal(catalogs.laboratory.fields.length, 12);
  assert.equal(catalogs.radiology.fields.length, 12);
  assert.equal(catalogs.wards.fields.length, 6);
  assert.equal(catalogs.rooms.fields.length, 6);
  assert.equal(catalogs.beds.fields.length, 6);
  assert.equal(catalogs['ipd-packages'].fields.length, 12);
  const body = catalogPayload('wards', {
    name: 'Demo Ward',
    code: 'DEMO',
    wardType: 'GENERAL',
    status: 'ACTIVE',
    description: 'Metadata',
    branch: demoBranch.name,
  });
  assert.equal('price' in body, false);
  assert.equal('branch' in body, false);
});
test('package definition edits append history and never configure or activate pricing', async () => {
  const { api, storage } = setup();
  const before = readDemo(storage).catalogs['ipd-packages'][0];
  const updated = data(
    await api.post(`/api/v1/hospital-admin/ipd-packages/${before.id}/versions`, {
      ...before,
      name: 'Revised Demo Definition',
    })
  );
  assert.equal(updated.currentVersion, 2);
  assert.equal(updated.status, 'DRAFT');
  assert.equal(updated.pricingStatus, 'PRICING_REQUIRED');
  const versions = data(await api.get(`/api/v1/hospital-admin/ipd-packages/${before.id}/versions`));
  assert.equal(versions.length, 2);
  assert.equal(versions[0].name, before.name);
  await assert.rejects(
    api.post('/api/v1/lab-test-masters', { name: 'Bad', code: 'BAD', price: 500 }),
    /Owner pricing/
  );
});
test('notification read/clear persists and keeps audit events intact', async () => {
  const { api, storage } = setup();
  const initial = readDemo(storage);
  const item = initial.notifications[0];
  await api.post(`/api/v1/notifications/${item.id}/read`);
  assert.ok(readDemo(storage).notifications[0].readAt);
  await api.post('/api/v1/notifications/clear-all');
  assert.equal(data(await api.get('/api/v1/notifications')).totalElements, 0);
  assert.equal(readDemo(storage).audit.length, initial.audit.length);
});
test('password simulation never persists password values or changes real authentication', async () => {
  const { api, map } = setup();
  const currentPassword = 'DemoCurrent-UNIQUE',
    newPassword = 'DemoNew-UNIQUE';
  await api.post('/api/v1/auth/change-password', { currentPassword, newPassword });
  const saved = map.get(DEMO_KEY);
  assert.equal(saved.includes(currentPassword), false);
  assert.equal(saved.includes(newPassword), false);
  assert.equal(
    managementSchema('password').safeParse({
      currentPassword,
      newPassword,
      confirmPassword: 'different',
    }).success,
    false
  );
  assert.deepEqual(
    managementPayload('password', { currentPassword, newPassword, confirmPassword: newPassword }),
    { currentPassword, newPassword }
  );
});
test('dashboard metrics agree with the persisted demo records and unsupported network paths fail closed', async () => {
  const { api, storage } = setup();
  const state = readDemo(storage);
  const metrics = data(await api.get('/api/v1/staff/dashboard'));
  assert.equal(metrics.totalStaff, state.staff.length);
  assert.equal(
    metrics.activeLoginAccounts,
    state.staff.filter((row) => row.accountStatus === 'ACTIVE').length
  );
  assert.equal(
    metrics.expiringDocuments,
    state.documents.filter((row) => row.expiringSoon && !row.expired).length
  );
  await assert.rejects(api.get('https://example.test/api/v1/staff'), /local demo/);
  await assert.rejects(api.get('/api/v1/not-a-demo-route'), /local demo/);
});
test('failed storage writes do not report successful demo changes', async () => {
  const { api, storage } = setup();
  readDemo(storage);
  storage.setItem = () => {
    throw new Error('Quota exceeded');
  };
  await assert.rejects(
    api.post('/api/v1/lab-test-masters', { name: 'Quota Demo', code: 'QUOTA', status: 'ACTIVE' }),
    /Quota/
  );
});

test('new catalog form submission accepts a null existing record', async () => {
  const { api } = setup();
  const result = await saveCatalog(
    api,
    demoSession,
    demoBranch,
    'laboratory',
    {
      name: 'Null-safe Demo Test',
      code: 'NULL-QA',
      categoryId: '',
      sampleTypeId: '',
      collectionMethod: '',
      measurementUnits: '',
      referenceRangeConfig: '',
      turnaroundMinutes: '',
      preparationInstructions: '',
      resultFormat: '',
      status: 'ACTIVE',
      branch: demoBranch.name,
    },
    null
  );
  assert.ok(result.id);
  assert.equal(result.name, 'Null-safe Demo Test');
});
test('demo access transitions cannot activate an unaccepted invitation', async () => {
  const { api, storage } = setup();
  const pending = readDemo(storage).staff.find((row) => row.accountStatus === 'PENDING_ACTIVATION');
  await api.request({
    method: 'patch',
    url: `/api/v1/staff/${pending.id}/access/status`,
    data: { status: 'DISABLED', reason: 'Demo test' },
  });
  await assert.rejects(
    api.request({
      method: 'patch',
      url: `/api/v1/staff/${pending.id}/access/status`,
      data: { status: 'ACTIVE', reason: 'Demo test' },
    }),
    /accepted/
  );
  assert.equal(
    readDemo(storage).staff.find((row) => row.id === pending.id).accountStatus,
    'DISABLED'
  );
});
test('document upload and review stay local, replacement preserves the earlier file', async () => {
  const { api, storage } = setup();
  const person = readDemo(storage).staff[0];
  const first = data(
    await api.post('/api/v1/staff/documents', {
      staffId: person.id,
      category: 'QUALIFICATION',
      title: 'Demo Upload',
      fileName: 'demo.pdf',
      mimeType: 'application/pdf',
      contentBase64: btoa('%PDF-1.4 demo-only fixture'),
    })
  );
  await api.request({
    method: 'patch',
    url: `/api/v1/staff/documents/${first.metadataId}/verify`,
    data: {
      verificationStatus: 'VERIFIED',
      expiresAt: '2099-01-01T00:00:00Z',
      remarks: 'Demo review',
    },
  });
  const second = data(
    await api.post('/api/v1/staff/documents', {
      staffId: person.id,
      category: 'QUALIFICATION',
      title: 'Replacement Demo',
      fileName: 'replacement.pdf',
      mimeType: 'application/pdf',
      contentBase64: btoa('%PDF-1.4 replacement fixture'),
      replacesMetadataId: first.metadataId,
    })
  );
  const saved = readDemo(storage);
  assert.equal(
    saved.documents.find((row) => row.metadataId === first.metadataId).replacedBy,
    second.metadataId
  );
  assert.ok(saved.documents.find((row) => row.metadataId === first.metadataId).contentBase64);
  assert.equal(
    saved.documents.find((row) => row.metadataId === second.metadataId).verificationStatus,
    'UNVERIFIED'
  );
});
test('manual checklist updates recompute progress without activating the account', async () => {
  const { api, storage } = setup();
  const person = readDemo(storage).staff.find((row) => row.accountStatus === 'PENDING_ACTIVATION');
  await api.request({
    method: 'patch',
    url: `/api/v1/staff/${person.id}/checklist`,
    data: { task: 'ORIENTATION', completed: true },
  });
  const current = readDemo(storage);
  const checklist = current.checklists[person.id];
  assert.equal(
    checklist.completionPercent,
    Math.round(
      (checklist.checkpoints.filter((row) => row.completed).length / checklist.checkpoints.length) *
        100
    )
  );
  assert.equal(
    current.staff.find((row) => row.id === person.id).accountStatus,
    'PENDING_ACTIVATION'
  );
  await assert.rejects(
    api.request({
      method: 'patch',
      url: `/api/v1/staff/${person.id}/checklist`,
      data: { task: 'INVITATION', completed: true },
    }),
    /derived/
  );
});

test('all fifteen modules resolve every local CSS import', () => {
  assert.equal(Object.keys(modules).length, 15);
  const folder = fileURLToPath(new URL('../pages/', import.meta.url));
  const walk = (dir) =>
    fs
      .readdirSync(dir, { withFileTypes: true })
      .flatMap((entry) =>
        entry.isDirectory() ? walk(path.join(dir, entry.name)) : [path.join(dir, entry.name)]
      );
  const pages = walk(folder).filter((file) => file.endsWith('.jsx'));
  assert.ok(pages.length >= 40);
  for (const file of pages) {
    const source = fs.readFileSync(file, 'utf8');
    const cssImports = [...source.matchAll(/import\s+['"](\.\/[^'"]+\.css)['"]/g)];
    for (const [, cssImport] of cssImports) {
      assert.ok(fs.existsSync(path.resolve(path.dirname(file), cssImport)), `${file}: ${cssImport}`);
    }
  }
});
