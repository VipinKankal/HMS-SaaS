import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { AdminSetupPasswordPage } from './admin-setup-password';

const { apiFetch } = vi.hoisted(() => ({ apiFetch: vi.fn() }));
vi.mock('../services/apiClient', () => ({ apiFetch }));
vi.mock('../layouts/auth', () => ({ AuthLayout: ({ children }) => children }));

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('admin invitation password setup', () => {
  it('accepts the invitation through the public invitation endpoint', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true }),
    });

    render(
      <MemoryRouter initialEntries={['/accept-invitation?token=sample-token&type=admin']}>
        <AdminSetupPasswordPage />
      </MemoryRouter>,
    );

    const [email, firstName, lastName, password] = document.querySelectorAll('input');
    fireEvent.change(email, { target: { value: 'admin@example.com' } });
    fireEvent.change(firstName, { target: { value: 'Admin' } });
    fireEvent.change(lastName, { target: { value: 'User' } });
    fireEvent.change(password, { target: { value: 'Regression-password-123' } });
    fireEvent.click(screen.getByRole('button', { name: 'Set Password' }));

    expect(await screen.findByText('Your Hospital Admin account has been activated successfully.')).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledWith('/api/v1/invitations/accept', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        token: 'sample-token',
        email: 'admin@example.com',
        password: 'Regression-password-123',
        firstName: 'Admin',
        lastName: 'User',
        middleName: null,
        phone: null,
      }),
    });
  });

  it('shows the invitation API error when setup is blocked', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      json: async () => ({
        success: false,
        error: { code: 'BRANCH_INACTIVE', message: 'The selected branch is not active' },
      }),
    });

    render(
      <MemoryRouter initialEntries={['/accept-invitation?token=sample-token&type=admin']}>
        <AdminSetupPasswordPage />
      </MemoryRouter>,
    );

    const [email, firstName, lastName, password] = document.querySelectorAll('input');
    fireEvent.change(email, { target: { value: 'admin@example.com' } });
    fireEvent.change(firstName, { target: { value: 'Admin' } });
    fireEvent.change(lastName, { target: { value: 'User' } });
    fireEvent.change(password, { target: { value: 'Regression-password-123' } });
    fireEvent.click(screen.getByRole('button', { name: 'Set Password' }));

    expect(await screen.findByText('The selected branch is not active')).toBeTruthy();
  });
});
