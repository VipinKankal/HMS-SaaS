import test from 'node:test';
import assert from 'node:assert/strict';

import { attachForegroundReminderListeners } from './phase6ForegroundReminderListeners.js';

test('foreground listeners run on focus and visible tab only, and detach', () => {
  const win = new EventTarget();
  const doc = new EventTarget();
  doc.visibilityState = 'hidden';
  let count = 0;
  const detach = attachForegroundReminderListeners(() => { count += 1; }, win, doc);
  win.dispatchEvent(new Event('focus'));
  doc.dispatchEvent(new Event('visibilitychange'));
  assert.equal(count, 1);
  doc.visibilityState = 'visible';
  doc.dispatchEvent(new Event('visibilitychange'));
  assert.equal(count, 2);
  detach();
  win.dispatchEvent(new Event('focus'));
  assert.equal(count, 2);
});
