import test from 'node:test';
import assert from 'node:assert/strict';

import { createSharedWorkflowStore } from './sharedWorkflowStore.js';
import { CLINICAL_SCHEMA_COMPATIBILITY } from './clinicalDemoIntegration.js';

test('manifest and store schema versions are independent but explicitly compatible', () => {
  assert.equal(CLINICAL_SCHEMA_COMPATIBILITY.manifestSchemaVersion, 2);
  assert.equal(CLINICAL_SCHEMA_COMPATIBILITY.storeSchemaVersion, 1);
  assert.equal(CLINICAL_SCHEMA_COMPATIBILITY.compatible, true);
  const local = new Map();
  const storage = { getItem: (key) => local.get(key) ?? null, setItem: (key, value) => local.set(key, value) };
  assert.equal(createSharedWorkflowStore(storage).read().schemaVersion, 1);
});
