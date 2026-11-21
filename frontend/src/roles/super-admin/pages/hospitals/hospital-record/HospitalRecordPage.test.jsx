import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, waitFor, cleanup, fireEvent } from '@testing-library/react';

import { HospitalRecordPage } from './HospitalRecordPage';
import { apiFetch } from '../../../../../services/apiClient';

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../../../../../layouts/dashboard', () => ({ DashboardContent: ({ children }) => <main>{children}</main> }));

const pendingInvitation = {
  id: 'invitation-1',
  roleCode: 'HOSPITAL_OWNER',
  status: 'PENDING',
  email: 'owner@example.test',
  createdAt: '2020-01-01T00:00:00Z',
  expiresAt: '2030-01-01T00:00:00Z',
};
const response = (data) => ({ ok: true, json: async () => ({ success: true, data }) });

describe('Hospital Record owner invitation controls', () => {
  afterEach(() => cleanup());

  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(apiFetch).mockImplementation(async (path) => {
      if (path.includes('/email-status')) return response({ status: 'SENT' });
      if (path.includes('/invitations?')) return response({ content: [pendingInvitation] });
      if (path.endsWith('/resend')) return response({ id: 'invitation-2' });
      if (path.endsWith('/revoke')) return response({ id: 'invitation-1', status: 'REVOKED' });
      return response({ id: 'hospital-1', name: 'Aarogya Hospital', code: 'HSP-100', ownerName: 'Owner', ownerEmail: 'owner@example.test' });
    });
  });

  it('shows owner account and email status, then resends the pending invitation', async () => {
    render(<HospitalRecordPage hospitalId="hospital-1" />);

    expect(await screen.findByText('Account: Invitation pending')).toBeTruthy();
    expect(screen.getByText('Email: SENT')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Resend Invitation' }));

    await waitFor(() => expect(apiFetch).toHaveBeenCalledWith('/api/v1/invitations/invitation-1/resend', { method: 'POST' }));
    expect(await screen.findByText('A new secure invitation has been queued for the owner.')).toBeTruthy();
  });

  it('requires confirmation before revoking the pending invitation', async () => {
    render(<HospitalRecordPage hospitalId="hospital-1" />);

    fireEvent.click(await screen.findByRole('button', { name: 'Revoke Invitation' }));
    expect(screen.getByText('The current invitation link will stop working. You can issue another invitation later.')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Revoke Invitation', exact: true }));

    await waitFor(() => expect(apiFetch).toHaveBeenCalledWith('/api/v1/invitations/invitation-1/revoke', { method: 'POST' }));
  });

  it('allows a fresh owner invitation after the prior one was revoked', async () => {
    vi.mocked(apiFetch).mockImplementation(async (path) => {
      if (path.includes('/email-status')) return response({ status: 'SENT' });
      if (path.includes('/invitations?')) return response({ content: [{ ...pendingInvitation, status: 'REVOKED' }] });
      return response({ id: 'hospital-1', name: 'Aarogya Hospital', ownerEmail: 'owner@example.test' });
    });
    render(<HospitalRecordPage hospitalId="hospital-1" />);

    fireEvent.click(await screen.findByRole('button', { name: 'Send Owner Invitation' }));

    await waitFor(() => expect(apiFetch).toHaveBeenCalledWith('/api/v1/invitations', expect.objectContaining({
      method: 'POST',
      body: JSON.stringify({ organizationId: 'hospital-1', email: 'owner@example.test', roleCode: 'HOSPITAL_OWNER' }),
    })));
  });

  it('shows Hospital Details without the setup completion card', async () => {
    vi.mocked(apiFetch).mockImplementation(async (path) => {
      if (path.endsWith('/branches')) return response([{
        id: 'branch-1', name: 'Main Branch', mainBranch: true, setupStatus: 'SETUP_COMPLETED', status: 'INACTIVE',
      }]);
      if (path.includes('/email-status')) return response({ status: 'PENDING' });
      if (path.includes('/invitations?')) return response({ content: [pendingInvitation] });
      if (path.endsWith('/url')) return response({ fullUrl: 'http://aarogya.hms.com:3039/login', status: 'ACTIVE' });
      if (path.endsWith('/branches/branch-1')) return response({ id: 'branch-1', name: 'Main Branch', status: 'INACTIVE' });
      return response({ id: 'hospital-1', name: 'Aarogya Hospital', code: 'HSP-100', ownerName: 'Owner', ownerEmail: 'owner@example.test', hospitalSetupStatus: 'COMPLETED' });
    });

    render(<HospitalRecordPage hospitalId="hospital-1" />);

    expect(await screen.findByText('Hospital Details')).toBeTruthy();
    expect(screen.queryByText('Hospital Setup Completed!')).toBeNull();
    expect(screen.queryByText('Main Branch setup submitted')).toBeNull();
    expect(screen.queryByRole('button', { name: 'View Branch Details' })).toBeNull();
    expect(screen.getByRole('button', { name: 'Revoke Invitation' })).toBeTruthy();
  });
});
