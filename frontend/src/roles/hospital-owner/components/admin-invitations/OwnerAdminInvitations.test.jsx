import userEvent from '@testing-library/user-event';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor } from '@testing-library/react';

const invitationApi = vi.hoisted(() => ({
  list: vi.fn(),
  create: vi.fn(),
}));

vi.mock('../../services/api/ownerInvitationApi', () => ({
  ownerInvitationApi: invitationApi,
}));

import OwnerAdminInvitations from './OwnerAdminInvitations';

describe('OwnerAdminInvitations', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    invitationApi.list.mockResolvedValue([
      {
        id: 'admin-invitation-1',
        email: 'admin@example.test',
        roleCode: 'HOSPITAL_ADMIN',
        status: 'PENDING',
        expiresAt: '2026-12-03T12:00:00Z',
      },
    ]);
    invitationApi.create.mockResolvedValue({ id: 'admin-invitation-2' });
  });

  afterEach(cleanup);

  it('shows pending admin invitations and sends to the fixed main branch', async () => {
    const user = userEvent.setup();
    render(
      <OwnerAdminInvitations
        organizationId="organization-1"
        branch={{ id: 'main-branch-1', name: 'Gajanan Hospital' }}
      />
    );

    expect(await screen.findByText('admin@example.test')).toBeTruthy();
    expect(screen.getByText('Gajanan Hospital')).toBeTruthy();

    await user.type(screen.getByRole('textbox', { name: 'Admin email' }), 'new-admin@gmail.co');
    await user.click(screen.getByRole('button', { name: 'Send invitation' }));

    await waitFor(() => expect(invitationApi.create).toHaveBeenCalledWith({
      organizationId: 'organization-1',
      email: 'new-admin@gmail.co',
      branchId: 'main-branch-1',
    }));
    expect((await screen.findByRole('status')).textContent).toContain(
      'Hospital Admin invitation queued for new-admin@gmail.co.'
    );
  });
});
