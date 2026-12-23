import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { apiFetch } from '../services/apiClient';
import { PasswordResetPage } from './password-reset';

vi.mock('../services/apiClient', () => ({ apiFetch: vi.fn() }));

describe('PasswordResetPage', () => {
  afterEach(cleanup);

  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('submits the emailed token and confirms a successful reset', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: null }),
    });

    render(
      <MemoryRouter initialEntries={['/reset-password?token=one-time-token']}>
        <PasswordResetPage />
      </MemoryRouter>
    );
    const [password, confirmPassword] = document.querySelectorAll('input[type="password"]');
    fireEvent.change(password, {
      target: { value: 'Changed-password-123!' },
    });
    fireEvent.change(confirmPassword, {
      target: { value: 'Changed-password-123!' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Reset password' }));

    expect(await screen.findByText('Password reset complete')).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/auth/reset-password',
      expect.objectContaining({
        body: JSON.stringify({ token: 'one-time-token', newPassword: 'Changed-password-123!' }),
      })
    );
  });

  it('shows the backend error for an expired or already-used token', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      json: async () => ({
        success: false,
        error: {
          code: 'PASSWORD_RESET_TOKEN_INVALID',
          message: 'Password reset token is invalid or has expired',
        },
      }),
    });

    render(
      <MemoryRouter initialEntries={['/reset-password?token=expired-token']}>
        <PasswordResetPage />
      </MemoryRouter>
    );
    const [password, confirmPassword] = document.querySelectorAll('input[type="password"]');
    fireEvent.change(password, {
      target: { value: 'Changed-password-123!' },
    });
    fireEvent.change(confirmPassword, {
      target: { value: 'Changed-password-123!' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Reset password' }));

    expect(await screen.findByText('Password reset token is invalid or has expired')).toBeTruthy();
    expect(screen.queryByText('Password reset complete')).toBeNull();
  });

  it('requires a token before submitting', () => {
    render(
      <MemoryRouter initialEntries={['/reset-password']}>
        <PasswordResetPage />
      </MemoryRouter>
    );

    expect(screen.getByText('This reset link is invalid or missing. Request a new reset link.')).toBeTruthy();
    expect(apiFetch).not.toHaveBeenCalled();
  });
});
