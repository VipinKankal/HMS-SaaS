import { test } from 'node:test';
import assert from 'node:assert/strict';

import { seedDemo, demoRoles } from './seedDemo.js';

test('staff seed assigns only an available approved role to every staff member', () => {
  const allowedRoles = new Set(demoRoles.map((role) => role.code));
  const state = seedDemo();

  assert.ok(allowedRoles.size > 0);
  assert.equal(state.staff.length, 10);
  assert.ok(state.staff.every((staff) => staff.roleCodes.length === 1 && allowedRoles.has(staff.roleCodes[0])));
});
