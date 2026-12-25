import { StrictMode } from 'react';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { useLocation, useNavigate, MemoryRouter } from 'react-router-dom';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { clearTenantContextCache } from '../../../services/tenantContext';

const { apiFetch, replaceHospitalAuth, setHospitalRoleAuth } = vi.hoisted(() => ({
  apiFetch: vi.fn(),
  replaceHospitalAuth: vi.fn(),
  setHospitalRoleAuth: vi.fn(),
}));

vi.mock('../../../services/apiClient', () => ({ apiFetch }));
vi.mock('../../../services/sessionManager', () => ({
  replaceHospitalAuth,
  setHospitalRoleAuth,
}));

import { HospitalLoginPage } from './HospitalLoginPage';

const SESSION_ID = '6b3f0b5b-1a49-4c54-9f8c-18438e1ec859';

function LocationProbe() {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  return (
    <>
      <output data-testid="current-path">{pathname}</output>
      <button type="button" onClick={() => navigate(-1)}>
        Back
      </button>
      <button type="button" onClick={() => navigate(1)}>
        Forward
      </button>
    </>
  );
}

function response(data, sessionId = null) {
  return {
    ok: true,
    headers: new Headers(sessionId ? { 'X-HMS-Refresh-Session-Id': sessionId } : {}),
    json: async () => ({ success: true, data }),
  };
}

beforeEach(() => {
  clearTenantContextCache();
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true,
    json: async () => ({ success: true, data: { valid: true, hospitalName: 'CityCare' } }),
  }));
  replaceHospitalAuth.mockResolvedValue(undefined);
  apiFetch.mockImplementation(async (path) =>
    path.endsWith('/tenant-context')
      ? response({ valid: true, hospitalName: 'CityCare' })
      : response({ accessToken: 'access-token', roles: ['RECEPTIONIST'] }, SESSION_ID)
  );
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
  vi.unstubAllGlobals();
});

describe('hospital login session protocol', () => {
  it('deduplicates tenant-context requests across a StrictMode remount', async () => {
    render(
      <StrictMode>
        <MemoryRouter>
          <HospitalLoginPage />
        </MemoryRouter>
      </StrictMode>
    );

    expect(await screen.findByText('Sign in with your hospital account.')).toBeTruthy();
    expect(fetch).toHaveBeenCalledTimes(1);
  });

  it('opts into session-specific cookies and stores the server-issued session ID', async () => {
    render(
      <MemoryRouter>
        <HospitalLoginPage />
      </MemoryRouter>
    );
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'receptionist@hospital.test' },
    });
    fireEvent.change(document.querySelector('input[type="password"]'), {
      target: { value: 'password' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    await waitFor(() => expect(setHospitalRoleAuth).toHaveBeenCalled());
    expect(replaceHospitalAuth).toHaveBeenCalledOnce();
    expect(replaceHospitalAuth).toHaveBeenCalledWith(SESSION_ID);
    const [path, options] = apiFetch.mock.calls.find(([value]) => value.endsWith('/auth/login'));
    expect(path).toBe('/api/v1/auth/login');
    expect(options.headers['X-HMS-Refresh-Protocol']).toBe('session-v2');
    expect(options.credentials).toBe('include');
    expect(options.body).not.toContain('recovery');
    expect(options.body).not.toContain('refreshToken');
    expect(setHospitalRoleAuth).toHaveBeenCalledWith(
      'RECEPTIONIST',
      expect.objectContaining({
        accessToken: 'access-token',
        sessionId: SESSION_ID,
        sessionProtocol: 'session-v2',
      })
    );
  });

  it('rejects a login response without a session ID instead of falling back to legacy cookies', async () => {
    apiFetch.mockImplementation(async (path) =>
      path.endsWith('/tenant-context')
        ? response({ valid: true, hospitalName: 'CityCare' })
        : response({ accessToken: 'access-token', roles: ['RECEPTIONIST'] })
    );
    render(
      <MemoryRouter>
        <HospitalLoginPage />
      </MemoryRouter>
    );
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'receptionist@hospital.test' },
    });
    fireEvent.change(document.querySelector('input[type="password"]'), {
      target: { value: 'password' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Invalid sign-in response.')).toBeTruthy();
    expect(setHospitalRoleAuth).not.toHaveBeenCalled();
    expect(replaceHospitalAuth).not.toHaveBeenCalled();
  });

  it('replaces the login history entry and preserves browser back and forward navigation', async () => {
    render(
      <MemoryRouter initialEntries={['/before-login', '/login']} initialIndex={1}>
        <HospitalLoginPage />
        <LocationProbe />
      </MemoryRouter>
    );
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'receptionist@hospital.test' },
    });
    fireEvent.change(document.querySelector('input[type="password"]'), {
      target: { value: 'password' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    await waitFor(() =>
      expect(screen.getByTestId('current-path').textContent).toBe('/receptionist')
    );
    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    await waitFor(() =>
      expect(screen.getByTestId('current-path').textContent).toBe('/before-login')
    );
    fireEvent.click(screen.getByRole('button', { name: 'Forward' }));
    await waitFor(() =>
      expect(screen.getByTestId('current-path').textContent).toBe('/receptionist')
    );
  });

  it('opens the laboratory demo after a laboratory staff login', async () => {
    apiFetch.mockImplementation(async (path) =>
      path.endsWith('/tenant-context')
        ? response({ valid: true, hospitalName: 'CityCare' })
        : response({ accessToken: 'access-token', roles: ['LABORATORY_STAFF'] }, SESSION_ID)
    );
    render(
      <MemoryRouter initialEntries={['/login']}>
        <HospitalLoginPage />
        <LocationProbe />
      </MemoryRouter>
    );
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'lab@hospital.test' },
    });
    fireEvent.change(document.querySelector('input[type="password"]'), {
      target: { value: 'password' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    await waitFor(() =>
      expect(screen.getByTestId('current-path').textContent).toBe('/laboratory')
    );
    expect(setHospitalRoleAuth).toHaveBeenCalledWith(
      'LABORATORY_STAFF',
      expect.objectContaining({ accessToken: 'access-token' })
    );
  });

  it('shows remaining account lock time instead of an invalid-password error', async () => {
    apiFetch.mockImplementation(async (path) =>
      path.endsWith('/tenant-context')
        ? response({ valid: true, hospitalName: 'CityCare' })
        : {
            ok: false,
            status: 429,
            headers: new Headers({ 'Retry-After': '660' }),
            json: async () => ({ success: false, error: { code: 'LOGIN_RATE_LIMITED' } }),
          }
    );
    render(
      <MemoryRouter>
        <HospitalLoginPage />
      </MemoryRouter>
    );
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'receptionist@hospital.test' },
    });
    fireEvent.change(document.querySelector('input[type="password"]'), {
      target: { value: 'wrong-password' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(
      await screen.findByText(/Account temporarily locked\. Try again in about 11 minutes/)
    ).toBeTruthy();
  });

  it('does not activate the new role when session replacement itself fails', async () => {
    replaceHospitalAuth.mockRejectedValue(
      new Error('Unable to initialize hospital session replacement.')
    );
    render(
      <MemoryRouter>
        <HospitalLoginPage />
      </MemoryRouter>
    );
    fireEvent.change(document.querySelector('input[type="email"]'), {
      target: { value: 'receptionist@hospital.test' },
    });
    fireEvent.change(document.querySelector('input[type="password"]'), {
      target: { value: 'password' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(
      await screen.findByText('Unable to initialize hospital session replacement.')
    ).toBeTruthy();
    expect(setHospitalRoleAuth).not.toHaveBeenCalled();
  });
});
