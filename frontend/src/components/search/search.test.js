import { test } from 'node:test';
import assert from 'node:assert/strict';

import { matchesSearch } from './search.js';

test('single search matches permitted text, identifiers and status regardless of case', () => {
  const row = ['PAT-001', 'Anjali Sharma', 'ACTIVE', 42];
  assert.equal(matchesSearch(row, '  ANJALI  '), true);
  assert.equal(matchesSearch(row, 'pat-001'), true);
  assert.equal(matchesSearch(row, 'active'), true);
  assert.equal(matchesSearch(row, '42'), true);
  assert.equal(matchesSearch(row, 'not present'), false);
});
test('empty search restores all rows and optional nested fields are safe', () => {
  assert.equal(matchesSearch(null, ''), true);
  assert.equal(matchesSearch([null, undefined, { branch: 'North Branch' }], 'north'), true);
  assert.equal(matchesSearch([null, undefined], 'north'), false);
});
