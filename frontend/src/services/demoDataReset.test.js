import test from 'node:test';
import assert from 'node:assert/strict';

import { isDemoDataReset, resetAllDemoData, DEMO_RESET_MARKER } from './demoDataReset.js';

function storage(entries = {}) {
  const data = new Map(Object.entries(entries));
  return {
    get length() { return data.size; },
    key(index) { return [...data.keys()][index] ?? null; },
    getItem(key) { return data.get(key) ?? null; },
    setItem(key, value) { data.set(key, String(value)); },
    removeItem(key) { data.delete(key); },
  };
}

test('central reset removes verified demo records, preserves unrelated storage, and is repeatable', () => {
  const local = storage({
    'hms-super-admin-hospital-onboarding:v1': 'demo',
    'hms-owner-workspace:v1:ORG-1': 'demo',
    'hms-owner-workspace:v2:ORG-1': 'keep',
    auth: 'keep',
  });
  const session = storage({ 'hms-onboarding-admin-session:v1': 'demo', auth: 'keep' });

  const first = resetAllDemoData({ localStorage: local, sessionStorage: session });
  const second = resetAllDemoData({ localStorage: local, sessionStorage: session });

  assert.deepEqual(first.local.sort(), ['hms-owner-workspace:v1:ORG-1', 'hms-super-admin-hospital-onboarding:v1']);
  assert.deepEqual(second, { local: [], session: [] });
  assert.equal(local.getItem('auth'), 'keep');
  assert.equal(session.getItem('auth'), 'keep');
  assert.equal(local.getItem(DEMO_RESET_MARKER), 'true');
  assert.equal(isDemoDataReset(local), true);
});
