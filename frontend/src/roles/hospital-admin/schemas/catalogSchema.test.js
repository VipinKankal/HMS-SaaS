import test from 'node:test';
import assert from 'node:assert/strict';

import { catalogPayload } from './catalogSchema.js';

test('catalog payload leaves generated service code and assigned branch to the backend', () => {
  const lab = catalogPayload('laboratory', {
    name: 'CBC', code: 'CUSTOM', branch: 'another-branch', status: 'ACTIVE',
  });
  assert.equal(lab.name, 'CBC');
  assert.equal(lab.code, undefined);
  assert.equal(lab.branch, undefined);

  const ward = catalogPayload('wards', {
    name: 'General Ward', code: 'CUSTOM', wardType: 'GENERAL',
    status: 'ACTIVE', branch: 'another-branch',
  });
  assert.equal(ward.code, undefined);
  assert.equal(ward.branch, undefined);
});

test('catalog payload requires and resolves an Other custom value', () => {
  assert.throws(
    () => catalogPayload('wards', {
      name: 'Isolation Ward', wardType: 'OTHER', status: 'ACTIVE', wardTypeCustom: '',
    }),
    /custom value/
  );

  const ward = catalogPayload('wards', {
    name: 'Isolation Ward', wardType: 'OTHER', wardTypeCustom: 'Burn Care', status: 'ACTIVE',
  });
  assert.equal(ward.wardType, 'Burn Care');
  assert.equal(ward.wardTypeCustom, undefined);
});
