import { describe, expect, it } from 'vitest';
import { validatePassword, validateStaff } from './staffValidation';

describe('staff validation', () => {
  it('requires common onboarding fields and validates contact formats', () => {
    const errors = validateStaff({ firstName: '', lastName: '', email: 'bad', phone: '123', roleCode: '' });
    expect(errors.firstName).toBeTruthy();
    expect(errors.email).toBe('Enter a valid email address.');
    expect(errors.phone).toContain('international');
  });

  it('accepts an international phone number and valid email', () => {
    const errors = validateStaff({ firstName: 'A', lastName: 'B', email: 'a@b.test', phone: '+919876543210', roleCode: 'DOCTOR', qualification: 'MBBS', designation: 'Doctor' });
    expect(errors).toEqual({});
  });

  it('enforces password length and confirmation', () => {
    expect(validatePassword({ password: 'short', confirmPassword: 'short' }).password).toBeTruthy();
    expect(validatePassword({ password: 'Strong-pass-123', confirmPassword: 'different' }).confirmPassword).toBeTruthy();
    expect(validatePassword({ password: 'Strong-pass-123', confirmPassword: 'Strong-pass-123' })).toEqual({});
  });
});
