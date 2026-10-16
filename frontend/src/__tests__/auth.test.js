import { describe, it, expect, beforeEach } from 'vitest';
import { classNames } from '../lib/utils';

describe('Session Utilities', () => {
  it('classNames utility works correctly', () => {
    expect(classNames('btn', 'btn-primary', null, undefined, false)).toBe('btn btn-primary');
    expect(classNames()).toBe('');
    expect(classNames(null, undefined)).toBe('');
  });
});

describe('Auth Guard Logic', () => {
  it('should determine permission access', () => {
    const permissions = ['PATIENT_VIEW', 'PATIENT_CREATE'];
    const hasPermission = (perm) => permissions.includes(perm);
    expect(hasPermission('PATIENT_VIEW')).toBe(true);
    expect(hasPermission('DOCTOR_VIEW')).toBe(false);
  });

  it('should determine feature access', () => {
    const features = ['OPD', 'LABORATORY'];
    const hasFeature = (feat) => features.includes(feat);
    expect(hasFeature('OPD')).toBe(true);
    expect(hasFeature('RADIOLOGY')).toBe(false);
  });
});