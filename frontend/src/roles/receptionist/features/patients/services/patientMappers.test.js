import { it, expect, describe } from 'vitest';

import {
  initialsOf,
  toUiPatient,
  splitFullName,
  normalizeMobile,
  formatLastVisit,
  formatPatientVisit,
  calculateAgeFromDob,
  buildRegistrationPayload,
  validateRegistrationForm,
  isRecentlyCreatedPatient,
  estimateDateOfBirthFromAge,
  toUiPatientFromRegistration,
} from './patientMappers';

const genders = [
  { id: 'gender-male', code: 'MALE', name: 'Male', status: 'ACTIVE' },
  { id: 'gender-female', code: 'FEMALE', name: 'Female', status: 'ACTIVE' },
  { id: 'gender-other', code: 'OTHER', name: 'Other', status: 'ACTIVE' },
  { id: 'gender-unknown', code: 'UNKNOWN', name: 'Unknown', status: 'ACTIVE' },
  { id: 'gender-undisclosed', code: 'PREFER_NOT_TO_SAY', name: 'Prefer not to say', status: 'ACTIVE' },
  { id: 'gender-nonbinary', code: 'NON_BINARY', name: 'Non-binary', status: 'ACTIVE' },
];

const normalForm = {
  fullName: 'Asha Verma',
  firstName: 'Asha',
  lastName: 'Verma',
  gender: 'Female',
  dob: '1990-04-12',
  mobile: '+91 98765 43210',
  alternateMobile: '011-2345678',
  email: 'asha@example.com',
  address1: '12 MG Road',
  address2: 'Flat 4',
  city: 'Pune',
  state: 'Maharashtra',
  pin: '411001',
  country: 'India',
  idType: 'Aadhaar Card',
  idNumber: '1234 5678 9012',
  emergencyName: 'Ravi Verma',
  emergencyNumber: '9876543211',
  relationship: 'Spouse',
  consent: 'on',
};

