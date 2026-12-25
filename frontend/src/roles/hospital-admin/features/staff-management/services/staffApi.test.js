import { it, vi, expect, describe, beforeEach } from 'vitest';

import { apiFetch } from '../../../../../services/apiClient';
import {
  createStaff,
  updateStaff,
  getStaffProfile,
  resendStaffInvitation,
  sendStaffPasswordReset,
  buildStaffOnboardPayload,
  changeStaffEmploymentStatus,
} from './staffApi';

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));

const draft = {
  role: 'Radiology staff',
  firstName: '  Ava ',
  middleName: '',
  lastName: ' Stone ',
  email: ' AVA.STONE@EXAMPLE.COM ',
  mobile: '+1 (202) 555-0112',
  gender: 'Non-binary',
  dateOfBirth: '1990-04-20',
  residentialAddress: '10 Main Street, Northfield, CA, 94016, United States',
  employmentType: 'Full-time',
  joiningDate: '2020-06-15',
  professionalQualification: 'BSc Radiologic Technology',
  specialization: 'Imaging',
  registrationNumber: 'RAD-12345',
  registrationAuthority: 'Medical Board',
  registrationJurisdiction: 'North District',
  designation: 'Technologist',
  modalityExpertise: 'CT',
};

describe('staff API adapter', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('adds the India country code to a 10-digit staff mobile number', () => {
    const payload = buildStaffOnboardPayload(
      { ...draft, mobile: '98765 43210' },
      false,
      'request-key',
    );

    expect(payload.phone).toBe('+919876543210');
  });

  it('maps onboarding fields to the backend enum and request contract', () => {
    const payload = buildStaffOnboardPayload(
      { ...draft, departmentId: 'department-1' },
      true,
      'request-key',
    );

    expect(payload).toMatchObject({
      firstName: 'Ava',
      middleName: null,
      lastName: 'Stone',
      email: 'ava.stone@example.com',
      phone: '+12025550112',
      roleCode: 'RADIOLOGY_STAFF',
      departmentId: 'department-1',
      sendInvitation: true,
      requestKey: 'request-key',
      professionalDetails: {
        gender: 'OTHER',
        employmentType: 'FULL_TIME',
        qualification: 'BSc Radiologic Technology',
        medicalCouncil: 'Medical Board',
      },
    });
  });

  it('maps doctor professional extras into the onboarding request', () => {
    const payload = buildStaffOnboardPayload(
      {
        ...draft,
        role: 'Doctor',
        doctorLevel: 'Consultant',
        experienceYears: '12.5',
        consultationModes: 'In-person, Online',
      },
      false,
      'doctor-request'
    );

    expect(payload).toMatchObject({
      doctorLevel: 'Consultant',
      professionalDetails: {
        experienceYears: 12.5,
        consultationModes: 'In-person, Online',
      },
    });
  });

  it('sends staff onboarding to the real API endpoint', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => ({ success: true, data: { id: 'staff-id' } }),
    });

    await createStaff(draft, false, 'request-key');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/staff/onboarding',
      expect.objectContaining({ method: 'POST' })
    );
    expect(JSON.parse(apiFetch.mock.calls[0][1].body).sendInvitation).toBe(false);
  });

  it('saves all editable profile details through the profile endpoint', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: {} }),
    });

    await updateStaff('staff-id', draft);

    expect(apiFetch.mock.calls[0][0]).toBe('/api/v1/staff/staff-id/profile');
    expect(JSON.parse(apiFetch.mock.calls[0][1].body).professionalDetails).toMatchObject({
      gender: 'OTHER',
      employmentType: 'FULL_TIME',
      residentialAddress: '10 Main Street, Northfield, CA, 94016, United States',
    });
  });

  it('updates doctor-level, experience, consultation modes, and full address', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: {} }),
    });

    await updateStaff('doctor-id', {
      ...draft,
      role: 'Doctor',
      doctorLevel: 'Consultant',
      experienceYears: '12.5',
      consultationModes: 'In-person, Online',
      residentialAddress: '12 MG Road, Pune, Maharashtra, 411001, India',
    });

    const request = JSON.parse(apiFetch.mock.calls[0][1].body);
    expect(request.professionalDetails).toMatchObject({
      doctorLevel: 'Consultant',
      experienceYears: 12.5,
      consultationModes: 'In-person, Online',
      residentialAddress: '12 MG Road, Pune, Maharashtra, 411001, India',
    });
  });

  it('normalizes backend gender and employment enums for profile editing', async () => {
    apiFetch
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({
          success: true,
          data: {
            id: 'staff-id',
            employeeCode: 'STF-001',
            firstName: 'Ava',
            lastName: 'Stone',
            email: 'ava@example.com',
            phone: '+12025550112',
            employmentStatus: 'ACTIVE',
            doctorLevel: 'Consultant',
            roles: [{ code: 'DOCTOR' }],
          },
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({
          success: true,
          data: {
            details: {
              gender: 'UNDISCLOSED',
              employmentType: 'VISITING',
              doctorLevel: 'Consultant II',
              experienceYears: 12.5,
              consultationModes: 'In-person, Online',
            },
            credentialStatus: 'VERIFIED',
          },
        }),
      });

    const profile = await getStaffProfile('staff-id');

    expect(profile.gender).toBe('Prefer not to say');
    expect(profile.employmentType).toBe('Visiting');
    expect(profile.doctorLevel).toBe('Consultant II');
    expect(profile.experienceYears).toBe(12.5);
    expect(profile.consultationModes).toBe('In-person, Online');
  });

  it('includes required profile identity fields when changing employment status', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: {} }),
    });

    await changeStaffEmploymentStatus(
      'staff-id',
      'INACTIVE',
      'Leaving the organization',
      {
        firstName: 'Ava',
        middleName: '',
        lastName: 'Stone',
        email: 'ava@example.com',
        mobile: '+1 202 555 0112',
      }
    );

    const request = apiFetch.mock.calls[0][1];
    expect(apiFetch.mock.calls[0][0]).toBe('/api/v1/staff/staff-id/profile');
    expect(JSON.parse(request.body)).toMatchObject({
      firstName: 'Ava',
      middleName: null,
      lastName: 'Stone',
      email: 'ava@example.com',
      phone: '+12025550112',
      employmentStatus: 'INACTIVE',
      reason: 'Leaving the organization',
    });
  });

  it('rejects unsuccessful API envelopes and preserves the domain error for invitation resend', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({
        success: false,
        error: { code: 'INVITATION_NOT_FOUND', message: 'No pending invitation exists.' },
      }),
    });
    await expect(resendStaffInvitation('staff-id')).rejects.toMatchObject({
      message: 'No pending invitation exists.',
      code: 'INVITATION_NOT_FOUND',
      status: 200,
    });
  });

  it('posts activation resends to the invitation-specific endpoint', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: {} }),
    });

    await resendStaffInvitation('staff-id');

    expect(apiFetch).toHaveBeenCalledWith('/api/v1/staff/staff-id/access/resend-invitation', {
      method: 'POST',
    });
  });

  it('posts password reset requests to the password-reset endpoint', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: null }),
    });

    await sendStaffPasswordReset('staff-id');

    expect(apiFetch).toHaveBeenCalledWith('/api/v1/staff/staff-id/access/password-reset', {
      method: 'POST',
    });
  });

  it('rejects non-2xx invitation responses even when the response envelope says success', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      status: 404,
      json: async () => ({
        success: true,
        error: { code: 'INVITATION_NOT_FOUND', message: 'Invitation not found.' },
      }),
    });

    await expect(resendStaffInvitation('staff-id')).rejects.toMatchObject({
      message: 'Invitation not found.',
      code: 'INVITATION_NOT_FOUND',
      status: 404,
    });
  });
});
