import { it, expect, describe } from 'vitest';

import { formatStaffDate } from './staff-management-data';

describe('formatStaffDate', () => {
  it('formats valid date-only values without timezone shifts', () => {
    expect(formatStaffDate('2026-11-21')).toBe('Nov 21, 2026');
  });

  it('returns a visible fallback for malformed API date values', () => {
    expect(formatStaffDate('not-a-date')).toBe('Invalid date');
    expect(formatStaffDate('2026-02-31')).toBe('Invalid date');
  });
});
