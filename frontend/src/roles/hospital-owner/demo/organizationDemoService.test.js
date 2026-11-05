import { test } from 'node:test';
import assert from 'node:assert/strict';

import {
  STORAGE_KEY,
  saveProfile,
  exportProfile,
  validateProfile,
  loadOrganization,
  profileCompletion,
} from './organizationDemoService.js';

const memory = () => {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
  };
};
test('seed once, preserve saved data and registration preview', () => {
  const storage = memory();
  const preview = memory();
  preview.setItem(
    'hms-hospital-registration-preview',
    JSON.stringify({ hospitalName: 'Existing Hospital' })
  );
  const data = loadOrganization(storage, preview);
  assert.equal(data.profile.hospitalName, 'Existing Hospital');
  const raw = storage.getItem(STORAGE_KEY);
  assert.deepEqual(loadOrganization(storage, preview), data);
  assert.equal(storage.getItem(STORAGE_KEY), raw);
  assert.equal(data.branches.filter((b) => b.admin.firstLoginAt).length, 4);
  assert.equal(data.branches[4].subscription.startsAt, null);
});
test('profile edits preserve subscription state and reject invalid fields', () => {
  const storage = memory();
  const data = loadOrganization(storage, memory());
  assert.deepEqual(validateProfile(data.profile), {});
  assert.equal(profileCompletion(data.profile), 100);
  const saved = saveProfile(
    { ...data.profile, hospitalName: 'Updated Hospital', hospitalCode: 'TAMPERED' },
    storage
  );
  assert.equal(saved.profile.hospitalName, 'Updated Hospital');
  assert.equal(saved.profile.hospitalCode, data.profile.hospitalCode);
  assert.deepEqual(saved.branches, data.branches);
  assert.equal(saved.activity.length, data.activity.length + 1);
  assert.throws(() => saveProfile({ ...saved.profile, officialEmail: 'invalid' }, storage));
  assert.equal(
    loadOrganization(storage, memory()).profile.officialEmail,
    data.profile.officialEmail
  );
  assert.ok(validateProfile({ ...data.profile, website: 'javascript:alert(1)' }).website);
});
test('export allowlist excludes admin records and unapproved fields', () => {
  const data = loadOrganization(memory(), memory());
  data.profile.password = 'private';
  data.branches[0].secret = 'private';
  const output = JSON.stringify(exportProfile(data));
  assert.ok(!output.includes('private'));
  assert.ok(!output.includes('firstLoginAt'));
  assert.ok(!output.includes('subscription'));
});
test('invalid stored data is preserved', () => {
  const storage = memory();
  storage.setItem(STORAGE_KEY, '{bad');
  assert.throws(() => loadOrganization(storage, memory()));
  assert.equal(storage.getItem(STORAGE_KEY), '{bad');
});
