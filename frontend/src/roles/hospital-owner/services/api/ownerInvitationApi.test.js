import { it, vi, expect, describe, beforeEach } from 'vitest';

vi.mock('../../../../services/apiClient.js', () => ({ apiFetch: vi.fn() }));

import { apiFetch } from '../../../../services/apiClient.js';
import { ownerInvitationApi } from './ownerInvitationApi.js';

describe('ownerInvitationApi', () => {
  beforeEach(() => vi.clearAllMocks());

  it('lists only pending Hospital Admin invitations', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          content: [
            { id: 'admin-1', roleCode: 'HOSPITAL_ADMIN', status: 'PENDING' },
            { id: 'owner-1', roleCode: 'HOSPITAL_OWNER', status: 'PENDING' },
          ],
        },
      }),
    });

    await expect(ownerInvitationApi.list('organization-1')).resolves.toEqual([
      { id: 'admin-1', roleCode: 'HOSPITAL_ADMIN', status: 'PENDING' },
    ]);
    expect(apiFetch.mock.calls[0][0]).toContain('organizationId=organization-1');
    expect(apiFetch.mock.calls[0][0]).toContain('status=PENDING');
  });

  it('creates an admin invitation without returning its bearer link to UI state', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          id: 'admin-1',
          email: 'admin@example.test',
          roleCode: 'HOSPITAL_ADMIN',
          status: 'PENDING',
          branchId: 'main-branch-1',
          expiresAt: '2026-12-03T12:00:00Z',
          inviteUrl: 'https://hospital.example.test/accept?token=secret',
        },
      }),
    });

    await expect(ownerInvitationApi.create({
      organizationId: 'organization-1',
      email: 'admin@example.test',
      branchId: 'main-branch-1',
    })).resolves.toEqual({
      id: 'admin-1',
      email: 'admin@example.test',
      roleCode: 'HOSPITAL_ADMIN',
      status: 'PENDING',
      branchId: 'main-branch-1',
      expiresAt: '2026-12-03T12:00:00Z',
    });

    expect(apiFetch).toHaveBeenCalledWith('/api/v1/invitations', expect.objectContaining({
      method: 'POST',
      body: expect.stringContaining('"roleCode":"HOSPITAL_ADMIN"'),
    }));
  });
});
