import { it, expect, describe } from 'vitest';

import {
  validateHospitalStep,
  getHospitalErrorStep,
  getHospitalFieldErrors,
  buildOrganizationUpdatePayload,
  buildHospitalRegistrationPayload,
  getHospitalRegistrationErrorMessage,
} from './CreateHospitalPage';

const formValues = {
  hospitalName: 'Aarogya Hospital',
  hospitalType: 'GENERAL',
  establishedYear: '2015',
  officialEmail: 'owner@aarogya.example',
  contactNumber: '+911234567890',
  address: 'Main Road',
  city: 'Jaipur',
  state: 'Rajasthan',
  pinCode: '302001',
  country: 'India',
  ownerName: 'Owner',
  ownerEmail: 'owner@aarogya.example',
};

describe('hospital payload contracts', () => {
  it('keeps registration fields for the dedicated registration endpoint', () => {
    expect(buildHospitalRegistrationPayload(formValues)).toMatchObject({
      hospitalName: 'Aarogya Hospital',
      hospitalType: 'GENERAL',
      establishedYear: 2015,
      officialEmail: 'owner@aarogya.example',
      contactNumber: '+911234567890',
    });
  });

  it('maps edit fields to OrganizationRequest without losing organization state', () => {
    expect(buildOrganizationUpdatePayload(formValues, {
      timezone: 'Asia/Kolkata',
      currencyCode: 'INR',
      status: 'ACTIVE',
    })).toEqual({
      name: 'Aarogya Hospital',
      email: 'owner@aarogya.example',
      phone: '+911234567890',
      addressLine1: 'Main Road',
      city: 'Jaipur',
      state: 'Rajasthan',
      country: 'India',
      postalCode: '302001',
      timezone: 'Asia/Kolkata',
      currencyCode: 'INR',
      status: 'ACTIVE',
    });
  });

  it('shows the backend error envelope message for registration conflicts', () => {
    expect(getHospitalRegistrationErrorMessage({
      error: {
        code: 'HOSPITAL_EMAIL_ALREADY_EXISTS',
        message: 'A hospital with this official email already exists',
      },
    })).toBe('Email already registered.');
  });

  it('gives a friendly validation message while preserving backend field details', () => {
    expect(getHospitalRegistrationErrorMessage({
      error: {
        code: 'VALIDATION_ERROR',
        message: 'Request validation failed',
        details: ['officialEmail: must be a well-formed email address'],
      },
    })).toBe('Please fix the highlighted fields.');
  });

  it('maps backend validation details to the matching form fields and step', () => {
    const details = [
      'officialEmail: must be a well-formed email address',
      'ownerName: must not be blank',
    ];
    expect(getHospitalFieldErrors(details)).toEqual({
      officialEmail: 'must be a well-formed email address',
      ownerName: 'must not be blank',
    });
    expect(getHospitalErrorStep(details)).toBe(1);
  });

  it('keeps the wizard on the current step until required fields are valid', () => {
    expect(validateHospitalStep(formValues, 0)).toEqual([]);
    expect(validateHospitalStep({ ...formValues, establishedYear: '20ab' }, 0)).toContain(
      'establishedYear: Enter a valid 4-digit year.'
    );
    expect(validateHospitalStep({ ...formValues, officialEmail: '' }, 1)).toContain(
      'officialEmail: Official email is required.'
    );
    expect(validateHospitalStep({ ...formValues, ownerEmail: 'invalid' }, 2)).toContain(
      'ownerEmail: Enter a valid email address.'
    );
  });
});
