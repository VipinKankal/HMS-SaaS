import { test } from 'node:test';
import assert from 'node:assert/strict';

import { createDemoApi } from './mockAdminApi.js';
import { staffName } from '../services/staffName.js';
import { csvText, parseCsv } from '../services/csv.js';
import { readDemo, resetDemo } from './mockStorage.js';
import { linkedDemo } from '../demo-data/linkedDemo.js';
import { validateBulk } from '../services/bulkImport.js';
import { hospitalAdminNavigation } from '../constants/modules.js';
import { seedDemo, demoBranch, demoSession } from '../demo-data/seedDemo.js';
import { catalogPath, canonicalCatalogPath } from '../constants/catalogRoutes.js';
import { changeDepartment, markActionReviewed } from '../services/adminEnhancements.js';
import { adminTasks, accessRisk, staffReadiness, catalogReadiness } from '../services/readiness.js';

const context = { session: demoSession, branch: demoBranch };
test('full staff names remain searchable after onboarding splits middle names', async () => {
  const local = storage();
  const api = createDemoApi(local);
  const data = readDemo(local);
  const row = {
    fullName: 'V21 Demo Staff', email: 'full.name@example.test', roleCode: 'RECEPTIONIST',
    departmentId: data.departments[2].id, qualification: 'BSc', designation: 'Receptionist',
  };
  const entry = validateBulk([row], 'staff', data, demoBranch.id)[0];
  assert.equal(entry.status, 'VALID', entry.error);
  await api.request({ method: 'post', url: '/api/v1/staff/onboarding', data: entry.value });
  const response = await api.get('/api/v1/staff/directory', { params: { query: row.fullName } });
  const people = response.data.data.content;
  assert.equal(people.length, 1);
  assert.equal(staffName(people[0]), row.fullName);
  assert.equal(readDemo(local).invitations.find(invite => invite.userId === people[0].id).staffName, row.fullName);
  assert.equal(staffName(null), '');
});
function storage() {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
  };
}
test('V2.2 sidebar exposes exactly the approved 17 items and destinations', () => {
  assert.deepEqual(
    hospitalAdminNavigation.map((row) => row.title),
    [
      'Dashboard',
      'Smart Staff Onboarding',
      'Invitation Tracking',
      'Login Access Control',
      'Staff Directory 360°',
      'Duty & Shift Management',
      'Staff Role Change',
      'Staff Documents',
      'Onboarding Checklist',
      'Ward / Room / Bed',
      'IPD Packages',
      'Laboratory Catalog',
      'Radiology Catalog',
      'Staff Activity & Audit',
      'Notifications',
      'Profile & Security',
      'Logout',
    ]
  );
  assert.deepEqual(hospitalAdminNavigation.map((row) => row.path), [
    '/hospital-admin', '/hospital-admin/onboarding', '/hospital-admin/invitations',
    '/hospital-admin/access', '/hospital-admin/staff', '/hospital-admin/shifts',
    '/hospital-admin/staff', '/hospital-admin/documents', '/hospital-admin/checklists',
    '/hospital-admin/ward-room-bed', '/hospital-admin/ipd-packages',
    '/hospital-admin/laboratory-radiology/laboratory',
    '/hospital-admin/laboratory-radiology/radiology', '/hospital-admin/audit',
    '/hospital-admin/notifications', '/hospital-admin/profile', '/sign-in',
  ]);
  const permitted = (permissions) => hospitalAdminNavigation
    .filter((row) => !row.permission || permissions.includes(row.permission))
    .map((row) => row.key);
  assert.ok(permitted(['USER_VIEW']).includes('directory'));
  assert.ok(!permitted(['USER_VIEW']).includes('audit'));
  assert.ok(permitted(['USER_VIEW', 'STAFF_AUDIT_VIEW']).includes('audit'));
  assert.ok(!permitted([]).includes('documents'));
  for (const kind of ['laboratory', 'radiology', 'wards', 'rooms', 'beds', 'ipd-packages'])
    for (const suffix of ['', '/add', '/abc/edit', '/abc', '/bulk'])
      assert.equal(
        canonicalCatalogPath('/hospital-admin/catalogs/' + kind + suffix),
        catalogPath(kind) + suffix
      );
  assert.equal(
    canonicalCatalogPath('/hospital-admin/catalogs/rooms?wardId=x'),
    catalogPath('rooms') + '?wardId=x'
  );
});
test('readiness uses linked checklist and active account without changing lifecycle', () => {
  const data = linkedDemo(seedDemo()),
    person = data.staff[0],
    original = person.accountStatus;
  const score = staffReadiness(data, person);
  assert.ok(score.score >= 0 && score.score <= 100);
  assert.equal(person.accountStatus, original);
  data.checklists[person.id].checkpoints.forEach((row) => (row.completed = true));
  person.accountStatus = 'ACTIVE';
  assert.equal(staffReadiness(data, person).score, 100);
});
test('catalog readiness detects missing sample, modality and invalid hierarchy; owner price is excluded', () => {
  const data = seedDemo();
  assert.deepEqual(catalogReadiness(data, 'laboratory', { name: 'Test', code: 'A' }).missing, [
    'Sample type',
  ]);
  assert.deepEqual(catalogReadiness(data, 'radiology', { name: 'Scan', code: 'B' }).missing, [
    'Modality',
  ]);
  assert.ok(
    catalogReadiness(data, 'rooms', { roomNumber: '1', wardId: 'unrelated' }).missing.includes(
      'Valid ward'
    )
  );
  assert.ok(
    catalogReadiness(data, 'ipd-packages', { name: 'Package', code: 'C', includedServices: [{}] })
      .status === 'COMPLETE'
  );
});
test('action conditions resolve from underlying records rather than reviewed status', () => {
  const data = linkedDemo(seedDemo());
  const task = adminTasks(data).find((row) => row.module === 'Shifts');
  assert.ok(task);
  data.reviewedActions = { [task.id]: 'now' };
  assert.equal(adminTasks(data).find((row) => row.id === task.id).status, 'REVIEWED');
  data.shifts.push({ id: 'new-assignment', userId: task.recordId, status: 'ASSIGNED' });
  assert.ok(!adminTasks(data).some((row) => row.id === task.id));
});
test('CSV escapes quotes, commas, line breaks and spreadsheet formulas', () => {
  const encoded = csvText(
    ['name', 'value'],
    [
      ['A, B', 'a"b\nc'],
      ['=SUM(1,2)', '@formula'],
    ]
  );
  const rows = parseCsv(encoded);
  assert.equal(rows[0].name, 'A, B');
  assert.equal(rows[0].value, 'a"b\nc');
  assert.equal(rows[1].name, "'=SUM(1,2)");
  assert.throws(() => parseCsv('a,a\nx,y'), /Duplicate/);
  assert.throws(() => parseCsv('a\n"unclosed'), /Unclosed/);
});
test('bulk staff validates roles, professional fields, duplicate emails and same-branch departments', () => {
  const data = seedDemo();
  const row = {
    fullName: 'CSV Demo Staff',
    email: 'csv.demo@example.test',
    roleCode: 'DOCTOR',
    departmentId: data.departments[0].id,
    phone: '+919876543210',
    qualification: 'MBBS',
    designation: 'Consultant',
    registrationNumber: 'TEST-100',
    medicalCouncil: 'Demo Council',
    registrationJurisdiction: 'Maharashtra',
  };
  const result = validateBulk(
    [
      row,
      row,
      { ...row, email: 'wrong@example.test', roleCode: 'HOSPITAL_OWNER' },
      { ...row, email: 'other@example.test', departmentId: 'unrelated' },
    ],
    'staff',
    data,
    demoBranch.id
  );
  assert.equal(result[0].status, 'VALID');
  assert.match(result[1].error, /Duplicate/);
  assert.equal(result[2].status, 'INVALID');
  assert.match(result[3].error, /branch/);
});
test('bulk catalog validates parents, rejects price columns and creates pending staff through existing service', async () => {
  const data = seedDemo();
  assert.equal(
    validateBulk(
      [
        {
          wardId: 'unrelated',
          roomNumber: 'R1',
          roomType: 'GENERAL',
          location: 'Floor 1',
          status: 'ACTIVE',
        },
      ],
      'rooms',
      data,
      demoBranch.id
    )[0].status,
    'INVALID'
  );
  assert.match(
    validateBulk(
      [{ name: 'Test', code: 'T1', status: 'ACTIVE', price: '100' }],
      'laboratory',
      data,
      demoBranch.id
    )[0].error,
    /Unsupported/
  );
  const row = {
    fullName: 'Import Demo Receptionist',
    email: 'import@example.test',
    roleCode: 'RECEPTIONIST',
    departmentId: data.departments[2].id,
    qualification: 'BSc',
    designation: 'Receptionist',
  };
  const entry = validateBulk([row], 'staff', data, demoBranch.id)[0];
  assert.equal(entry.status, 'VALID', entry.error);
  const local = storage(),
    api = createDemoApi(local);
  await api.request({ method: 'post', url: '/api/v1/staff/onboarding', data: entry.value });
  const created = readDemo(local).staff.find((person) => person.email === row.email);
  assert.equal(created.accountStatus, 'PENDING_ACTIVATION');
  assert.ok(readDemo(local).invitations.some((invite) => invite.userId === created.id));
  await assert.rejects(
    () =>
      api.request({
        method: 'post',
        url: '/api/v1/staff/onboarding',
        data: { ...entry.value, requestKey: 'other' },
      }),
    /email/
  );
});
test('same-branch department changes preserve role and shifts with immutable history and notification', () => {
  globalThis.localStorage = storage();
  const data = resetDemo(),
    person = data.staff[0],
    role = [...person.roleCodes],
    shifts = structuredClone(data.shifts);
  changeDepartment(context, person.id, {
    departmentId: data.departments[1].id,
    workUnit: 'Cardiology Desk',
    reason: 'Coverage update',
    effectiveDate: new Date().toLocaleDateString('en-CA'),
  });
  const saved = readDemo();
  assert.deepEqual(saved.staff[0].roleCodes, role);
  assert.deepEqual(saved.shifts, shifts);
  assert.equal(saved.staff[0].departmentHistory.length, 1);
  assert.equal(saved.audit[0].action, 'STAFF_DEPARTMENT_CHANGED');
  assert.equal(saved.notifications[0].eventType, 'STAFF_DEPARTMENT_CHANGED');
  assert.throws(
    () =>
      changeDepartment({ ...context, session: { ...demoSession, permissions: [] } }, person.id, {}),
    /permission/
  );
});
test('future department change is scheduled and applies only when its date arrives', () => {
  globalThis.localStorage = storage();
  const data = resetDemo(),
    person = data.staff[0],
    previous = person.departmentId;
  const future = new Date();
  future.setDate(future.getDate() + 1);
  changeDepartment(context, person.id, {
    departmentId: data.departments[1].id,
    workUnit: 'Future Unit',
    reason: 'Planned coverage',
    effectiveDate: future.toLocaleDateString('en-CA'),
  });
  const scheduled = readDemo();
  assert.equal(scheduled.staff[0].departmentId, previous);
  scheduled.staff[0].pendingDepartmentChange.effectiveDate = new Date().toLocaleDateString('en-CA');
  const applied = linkedDemo(scheduled);
  assert.equal(applied.staff[0].departmentId, data.departments[1].id);
  assert.equal(applied.staff[0].departmentHistory[0].status, 'APPLIED');
});
test('review does not mark unresolved tasks completed, and notification unread remains local', async () => {
  globalThis.localStorage = storage();
  const data = resetDemo();
  const task = adminTasks(data)[0];
  markActionReviewed(context, task.id);
  assert.equal(adminTasks(readDemo()).find((row) => row.id === task.id).status, 'REVIEWED');
  const api = createDemoApi(localStorage),
    notification = readDemo().notifications[0];
  await api.request({ method: 'post', url: '/api/v1/notifications/' + notification.id + '/read' });
  await api.request({
    method: 'post',
    url: '/api/v1/notifications/' + notification.id + '/unread',
  });
  assert.equal(readDemo().notifications[0].readAt, null);
});
test('access alerts only describe modeled invitation or simulated security conditions', () => {
  const data = seedDemo();
  const person = data.staff[0];
  person.accountStatus = 'ACTIVE';
  data.invitations = data.invitations.filter((row) => row.userId !== person.id);
  assert.ok(accessRisk(data, person).includes('Active account without accepted invitation'));
});
