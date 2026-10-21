import { describe, it, expect } from 'vitest';
import { patientRegistrationSchema } from '../shared/validation/patient';
import { formatDate, formatDateTime, displayName, classNames } from '../shared/utils/utils';

describe('Patient Registration Validation', () => {
  it('should accept valid patient data', () => {
    const validData = {
      firstName: 'John',
      lastName: 'Doe',
      dateOfBirth: '1990-01-01',
      gender: 'MALE',
      mobile: '1234567890',
      consentGiven: true,
    };
    const result = patientRegistrationSchema.safeParse(validData);
    expect(result.success).toBe(true);
  });

  it('should reject missing required fields', () => {
    const invalidData = {
      firstName: '',
      lastName: 'Doe',
    };
    const result = patientRegistrationSchema.safeParse(invalidData);
    expect(result.success).toBe(false);
    if (!result.success) {
      expect(result.error.errors.some((e) => e.path.includes('firstName'))).toBe(true);
    }
  });

  it('should reject invalid email', () => {
    const invalidData = {
      firstName: 'John',
      lastName: 'Doe',
      gender: 'MALE',
      mobile: '1234567890',
      email: 'invalid-email',
      consentGiven: true,
    };
    const result = patientRegistrationSchema.safeParse(invalidData);
    expect(result.success).toBe(false);
  });

  it('should require consent', () => {
    const invalidData = {
      firstName: 'John',
      lastName: 'Doe',
      gender: 'MALE',
      mobile: '1234567890',
      consentGiven: false,
    };
    const result = patientRegistrationSchema.safeParse(invalidData);
    expect(result.success).toBe(false);
  });
});

describe('Utility Functions', () => {
  it('formatDate should return formatted date', () => {
    const result = formatDate('2024-01-15');
    expect(result).toContain('2024');
  });

  it('formatDateTime should return formatted datetime', () => {
    const result = formatDateTime('2024-01-15T10:30:00Z');
    expect(result).toContain('2024');
  });

  it('displayName should combine name parts', () => {
    const person = { firstName: 'John', middleName: 'Middle', lastName: 'Doe' };
    expect(displayName(person)).toBe('John Middle Doe');
  });

  it('displayName should handle missing parts', () => {
    const person = { firstName: 'John', lastName: 'Doe' };
    expect(displayName(person)).toBe('John Doe');
  });

  it('classNames should combine classes', () => {
    expect(classNames('a', 'b', false, 'c')).toBe('a b c');
    expect(classNames('')).toBe('');
  });
});