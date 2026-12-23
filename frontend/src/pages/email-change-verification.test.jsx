import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { apiFetch } from '../services/apiClient';
import { EmailChangeVerificationPage } from './email-change-verification';

vi.mock('../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../layouts/auth', () => ({ AuthLayout: ({ children }) => children }));

describe('EmailChangeVerificationPage', () => {
  afterEach(() => {
    cleanup();
  });

  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('submits the token and shows confirmation on success', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: { email: 'new@example.test' } }),
    });

    render(
      <MemoryRouter initialEntries={['/verify-email-change?token=one-time-token']}>
        <EmailChangeVerificationPage />
      </MemoryRouter>
    );
    fireEvent.click(screen.getByRole('button', { name: /verify email address/i }));

    expect(await screen.findByText(/your email address is verified/i)).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/auth/email-change/verify',
      expect.objectContaining({ body: JSON.stringify({ token: 'one-time-token' }) })
    );
  });

  it('shows the backend envelope error and does not report success', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      json: async () => ({
        success: false,
        error: { code: 'EMAIL_CHANGE_TOKEN_INVALID', message: 'This link has expired.' },
      }),
    });

    render(
      <MemoryRouter initialEntries={['/verify-email-change?token=expired-token']}>
        <EmailChangeVerificationPage />
      </MemoryRouter>
    );
    fireEvent.click(screen.getByRole('button', { name: /verify email address/i }));

    expect(await screen.findByText('This link has expired.')).toBeTruthy();
    expect(screen.queryByText(/your email address is verified/i)).toBeNull();
  });

  it('does not send a request if the link has no token', () => {
    render(
      <MemoryRouter initialEntries={['/verify-email-change']}>
        <EmailChangeVerificationPage />
      </MemoryRouter>
    );

    expect(screen.getByRole('button', { name: /verify email address/i }).disabled).toBe(true);
    expect(apiFetch).not.toHaveBeenCalled();
  });
});
