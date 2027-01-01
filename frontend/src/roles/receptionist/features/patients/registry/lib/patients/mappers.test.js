import { vi, it, expect, describe } from 'vitest';

import {
  genderLabel,
  resolveGenderId,
  bloodGroupLabel,
  isValidDateOfBirth,
  calculateAgeFromDob,
  resolveBloodGroupId,
  toPatientDirectoryCounts,
  buildRegistrationPayload,
  validateRegistrationForm,
} from './mappers';

const bloodGroups = [
  ['A_POSITIVE', 'A+', 'a-pos'], ['A_NEGATIVE', 'A-', 'a-neg'],
  ['B_POSITIVE', 'B+', 'b-pos'], ['B_NEGATIVE', 'B-', 'b-neg'],
  ['AB_POSITIVE', 'AB+', 'ab-pos'], ['AB_NEGATIVE', 'AB-', 'ab-neg'],
  ['O_POSITIVE', 'O+', 'o-pos'], ['O_NEGATIVE', 'O-', 'o-neg'],
  ['UNKNOWN', 'Unknown', 'unknown'], ['NOT_PROVIDED', 'Not provided', 'not-provided'],
].map(([code, name, id]) => ({ code, name, id, status: 'ACTIVE' }));

const genders = [
  { id: 'male', code: 'MALE', name: 'Male', status: 'ACTIVE' },
  { id: 'female', code: 'FEMALE', name: 'Female', status: 'ACTIVE' },
  { id: 'nonbinary', code: 'NON_BINARY', name: 'Non-binary', status: 'ACTIVE' },
  { id: 'other', code: 'OTHER', name: 'Other', status: 'ACTIVE' },
  { id: 'unknown', code: 'UNKNOWN', name: 'Unknown', status: 'ACTIVE' },
  { id: 'prefer', code: 'PREFER_NOT_TO_SAY', name: 'Prefer not to say', status: 'ACTIVE' },
];

describe('patient registration mappings', () => {
  it('keeps all, filtered, and registration mode directory counts separate', () => {
    expect(toPatientDirectoryCounts({
      filteredTotalElements: 4,
      totalCount: 11,
      standardCount: 7,
      emergencyCount: 4,
    })).toEqual({
      total: 11,
      filtered: 4,
      STANDARD: 7,
      EMERGENCY: 4,
    });
  });

  it('keeps blood group optional and maps canonical values to nullable master IDs', () => {
    const base = { firstName: 'Asha', gender: 'Female', dob: '1990-05-20', mobile: '9876543210', country: 'India', consent: true };
    expect(buildRegistrationPayload(base, { genderMasters: genders }).bloodGroupId).toBeNull();
    expect(buildRegistrationPayload({ ...base, bloodGroup: ' ' }, { genderMasters: genders }).bloodGroupId).toBeNull();
    for (const master of bloodGroups) {
      expect(resolveBloodGroupId(bloodGroups, master.code)).toBe(master.id);
      expect(bloodGroupLabel(master.code)).toBe(master.name);
      expect(validateRegistrationForm({ ...base, bloodGroup: master.code }, { genderMasters: genders })).not.toHaveProperty('bloodGroup');
    }
  });
  it('round-trips every displayed gender to its own canonical master', () => {
    for (const [label, id] of [
      ['Male', 'male'],
      ['Female', 'female'],
      ['Non-binary', 'nonbinary'],
      ['Other', 'other'],
      ['Unknown', 'unknown'],
      ['Prefer not to say', 'prefer'],
    ]) {
      expect(resolveGenderId(genders, label)).toBe(id);
      expect(genders.find((master) => master.id === resolveGenderId(genders, label)).name).toBe(
        label
      );
    }
  });

  it('requires gender for standard registration and defaults omitted emergency gender to UNKNOWN when available', () => {
    const base = { firstName: 'Asha', dob: '1990-05-20', mobile: '9876543210', country: 'India', consent: true };
    expect(validateRegistrationForm(base, { genderMasters: genders })).toHaveProperty('gender');
    expect(() => buildRegistrationPayload(base, { genderMasters: genders })).toThrow(/gender/i);
    const emergency = buildRegistrationPayload({ firstName: 'Asha' }, { mode: 'emergency', genderMasters: genders });
    expect(emergency.genderId).toBe('unknown');
    expect(genderLabel('NON_BINARY')).toBe('Non-binary');
    expect(genderLabel('PREFER_NOT_TO_SAY')).toBe('Prefer not to say');
  });

  it('allows a mononym without inventing a last name', () => {
    const form = {
      firstName: 'Cher',
      lastName: '',
      gender: 'Non-binary',
      dob: '1990-05-20',
      mobile: '9876543210',
      country: 'India',
      consent: true,
    };
    expect(validateRegistrationForm(form, { genderMasters: genders })).not.toHaveProperty(
      'lastName'
    );
    expect(buildRegistrationPayload(form, { genderMasters: genders })).toMatchObject({
      firstName: 'Cher',
      lastName: null,
    });
  });

  it('calculates DOB boundary ages from calendar dates and rejects future DOBs', () => {
    expect(calculateAgeFromDob('2000-12-29', new Date(2026, 11, 28))).toBe(25);
    expect(calculateAgeFromDob('2000-12-28', new Date(2026, 11, 28))).toBe(26);
    expect(calculateAgeFromDob('2027-01-01', new Date(2026, 11, 28))).toBe('—');
  });

  it('uses the hospital timezone at the local date boundary', () => {
    const justAfterUtcMidnight = new Date('2026-12-29T00:30:00.000Z');
    expect(
      calculateAgeFromDob('2000-12-29', justAfterUtcMidnight, 'America/Los_Angeles')
    ).toBe(25);
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-31T20:00:00.000Z'));
    try {
      expect(isValidDateOfBirth('2027-01-01', 'Asia/Kolkata')).toBe(true);
      expect(isValidDateOfBirth('2027-01-01', 'UTC')).toBe(false);
    } finally {
      vi.useRealTimers();
    }
  });

  it('treats February 28 as a leap-day birthday in non-leap years', () => {
    expect(calculateAgeFromDob('2000-02-29', new Date('2025-02-28T12:00:00Z'), 'UTC')).toBe(25);
    expect(calculateAgeFromDob('2000-02-29', new Date('2025-02-27T12:00:00Z'), 'UTC')).toBe(24);
  });

  it('does not convert an emergency age estimate into a fabricated DOB', () => {
    expect(
      buildRegistrationPayload({ age: '40' }, { mode: 'emergency' }).dateOfBirth
    ).toBeNull();
  });
});
