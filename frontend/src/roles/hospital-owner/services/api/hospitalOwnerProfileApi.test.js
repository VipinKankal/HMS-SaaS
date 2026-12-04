import { beforeEach, describe, expect, it, vi } from 'vitest';

const apiFetch = vi.fn();

vi.mock('../../../../services/apiClient', () => ({
  apiFetch: (...args) => apiFetch(...args),
}));

import { updateHospitalOwnerProfile } from './hospitalOwnerProfileApi';

describe('Hospital Owner profile API', () => {
  beforeEach(() => {
    apiFetch.mockReset();
  });

  it('persists owner personal, contact and preference fields through the owner API', async () => {
    apiFetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true, data: {} }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          success: true,
          data: {
            accountId: 'owner-1',
            email: 'owner@example.com',
            fullName: 'Owner User',
            gender: 'MALE',
            dateOfBirth: '1990-01-01',
            profilePhotoAvailable: false,
          },
        }),
      });

    await updateHospitalOwnerProfile({
      fullName: 'Owner User',
      email: 'owner@example.com',
      mobile: '9876543210',
      gender: 'Male',
      dateOfBirth: '1990-01-01',
      alternateMobile: '9876543211',
      residentialAddress: 'Main Road',
      emergencyContact: 'Emergency contact',
      preferredLanguage: 'English',
      timeZone: 'Asia/Kolkata',
      dateFormat: 'DD/MM/YYYY',
    });

    const [, options] = apiFetch.mock.calls[0];
    expect(options.method).toBe('PUT');
    expect(JSON.parse(options.body)).toEqual(expect.objectContaining({
      firstName: 'Owner',
      lastName: 'User',
      email: 'owner@example.com',
      phone: '9876543210',
      gender: 'MALE',
      preferredLanguage: 'English',
    }));
  });

  it('throws on owner profile API errors', async () => {
    apiFetch.mockResolvedValueOnce({
      ok: false,
      status: 403,
      json: async () => ({ success: false, message: 'Cross-tenant update rejected' }),
    });

    await expect(updateHospitalOwnerProfile({
      fullName: 'Owner User',
      email: 'owner@example.com',
      mobile: '9876543210',
    })).rejects.toThrow('Cross-tenant update rejected');
  });
});
