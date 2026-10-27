import { describe, expect, it } from 'vitest';
import { ageFromDateOfBirth } from '../shared/age';

describe('ageFromDateOfBirth', () => {
  const today = new Date(2026, 2, 10);

  it('uses calendar dates and handles leap-day birthdays', () => {
    expect(ageFromDateOfBirth('1998-06-15', today)).toBe('27 years');
    expect(ageFromDateOfBirth('2024-02-29', today)).toBe('2 years');
    expect(ageFromDateOfBirth('2024-02-29', new Date(2025, 1, 28))).toBe('1 year');
    expect(ageFromDateOfBirth('2026-03-10', today)).toBe('0 days');
  });

  it('clears invalid and future values', () => {
    expect(ageFromDateOfBirth('', today)).toBe('');
    expect(ageFromDateOfBirth('2026-03-11', today)).toBe('');
  });
});
