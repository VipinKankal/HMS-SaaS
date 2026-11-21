import { Route, Routes, MemoryRouter } from 'react-router-dom';
import { render, screen, cleanup } from '@testing-library/react';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

import { apiFetch } from '../../../services/apiClient';
import { OwnerInvitationEmailPreviewPage } from './branches/OwnerInvitationEmailPreviewPage';
import { HospitalRegistrationSuccessPage } from './hospitals/HospitalRegistrationSuccessPage';
import { HospitalRegistrationEmailPreviewPage } from './hospitals/HospitalRegistrationEmailPreviewPage';

vi.mock('../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../../../layouts/dashboard', () => ({ DashboardContent: ({ children }) => <main>{children}</main> }));

const hospital = { id: 'hospital-1', name: 'Aarogya Hospital', code: 'HSP-100', ownerName: 'Owner', ownerEmail: 'owner@example.test' };
const branch = { id: 'branch-1', name: 'Main Branch', status: 'INACTIVE' };
const response = (data) => ({ ok: true, json: async () => ({ success: true, data }) });
const mount = (url, route, element) => render(<MemoryRouter initialEntries={[url]}><Routes><Route path={route} element={element} /></Routes></MemoryRouter>);

describe('approved hospital success and email screens', () => {
  afterEach(cleanup);

  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(apiFetch).mockImplementation(async (path) => {
      if (path.includes('/email-status')) return response({ status: 'PENDING', scheduledAt: null, sentAt: null });
      if (path.endsWith('/url')) return response({ fullUrl: 'https://aarogya.example.test', status: 'RESERVED' });
      if (path.includes('/branches/')) return response(branch);
      if (path.includes('/invitations?')) return response({ content: [{ roleCode: 'HOSPITAL_OWNER', status: 'PENDING', inviteUrl: 'https://invite.example.test/token', expiresAt: '2030-01-01T00:00:00Z' }] });
      return response(hospital);
    });
  });

  it('shows registration facts and the persisted email state', async () => {
    mount('/super-admin/hospitals/hospital-1/registration-success', '/super-admin/hospitals/:hospitalId/registration-success', <HospitalRegistrationSuccessPage />);
    expect(await screen.findByText('Registration Successful!')).toBeTruthy();
    expect(screen.getByText('HSP-100')).toBeTruthy();
    expect(screen.getByText('RESERVED – NOT ACTIVE')).toBeTruthy();
    expect(screen.getByText('PENDING')).toBeTruthy();
  });

  it('previews Email 1 without a password setup link', async () => {
    mount('/super-admin/hospitals/hospital-1/registration-email', '/super-admin/hospitals/:hospitalId/registration-email', <HospitalRegistrationEmailPreviewPage />);
    expect((await screen.findAllByText('Hospital Registration Successful – Owner Account')).length).toBeGreaterThan(0);
    expect(screen.getAllByText('owner@example.test').length).toBeGreaterThan(0);
    expect(screen.queryByRole('link', { name: 'Set Up Your Password' })).toBeNull();
  });

  it('shows the owner invite email with expiry and the existing secure link', async () => {
    mount('/super-admin/hospitals/hospital-1/owner-invitation-email?branchId=branch-1', '/super-admin/hospitals/:hospitalId/owner-invitation-email', <OwnerInvitationEmailPreviewPage />);
    expect((await screen.findAllByText('Set Up Your Hospital Owner Account')).length).toBeGreaterThan(0);
    expect(screen.getByText(/single-use invitation/i)).toBeTruthy();
    expect(screen.getByRole('link', { name: 'Set Up Your Password' }).getAttribute('href')).toBe('https://invite.example.test/token');
  });
});
