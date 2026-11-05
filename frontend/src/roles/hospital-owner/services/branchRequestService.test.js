import { test } from 'node:test';
import assert from 'node:assert/strict';

import {
  stepFields,
  defaultValues,
  validateDraft,
  branchRequestSchema,
} from '../schemas/branchRequestSchema.js';
import {
  storageKey,
  saveBranchDraft,
  resetBranchDraft,
  readBranchRequests,
  submitBranchRequest,
  demoOwnerContext as owner,
} from './branchRequestService.js';

const memory = () => {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
  };
};
const complete = {
  ...defaultValues,
  branchName: '  Pune East Hospital  ',
  branchType: 'Additional Branch',
  branchCategory: 'Hospital',
  contactNumber: '+91 98765 43210',
  fullAddress: '24 Hospital Road',
  city: 'Pune',
  state: 'Maharashtra',
  pinCode: '411005',
  preferredPlan: 'standard',
};
test('approved field allocation is exactly 9 + 10 + 1 with six facilities', () => {
  assert.equal(Object.keys(defaultValues).length, 20);
  assert.deepEqual(
    stepFields.map((fields) => fields.length),
    [9, 10, 1]
  );
  assert.equal(
    Object.values(defaultValues).filter((value) => typeof value === 'boolean').length,
    6
  );
});
test('full schema validates and trims required values', () => {
  assert.equal(branchRequestSchema.parse(complete).branchName, 'Pune East Hospital');
  assert.equal(branchRequestSchema.safeParse(defaultValues).success, false);
  assert.equal(branchRequestSchema.safeParse({ ...complete, branchName: '  ' }).success, false);
  assert.equal(
    branchRequestSchema.safeParse({ ...complete, branchName: 'a'.repeat(201) }).success,
    false
  );
});
test('optional emails, numeric boundaries, pin, phone and plan are validated', () => {
  for (const patch of [
    { branchEmail: 'bad' },
    { expectedDoctors: '-1' },
    { expectedStaff: '1.5' },
    { expectedMonthlyVisits: '1e4' },
    { expectedDailyPatients: '2147483648' },
    { pinCode: '123' },
    { contactNumber: '123' },
    { preferredPlan: '' },
    { opd: 'true' },
  ])
    assert.equal(branchRequestSchema.safeParse({ ...complete, ...patch }).success, false);
  assert.equal(
    branchRequestSchema.safeParse({
      ...complete,
      expectedDoctors: '0',
      expectedStaff: '12',
      branchEmail: 'east@example.com',
    }).success,
    true
  );
});
test('partial drafts allow missing required fields but reject invalid optional input', () => {
  assert.equal(validateDraft(defaultValues).success, true);
  assert.equal(validateDraft({ ...defaultValues, branchEmail: 'bad' }).success, false);
  assert.equal(validateDraft({ ...defaultValues, expectedStaff: '-1' }).success, false);
});
test('save and restore draft values, identifier, step and timestamp', () => {
  const store = memory();
  const initial = readBranchRequests(owner, store);
  const draft = { ...initial.draft, step: 2, values: { ...complete, ipd: true } };
  const saved = saveBranchDraft(owner, draft, store);
  assert.equal(saved.draft.id, initial.draft.id);
  assert.equal(saved.draft.values.ipd, true);
  assert.equal(saved.draft.step, 2);
  assert.ok(saved.draft.updatedAt);
  assert.deepEqual(readBranchRequests(owner, store), saved);
});
test('submit validates everything and is idempotent across retries', () => {
  const store = memory();
  const draft = readBranchRequests(owner, store).draft;
  assert.throws(() => submitBranchRequest(owner, draft, store));
  const valid = { ...draft, values: complete };
  const submitted = submitBranchRequest(owner, valid, store);
  assert.equal(submitted.draft.status, 'Submitted');
  assert.equal(submitted.requests.length, 1);
  assert.equal(submitBranchRequest(owner, valid, store).requests.length, 1);
  assert.throws(() => saveBranchDraft(owner, valid, store));
  assert.ok(!JSON.stringify(submitted).includes('activatedAt'));
});
test('reset preserves submitted requests and unrelated storage', () => {
  const store = memory();
  store.setItem('other', 'keep');
  const draft = readBranchRequests(owner, store).draft;
  submitBranchRequest(owner, { ...draft, values: complete }, store);
  const reset = resetBranchDraft(owner, store);
  assert.equal(reset.requests.length, 1);
  assert.equal(reset.draft.status, 'Draft');
  assert.notEqual(reset.draft.id, draft.id);
  assert.equal(store.getItem('other'), 'keep');
});
test('tenant isolation and owner role enforced at service boundary', () => {
  const store = memory();
  saveBranchDraft(owner, readBranchRequests(owner, store).draft, store);
  const other = { ...owner, organizationId: 'other-org' };
  assert.notEqual(storageKey(owner), storageKey(other));
  assert.equal(readBranchRequests(other, store).draft.updatedAt, null);
  assert.throws(() => readBranchRequests({ ...owner, role: 'SUPER_ADMIN' }, store));
  store.setItem(storageKey(other), store.getItem(storageKey(owner)));
  assert.throws(() => readBranchRequests(other, store));
});
test('malformed and invalid storage is never overwritten', () => {
  for (const raw of ['{bad', '{}', 'null']) {
    const store = memory();
    store.setItem(storageKey(owner), raw);
    assert.throws(() => readBranchRequests(owner, store));
    assert.equal(store.getItem(storageKey(owner)), raw);
  }
});
test('stale draft cannot overwrite a newer draft', () => {
  const store = memory();
  const draft = readBranchRequests(owner, store).draft;
  saveBranchDraft(owner, draft, store);
  resetBranchDraft(owner, store);
  assert.throws(() => saveBranchDraft(owner, draft, store));
  assert.throws(() => submitBranchRequest(owner, { ...draft, values: complete }, store));
});
test('storage failures propagate without claiming a save succeeded', () => {
  const store = memory();
  const draft = readBranchRequests(owner, store).draft;
  store.setItem = () => {
    throw new Error('Storage quota exceeded');
  };
  assert.throws(() => saveBranchDraft(owner, draft, store), /quota/);
});
