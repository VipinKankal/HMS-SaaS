import test from 'node:test';
import assert from 'node:assert/strict';
import { INITIAL_HOSPITALS, PLANS, getAlerts, getBase, getCapacity, getUsed, getPercent, getDaysLeft } from '../src/data/demoData.js';

test('demo hospitals include FLOW-01 and FLOW-02', () => {
  assert.ok(INITIAL_HOSPITALS.some((h) => h.flow === 'FLOW-01'));
  assert.ok(INITIAL_HOSPITALS.some((h) => h.flow === 'FLOW-02'));
});
test('FLOW-01 has one Main Branch', () => {
  for (const h of INITIAL_HOSPITALS.filter((x) => x.flow === 'FLOW-01')) {
    assert.equal(h.branches.length, 1);
    assert.equal(h.branches[0].name, 'Main Branch');
  }
});
test('FLOW-02 branches have separate plan entitlements', () => {
  const h = INITIAL_HOSPITALS.find((x) => x.flow === 'FLOW-02');
  assert.ok(h.branches.length >= 3);
  assert.equal(getCapacity(h), h.branches.reduce((sum, b) => sum + getBase(b) + b.addon, 0));
});
test('storage usage and capacity are calculated from branches', () => {
  const h = INITIAL_HOSPITALS[0];
  assert.equal(getUsed(h), 410);
  assert.equal(getCapacity(h), 500);
  assert.equal(getPercent(getUsed(h), getCapacity(h)), 82);
});
test('plan storage entitlements match approved preview', () => {
  assert.deepEqual(PLANS.map((p) => p.gb), [100, 500, 1000]);
});
test('demo expiry reference date is deterministic', () => {
  assert.equal(getDaysLeft('2026-10-18'), 0);
  assert.equal(getDaysLeft('2026-10-19'), 1);
});
test('alerts include full storage and expiring subscriptions', () => {
  const alerts = getAlerts(INITIAL_HOSPITALS);
  assert.ok(alerts.some((a) => a.type === 'Storage' && a.title === 'Storage full'));
  assert.ok(alerts.some((a) => a.type === 'Subscription' && a.title === 'Subscription expires today'));
});
test('storage thresholds filter warning conditions', () => {
  const low = getAlerts(INITIAL_HOSPITALS, 75);
  const high = getAlerts(INITIAL_HOSPITALS, 90);
  assert.ok(low.filter((a) => a.type === 'Storage').length >= high.filter((a) => a.type === 'Storage').length);
});
