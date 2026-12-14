import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

const { apiFetch, getSessionManager } = vi.hoisted(() => ({
  apiFetch: vi.fn(),
  getSessionManager: vi.fn(),
}));

vi.mock('../../../services/apiClient', () => ({ apiFetch }));
vi.mock('../../../services/sessionManager', () => ({ getSessionManager }));

import { HospitalSessionRecoveryEnrollmentPage } from './HospitalSessionRecoveryEnrollmentPage';

const SESSION_ID = 'e3a8b7b2-4c12-4dab-a988-03ab24f564ce';
const roles = [
  ['HOSPITAL_OWNER', 'HOSPITAL_OWNER'],
  ['HOSPITAL_ADMIN', 'HOSPITAL_ADMIN'],
  ['RECEPTIONIST', 'RECEPTIONIST'],
  ['DOCTOR', 'DOCTOR'],
  ['LABORATORY_STAFF', 'LABORATORY'],
  ['RADIOLOGY_STAFF', 'RADIOLOGY'],
];

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  getSessionManager.mockReturnValue({
    getAuth: () => ({
      sessionId: SESSION_ID,
      sessionProtocol: 'session-v2',
      user: { email: 'owner@hospital.test' },
    }),
  });
  apiFetch.mockResolvedValue({ ok: true, status: 200 });
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('HospitalSessionRecoveryEnrollmentPage', () => {
  it.each(roles)('renders for %s sessions', (_userRole, sessionRole) => {
    render(<HospitalSessionRecoveryEnrollmentPage role={sessionRole} />);

    expect(screen.getByRole('heading', { name: 'Browser session recovery' })).toBeTruthy();
    expect(getSessionManager).toHaveBeenCalledWith(sessionRole);
  });

  it('binds OTP enrollment to the exact authenticated session and never reads reset authorization JSON', async () => {
    const response = { ok: true, status: 200, json: vi.fn(async () => ({ resetToken: 'must-not-be-read' })) };
    apiFetch.mockResolvedValueOnce({ ok: true, status: 200 }).mockResolvedValueOnce(response);
    render(<HospitalSessionRecoveryEnrollmentPage role="DOCTOR" />);

    fireEvent.click(screen.getByRole('button', { name: 'Send verification code' }));
    const otpInput = await screen.findByRole('textbox', { name: /6-digit verification code/ });
    fireEvent.change(otpInput, { target: { value: '123456' } });
    fireEvent.click(screen.getByRole('button', { name: 'Verify and enable recovery' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Browser recovery is enabled');
    const [path, options] = apiFetch.mock.calls[1];
    expect(path).toBe('/api/v1/auth/verify-reset-otp');
    expect(options.headers['X-HMS-Refresh-Session-Id']).toBe(SESSION_ID);
    expect(JSON.parse(options.body)).toEqual({ email: 'owner@hospital.test', otp: '123456' });
    expect(response.json).not.toHaveBeenCalled();
    expect(localStorage.length).toBe(0);
    expect(sessionStorage.length).toBe(0);
  });

  it('shows a safe error for invalid OTP without exposing the server response', async () => {
    apiFetch.mockResolvedValueOnce({ ok: true, status: 200 }).mockResolvedValueOnce({
      ok: false,
      status: 400,
      json: vi.fn(async () => ({ message: 'sensitive server detail' })),
    });
    render(<HospitalSessionRecoveryEnrollmentPage role="HOSPITAL_OWNER" />);

    fireEvent.click(screen.getByRole('button', { name: 'Send verification code' }));
    const otpInput = await screen.findByRole('textbox', { name: /6-digit verification code/ });
    fireEvent.change(otpInput, { target: { value: '123456' } });
    fireEvent.click(screen.getByRole('button', { name: 'Verify and enable recovery' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('The code could not be verified');
    expect(screen.queryByText('sensitive server detail')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Send a new verification code' }));
    expect(apiFetch).toHaveBeenCalledTimes(3);
    await vi.waitFor(() => expect(otpInput).toHaveValue(''));
  });

  it.each([
    ['LEGACY', 'session-v2'],
    ['HOSPITAL_V2', null],
  ])('fails closed without a usable Hospital V2 session', (protocol, sessionId) => {
    getSessionManager.mockReturnValue({
      getAuth: () => ({ sessionId, sessionProtocol: protocol, user: { email: 'owner@hospital.test' } }),
    });
    render(<HospitalSessionRecoveryEnrollmentPage role="DOCTOR" />);

    expect(screen.getByRole('alert')).toHaveTextContent('requires an authenticated Hospital V2 session');
    expect(apiFetch).not.toHaveBeenCalled();
  });

  it('does not allow a SUPER_ADMIN role to enroll', () => {
    render(<HospitalSessionRecoveryEnrollmentPage role="SUPER_ADMIN" />);

    expect(screen.getByRole('alert')).toHaveTextContent('requires an authenticated Hospital V2 session');
    expect(apiFetch).not.toHaveBeenCalled();
  });
});
