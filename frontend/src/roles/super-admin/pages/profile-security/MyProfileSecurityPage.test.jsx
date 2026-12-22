import { MemoryRouter } from 'react-router-dom';
import { vi, it, expect, describe, afterEach, beforeEach } from 'vitest';
import { screen, render, waitFor, fireEvent } from '@testing-library/react';

import { apiFetch } from '../../../../services/apiClient';
import { MyProfileSecurityPage } from './MyProfileSecurityPage';

const { getCurrentUser } = vi.hoisted(() => ({ getCurrentUser: vi.fn() }));
vi.mock('../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../../../../services/sessionManager', () => ({
  getSessionManager: () => ({ getCurrentUser }),
}));
vi.mock('../../../../layouts/dashboard', () => ({ DashboardContent: ({ children }) => <main>{children}</main> }));
vi.mock('../../../../components/iconify', () => ({ Iconify: () => <span aria-hidden="true" /> }));

const response = (data, ok = true) => ({ ok, json: async () => data });
const createStorage = () => {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    removeItem: (key) => values.delete(key),
    setItem: (key, value) => values.set(key, String(value)),
  };
};

describe('MyProfileSecurityPage session actions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.stubGlobal('localStorage', createStorage());
    localStorage.setItem('hms-super-admin-auth', JSON.stringify({ accessToken: 'token', user: { email: 'admin@example.com' } }));
    getCurrentUser.mockResolvedValue({
      ok: true,
      body: { success: true, data: { firstName: 'Super', lastName: 'Admin', email: 'admin@example.com', phone: '9876543210' } },
    });
    apiFetch.mockImplementation((path) => {
      if (path === '/api/v1/auth/sessions') return Promise.resolve(response({ success: true, data: [{ id: 'current', current: true, userAgent: 'Current browser' }, { id: 'other', current: false, userAgent: 'Other browser' }] }));
      if (path.startsWith('/api/v1/auth/login-history')) return Promise.resolve(response({ success: true, data: { content: [], totalPages: 0, number: 0 } }));
      return Promise.resolve(response({ success: true, data: {} }));
    });
    vi.spyOn(window, 'confirm').mockReturnValue(true);
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('keeps a session visible and reports the server error when revoke fails', async () => {
    apiFetch.mockImplementation((path, options) => {
      if (path === '/api/v1/auth/sessions/other' && options?.method === 'DELETE') {
        return Promise.resolve(response({ message: 'Session could not be revoked.' }, false));
      }
      if (path === '/api/v1/auth/sessions') return Promise.resolve(response({ success: true, data: [{ id: 'current', current: true, userAgent: 'Current browser' }, { id: 'other', current: false, userAgent: 'Other browser' }] }));
      if (path.startsWith('/api/v1/auth/login-history')) return Promise.resolve(response({ success: true, data: { content: [], totalPages: 0, number: 0 } }));
      return Promise.resolve(response({ success: true, data: {} }));
    });

    render(<MemoryRouter><MyProfileSecurityPage /></MemoryRouter>);

    expect(await screen.findByText('Other browser')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Revoke' }));

    await waitFor(() => expect(screen.getByText('Session could not be revoked.')).toBeTruthy());
    expect(screen.getByText('Other browser')).toBeTruthy();
  });

  it('shows the fixed +91 prefix while editing the local phone number', async () => {
    render(<MemoryRouter><MyProfileSecurityPage /></MemoryRouter>);

    await screen.findByText('Other browser');
    fireEvent.click(screen.getAllByRole('button', { name: 'Edit Profile' })[0]);

    expect(await screen.findByDisplayValue('9876543210')).toBeTruthy();
    expect(screen.getByText('+91')).toBeTruthy();
  });
});
