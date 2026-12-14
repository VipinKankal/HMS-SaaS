import { Route, Routes, MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { act, render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { superAdminNavData } from './nav-config';

const mocks = vi.hoisted(() => ({
  manager: {
    getAuth: vi.fn(),
    verifySession: vi.fn(),
    onAuthChange: vi.fn(),
    logout: vi.fn(),
    clearLocalSession: vi.fn(),
  },
  authListener: null,
}));

vi.mock('../../services/sessionManager', () => ({
  getSessionManager: () => mocks.manager,
}));

vi.mock('../../layouts/dashboard', () => ({
  DashboardLayout: ({ children }) => <div data-testid="dashboard-layout">{children}</div>,
}));

import { SuperAdminLayout } from './SuperAdminLayout';

const verifiedAuth = { roles: ['SUPER_ADMIN'], accessToken: 'server-verified-token' };

function renderProtectedPage() {
  return render(
    <MemoryRouter initialEntries={['/super-admin']}>
      <Routes>
        <Route path="/super-admin" element={<SuperAdminLayout><div>Protected platform content</div></SuperAdminLayout>} />
        <Route path="/super-admin/login" element={<div>Super Admin login</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

describe('Super Admin protected layout', () => {
  beforeEach(() => {
    mocks.authListener = null;
    mocks.manager.getAuth.mockReturnValue({ roles: ['SUPER_ADMIN'], accessToken: 'cached-token' });
    mocks.manager.verifySession.mockResolvedValue(verifiedAuth);
    mocks.manager.logout.mockResolvedValue(undefined);
    mocks.manager.clearLocalSession.mockImplementation(() => {});
    mocks.manager.onAuthChange.mockImplementation((listener) => {
      mocks.authListener = listener;
      return vi.fn();
    });
  });

  afterEach(() => {
    cleanup();
    vi.useRealTimers();
    vi.clearAllMocks();
    document.documentElement.removeAttribute('data-hms-auth-suspended');
  });

  it('does not include Browser Recovery in the Super Admin navigation', () => {
    expect(JSON.stringify(superAdminNavData)).not.toContain('Browser Recovery');
  });

  it('does not render a cached Super Admin session before backend verification', async () => {
    let resolveVerification;
    mocks.manager.verifySession.mockReturnValue(new Promise((resolve) => {
      resolveVerification = resolve;
    }));

    renderProtectedPage();

    expect(screen.getByRole('status', { name: 'Verifying session' })).toBeTruthy();
    expect(screen.queryByText('Protected platform content')).toBeNull();
    resolveVerification(verifiedAuth);
    expect(await screen.findByText('Protected platform content')).toBeTruthy();
  });

  it('hides protected content immediately when logout or expiry clears the session', async () => {
    renderProtectedPage();
    expect(await screen.findByText('Protected platform content')).toBeTruthy();

    mocks.authListener(null);

    expect(await screen.findByText('Super Admin login')).toBeTruthy();
    expect(screen.queryByText('Protected platform content')).toBeNull();
  });

  it.each(['idle', 'absolute'])('hides protected content when the %s deadline expires while open', async (deadline) => {
    vi.useFakeTimers();
    const now = Date.now();
    const activeAuth = {
      ...verifiedAuth,
      issuedAt: now,
      sessionStartedAt: now,
      lastActivityAt: now,
    };
    mocks.manager.getAuth.mockReturnValue(activeAuth);
    mocks.manager.logout.mockReturnValue(new Promise(() => {}));

    renderProtectedPage();
    await act(async () => {
      await Promise.resolve();
      await Promise.resolve();
    });
    expect(screen.getByText('Protected platform content')).toBeTruthy();

    mocks.manager.getAuth.mockReturnValue({
      ...activeAuth,
      ...(deadline === 'idle'
        ? { lastActivityAt: now - 16 * 60 * 1000 }
        : { sessionStartedAt: now - 8 * 60 * 60 * 1000 - 1000 }),
    });
    await act(async () => {
      await vi.advanceTimersByTimeAsync(1000);
    });

    expect(mocks.manager.logout).toHaveBeenCalledOnce();
    expect(screen.queryByText('Protected platform content')).toBeNull();
    expect(screen.getByRole('status', { name: 'Signing out' })).toBeTruthy();
  });

  it('suspends and revalidates protected content when a BFCache page is restored', async () => {
    let resolveRestoredVerification;
    mocks.manager.verifySession
      .mockResolvedValueOnce(verifiedAuth)
      .mockReturnValueOnce(new Promise((resolve) => {
        resolveRestoredVerification = resolve;
      }));
    renderProtectedPage();
    expect(await screen.findByText('Protected platform content')).toBeTruthy();

    const pageshow = new Event('pageshow');
    Object.defineProperty(pageshow, 'persisted', { value: true });
    fireEvent(window, pageshow);

    expect(screen.queryByText('Protected platform content')).toBeNull();
    expect(document.documentElement.getAttribute('data-hms-auth-suspended')).toBe('true');
    resolveRestoredVerification(null);

    expect(await screen.findByText('Super Admin login')).toBeTruthy();
    await waitFor(() => {
      expect(document.documentElement.hasAttribute('data-hms-auth-suspended')).toBe(false);
    });
  });

  it('suspends the page before it enters the BFCache', async () => {
    renderProtectedPage();
    expect(await screen.findByText('Protected platform content')).toBeTruthy();

    const pagehide = new Event('pagehide');
    Object.defineProperty(pagehide, 'persisted', { value: true });
    fireEvent(window, pagehide);

    expect(document.documentElement.getAttribute('data-hms-auth-suspended')).toBe('true');
  });

  it('revalidates before showing protected content when a suspended tab resumes', async () => {
    let resolveResumeVerification;
    mocks.manager.verifySession
      .mockResolvedValueOnce(verifiedAuth)
      .mockReturnValueOnce(new Promise((resolve) => {
        resolveResumeVerification = resolve;
      }));
    renderProtectedPage();
    expect(await screen.findByText('Protected platform content')).toBeTruthy();

    fireEvent.focus(window);

    expect(screen.queryByText('Protected platform content')).toBeNull();
    expect(screen.getByRole('status', { name: 'Verifying session' })).toBeTruthy();
    resolveResumeVerification(null);

    expect(await screen.findByText('Super Admin login')).toBeTruthy();
    expect(screen.queryByText('Protected platform content')).toBeNull();
  });
});