describe('patientMappers', () => {
  it('formats visit timestamps in the hospital timezone and falls back safely', () => {
    expect(formatLastVisit('2026-12-18T20:00:00Z', 'Asia/Kolkata')).toMatchObject({
      date: '19 Dec 2026',
    });
    expect(formatPatientVisit('2026-12-18T20:00:00Z', 'Asia/Kolkata')).toMatchObject({
      date: '19 Dec 2026',
    });
    expect(formatPatientVisit('2026-12-18T20:00:00Z', 'Asia/Kolkata').title).toMatch(/19 Dec 2026/);
    expect(formatPatientVisit(null, 'Asia/Kolkata')).toEqual({ date: '\u2014', title: undefined });
    expect(formatPatientVisit('not-a-date', 'Asia/Kolkata')).toEqual({ date: '\u2014', title: undefined });
  });

  it('detects recent patients by created id or a valid ISO timestamp within 30 minutes', () => {
    const now = Date.parse('2026-12-28T10:00:00.000Z');
    expect(isRecentlyCreatedPatient({ id: 'new-id' }, new Set(['new-id']), now)).toBe(true);
    expect(isRecentlyCreatedPatient({ id: 'recent', createdAt: '2026-12-28T09:45:00.000Z' }, [], now)).toBe(true);
    expect(isRecentlyCreatedPatient({ id: 'old', createdAt: '2026-12-28T09:00:00.000Z' }, [], now)).toBe(false);
    expect(isRecentlyCreatedPatient({ id: 'invalid', createdAt: 'not-a-date' }, [], now)).toBe(false);
  });

  it('maps canonical non-binary and prefer-not-to-say values to readable labels', () => {
    for (const [gender, id] of [['Non-binary', 'gender-nonbinary'], ['Prefer not to say', 'gender-undisclosed']]) {
      const payload = buildRegistrationPayload({ ...normalForm, gender }, { genderMasters: genders });
      expect(payload.genderId).toBe(id);
      expect(toUiPatient({ id: 'p1', firstName: 'Asha', genderId: id }, { genderMasters: genders }).gender).toBe(gender);
    }
  });
  it('splits a full name into first and last name', () => {
    expect(splitFullName('  Asha   Kumari Verma ')).toEqual({
      firstName: 'Asha',
      lastName: 'Kumari Verma',
    });
  });

  it('normalizes Indian mobile numbers', () => {
    expect(normalizeMobile('+91 98765 43210')).toBe('9876543210');
    expect(normalizeMobile('9876543210')).toBe('9876543210');
    expect(normalizeMobile('12345')).toBe('');
    expect(normalizeMobile('+91 (98765) 43210', 'India')).toBe('9876543210');
    expect(normalizeMobile('07700 900100', 'United Kingdom')).toBe('');
    expect(normalizeMobile('letters 9876543210')).toBe('');
  });

  it('builds initials and estimates date of birth from age', () => {
    expect(initialsOf('Asha Verma')).toBe('AV');
    const year = new Date().getFullYear() - 30;
    expect(estimateDateOfBirthFromAge(30).startsWith(String(year))).toBe(true);
    expect(calculateAgeFromDob('1990-04-12', new Date(2026, 10, 25))).toBe(36);
    expect(calculateAgeFromDob('2027-01-01', new Date(2026, 11, 31))).toBe('—');
  });

  it('uses the same February 28 leap-day anniversary as the backend', () => {
    expect(calculateAgeFromDob('2000-02-29', new Date('2025-02-28T12:00:00Z'), 'UTC')).toBe(25);
    expect(calculateAgeFromDob('2000-02-29', new Date('2025-02-27T12:00:00Z'), 'UTC')).toBe(24);
  });

  it('maps registration details to patient and related-record payloads', () => {
    const payload = buildRegistrationPayload(normalForm, { genderMasters: genders });
    expect(payload).toMatchObject({
      firstName: 'Asha',
      lastName: 'Verma',
      dateOfBirth: '1990-04-12',
      genderId: 'gender-female',
      consents: [{ consentType: 'PATIENT_REGISTRATION', consentVersion: '1' }],
    });
    expect(payload.contacts).toEqual(
      expect.arrayContaining([
        expect.objectContaining({ contactType: 'MOBILE', contactValue: '9876543210' }),
        expect.objectContaining({ contactType: 'ALTERNATE_MOBILE', contactValue: '0112345678' }),
        expect.objectContaining({ contactType: 'ADDRESS', contactValue: '12 MG Road, Flat 4, Pune, Maharashtra, PIN 411001, India' }),
        expect.objectContaining({ contactType: 'EMERGENCY_CONTACT_NAME', contactValue: 'Ravi Verma' }),
      ])
    );
    expect(payload.identifiers).toEqual([
      expect.objectContaining({
        identifierType: 'Aadhaar Card',
        identifierValue: '1234 5678 9012',
      }),
    ]);
  });

  it('maps the split name fields used by the registration form', () => {
    const payload = buildRegistrationPayload(
      {
        firstName: 'Billing',
        middleName: 'Demo',
        lastName: 'Patient',
        gender: 'Female',
        dob: '1995-05-10',
        mobile: '9876543201',
        country: 'India',
        consent: 'on',
      },
      { genderMasters: genders }
    );

    expect(payload).toMatchObject({
      firstName: 'Billing',
      middleName: 'Demo',
      lastName: 'Patient',
    });
  });

  it('falls back to an unknown emergency identity with a sequential UHID response', () => {
    const payload = buildRegistrationPayload(
      { age: '45', attendantMobile: '9876543210', attendantName: 'Attendant' },
      { mode: 'emergency', genderMasters: genders }
    );
    expect(payload.firstName).toBe('Unknown');
    expect(payload.middleName).toBe('Emergency');
    expect(payload.lastName).toBe('Patient');
    expect(payload.genderId).toBe('gender-unknown');
    expect(payload.contacts).toEqual([
      expect.objectContaining({ contactType: 'EMERGENCY_CONTACT_NAME', contactValue: 'Attendant' }),
      expect.objectContaining({ contactType: 'EMERGENCY_CONTACT_PHONE', contactValue: '9876543210' }),
    ]);
    expect(payload.dateOfBirth).toBeTruthy();
  });

  it('allows emergency registration without gender master data', () => {
    const payload = buildRegistrationPayload(
      {
        firstName: 'Demo',
        lastName: 'PatientOne',
        consentStatus: 'Not applicable',
      },
      { mode: 'emergency', genderMasters: [] }
    );

    expect(payload).toMatchObject({
      firstName: 'Demo',
      lastName: 'PatientOne',
      genderId: null,
      registrationMode: 'EMERGENCY',
      consents: [],
    });
    expect(payload.contacts).toContainEqual(
      expect.objectContaining({
        contactType: 'CONSENT_STATUS',
        contactValue: 'Not applicable',
      })
    );
  });

  it('rejects registrations without gender master data or a valid mobile number', () => {
    expect(() => buildRegistrationPayload(normalForm, { genderMasters: [] })).toThrow(/gender/);
    expect(() =>
      buildRegistrationPayload({ ...normalForm, mobile: '123' }, { genderMasters: genders })
    ).toThrow(/mobile number/);
  });

  it('validates names, DOB, country formats and optional identity proof as form fields', () => {
    const errors = validateRegistrationForm(
      {
        ...normalForm,
        firstName: 'Asha2',
        dob: `${new Date().getFullYear() + 1}-01-01`,
        mobile: '12345',
        pin: 'SW1A',
        idNumber: '',
      },
      { genderMasters: genders }
    );

    expect(errors).toMatchObject({
      firstName: expect.stringContaining('letters'),
      dob: expect.stringContaining('future'),
      mobile: expect.stringContaining('mobile'),
      pin: expect.stringContaining('postal'),
      idNumber: expect.stringContaining('both empty'),
    });
  });

  it('maps directory rows to the patient table shape', () => {
    expect(
      toUiPatient({
        id: 'row-1',
        uhid: 'UH-0001',
        firstName: 'Asha',
        middleName: '',
        lastName: 'Verma',
        phone: '9876543210',
        dateOfBirth: '2000-01-01',
        genderId: 'gender-female',
        status: 'ACTIVE',
      }, { genderMasters: [{ id: 'gender-female', name: 'Female' }] })
    ).toMatchObject({
      id: 'UH-0001',
      backendId: 'row-1',
      name: 'Asha Verma',
      initials: 'AV',
      mobile: '—',
      gender: 'Female',
      provider: '',
      status: 'Active',
    });
  });

  it('maps a registration response to a workspace patient', () => {
    expect(
      toUiPatientFromRegistration(
        { id: 'patient-1', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-0001', createdAt: '2026-11-24T10:15:00' },
        'emergency'
      )
    ).toMatchObject({
      id: 'UH-0001',
      backendId: 'patient-1',
      name: 'Asha Verma',
      initials: 'AV',
      visit: 'Emergency registration',
      status: 'Arrived',
    });
  });
});
