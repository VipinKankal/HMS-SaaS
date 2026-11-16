import test from 'node:test';
import assert from 'node:assert/strict';

import { demoUuid } from './demo-uuid.js';

test('uses randomUUID when the browser provides it', () => {
  assert.equal(demoUuid({ randomUUID: () => 'native-id' }), 'native-id');
});

test('creates a standards-compliant v4 UUID from secure random bytes', () => {
  const value = demoUuid({ getRandomValues: (bytes) => bytes.fill(0) });
  assert.match(value, /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
});

test('fails clearly without a secure browser crypto API', () => {
  assert.throws(() => demoUuid({}), /Secure browser cryptography is unavailable/);
});
