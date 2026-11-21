import { Route, Routes, MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { OwnerInvitationAcceptancePage } from './OwnerInvitationAcceptancePage';

const { apiFetch } = vi.hoisted(() => ({ apiFetch: vi.fn() }));
vi.mock('../../../../services/apiClient', () => ({ apiFetch, apiUrl: (path) => path }));
vi.mock('../../../../layouts/auth', () => ({ AuthLayout: ({ children }) => <div>{children}</div> }));

const result = (data, ok = true, message = '') => ({
  ok,
  json: async () => ({ success: ok, data, message }),
});

function mount() {
  return render(
    <MemoryRouter initialEntries={['/accept-invitation?token=fixture-only&email=owner%40example.test']}>
      <Routes>
        <Route path="/accept-invitation" element={<OwnerInvitationAcceptancePage />} />
        <Route path="/hospital-owner" element={<div>Owner portal</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('Owner invitation host continuity', () => {
  let storage;

  beforeEach(() => {
    vi.clearAllMocks();
    const values = new Map();
    storage = {
      getItem: (key) => values.get(key) ?? null,
      setItem: (key, value) => values.set(key, String(value)),
      removeItem: (key) => values.delete(key),
      clear: () => values.clear(),
    };
    vi.stubGlobal('localStorage', storage);
    apiFetch.mockImplementation(async (path) => {
      if (path.startsWith('/api/v1/invitations/validate')) return result({
        valid: true, email: 'owner@example.test', expiresAt: '2030-01-01T00:00:00Z',
        status: 'PENDING', roleCode: 'HOSPITAL_OWNER', organizationId: 'org-fixture', organizationName: 'City Care', ownerName: 'Asha Rao',
      });
      if (path === '/api/v1/invitations/accept') return result({});
      if (path === '/api/v1/auth/login') return result({
        accessToken: 'access-fixture', refreshToken: 'refresh-fixture',
        roles: ['HOSPITAL_OWNER'], organization: { id: 'org-fixture' },
      });
      throw new Error('Unexpected API path');
    });
  });

  afterEach(() => { cleanup(); storage.clear(); vi.unstubAllGlobals(); });

  it('uses relative API paths and navigates to the owner route on the current origin', async () => {
    mount();
    expect(await screen.findByText('Set Owner Password')).toBeTruthy();
    expect(screen.getByLabelText('Full Name').value).toBe('Asha Rao');
    expect(screen.getByLabelText('Default Email').value).toBe('owner@example.test');
    expect(screen.getByLabelText('Full Name').readOnly).toBe(true);
    expect(screen.getByLabelText('Default Email').readOnly).toBe(true);
    const [password, confirmPassword] = document.querySelectorAll('input[type="password"]');
    fireEvent.change(password, { target: { value: 'FixturePass123!' } });
    fireEvent.change(confirmPassword, { target: { value: 'FixturePass123!' } });
    fireEvent.click(screen.getByRole('button', { name: 'Set Password' }));

    expect(await screen.findByText('Owner portal')).toBeTruthy();
    await waitFor(() => expect(apiFetch).toHaveBeenCalledTimes(3));
    expect(apiFetch.mock.calls.every(([path]) => path.startsWith('/api/v1/'))).toBe(true);
    expect(apiFetch.mock.calls.some(([path]) => path === '/api/v1/invitations/accept')).toBe(true);
    expect(apiFetch.mock.calls.some(([path]) => path === '/api/v1/auth/login')).toBe(true);
  });

  it('shows backend host-binding rejection and does not attempt acceptance', async () => {
    apiFetch.mockResolvedValueOnce(result({ valid: false }, false, 'This invitation is unavailable on this hospital URL.'));
    mount();

    expect(await screen.findByText('This invitation is unavailable on this hospital URL.')).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledTimes(1);
    expect(apiFetch.mock.calls[0][0]).toMatch(/^\/api\/v1\/invitations\/validate/);
  });

  it('does not accept an invitation when passwords differ', async () => {
    mount();
    await screen.findByText('Set Owner Password');
    const [password, confirmPassword] = document.querySelectorAll('input[type="password"]');
    fireEvent.change(password, { target: { value: 'FixturePass123!' } });
    fireEvent.change(confirmPassword, { target: { value: 'DifferentPass123!' } });
    fireEvent.click(screen.getByRole('button', { name: 'Set Password' }));
    expect(await screen.findByText('Passwords do not match.')).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledTimes(1);
  });
});
