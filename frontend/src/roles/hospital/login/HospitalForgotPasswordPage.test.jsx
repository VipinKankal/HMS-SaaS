import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { HospitalForgotPasswordPage } from './HospitalForgotPasswordPage';

const { apiFetch } = vi.hoisted(() => ({ apiFetch: vi.fn() }));
vi.mock('../../../services/apiClient', () => ({ apiFetch }));

const response = (data = null) => ({ ok: true, json: async () => ({ success: true, data }) });

beforeEach(() => {
  apiFetch.mockImplementation(async (path) =>
    response(path.endsWith('/verify-reset-otp') ? { resetToken: 'short-lived-token' } : null)
  );
});
afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

function start() {
  render(
    <MemoryRouter>
      <HospitalForgotPasswordPage />
    </MemoryRouter>
  );
}

function startFromOtpEmailLink() {
  render(
    <MemoryRouter initialEntries={['/forgot-password?otp=1']}>
      <HospitalForgotPasswordPage />
    </MemoryRouter>
  );
}

async function reachPasswordStep() {
  start();
  fireEvent.change(document.querySelector('input[type="email"]'), {
    target: { value: 'owner@hospital.test' },
  });
  fireEvent.click(screen.getByRole('button', { name: 'Send OTP' }));
  await screen.findByRole('heading', { name: 'Verify OTP' });
  fireEvent.change(document.querySelector('input[inputmode="numeric"]'), {
    target: { value: '123456' },
  });
  fireEvent.click(screen.getByRole('button', { name: 'Verify OTP' }));
  await screen.findByText('Create New Password');
}

describe('hospital password reset screens', () => {
  it('lets an admin-initiated OTP link continue without requesting a replacement code', async () => {
    startFromOtpEmailLink();
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'owner@hospital.test' },
    });
    fireEvent.change(document.querySelector('input[inputmode="numeric"]'), {
      target: { value: '123456' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Verify OTP' }));

    expect(await screen.findByText('Create New Password')).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledTimes(1);
    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/auth/verify-reset-otp',
      expect.objectContaining({
        body: JSON.stringify({ email: 'owner@hospital.test', otp: '123456' }),
      })
    );
  });

  it('sends an OTP, verifies it, and resets the password using the short-lived authorization', async () => {
    await reachPasswordStep();
    const [password, confirm] = document.querySelectorAll('input[type="password"]');
    fireEvent.change(password, { target: { value: 'Changed-regression-password-42' } });
    fireEvent.change(confirm, { target: { value: 'Changed-regression-password-42' } });
    fireEvent.click(screen.getByRole('button', { name: 'Reset Password' }));
    expect(await screen.findByText('Password Reset Successfully')).toBeTruthy();
    expect(
      screen.getByRole('link', { name: 'Return to Hospital Login' }).getAttribute('href')
    ).toBe('/login');
    const calls = apiFetch.mock.calls.map(([path, options]) => [path, JSON.parse(options.body)]);
    expect(calls).toEqual([
      ['/api/v1/auth/forgot-password', { email: 'owner@hospital.test' }],
      ['/api/v1/auth/verify-reset-otp', { email: 'owner@hospital.test', otp: '123456' }],
      [
        '/api/v1/auth/reset-password',
        { token: 'short-lived-token', newPassword: 'Changed-regression-password-42' },
      ],
    ]);
  });

  it('shows retry time when OTP requests are rate limited', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      status: 429,
      headers: new Headers({ 'Retry-After': '180' }),
      json: async () => ({ success: false, message: 'Too many requests' }),
    });
    start();
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'owner@hospital.test' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Send OTP' }));

    expect(await screen.findByText(/Try again in about 3 minutes/)).toBeTruthy();
  });

  it('shows nested backend error details for non-2xx responses', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      status: 400,
      headers: new Headers(),
      json: async () => ({
        success: false,
        error: { code: 'PASSWORD_RESET_TOKEN_INVALID', message: 'Password reset token is invalid or has expired' },
      }),
    });
    start();
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'owner@hospital.test' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Send OTP' }));

    expect(await screen.findByText('Password reset token is invalid or has expired')).toBeTruthy();
    expect(screen.queryByRole('heading', { name: 'Verify OTP' })).toBeNull();
  });

  it('rejects a 2xx response with success false and shows its nested error', async () => {
    apiFetch.mockResolvedValue({
      ok: true,
      status: 200,
      headers: new Headers(),
      json: async () => ({
        success: false,
        error: { code: 'OTP_UNAVAILABLE', message: 'Unable to send a code right now.' },
      }),
    });
    start();
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'owner@hospital.test' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Send OTP' }));

    expect(await screen.findByText('Unable to send a code right now.')).toBeTruthy();
    expect(screen.queryByRole('heading', { name: 'Verify OTP' })).toBeNull();
  });

  it('keeps the password form open when confirmation does not match', async () => {
    await reachPasswordStep();
    const [password, confirm] = document.querySelectorAll('input[type="password"]');
    fireEvent.change(password, { target: { value: 'Changed-regression-password-42' } });
    fireEvent.change(confirm, { target: { value: 'Different-regression-password-42' } });
    fireEvent.click(screen.getByRole('button', { name: 'Reset Password' }));
    expect(await screen.findByText('Passwords do not match.')).toBeTruthy();
    await waitFor(() => expect(apiFetch).toHaveBeenCalledTimes(2));
  });
});
