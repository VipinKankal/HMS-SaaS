import '@testing-library/jest-dom/vitest';

import { vi, it, expect, describe, afterEach, beforeEach } from 'vitest';
import { Route, Routes, useNavigate, MemoryRouter } from 'react-router-dom';
import { act, render, screen, cleanup, fireEvent } from '@testing-library/react';

import { HospitalRoleGuard } from './HospitalRoleGuard';

const { sessionManager } = vi.hoisted(() => {
  const verifySession = vi.fn();
  const onAuthChange = vi.fn(() => () => {});
  return { sessionManager: { verifySession, onAuthChange } };
});
const { verifySession, onAuthChange } = sessionManager;

vi.mock('../services/sessionManager', () => ({
  getSessionManager: () => sessionManager,
  loginPathForRole: () => '/login',
}));

function renderGuard() {
  return render(
    <MemoryRouter initialEntries={['/hospital-admin']}>
      <Routes>
        <Route path="/hospital-admin/*" element={
          <HospitalRoleGuard role="HOSPITAL_ADMIN">
            <ProtectedPage />
          </HospitalRoleGuard>
        } />
        <Route path="/login" element={<div>Hospital login</div>} />
      </Routes>
    </MemoryRouter>
  );
}

function ProtectedPage() {
  const navigate = useNavigate();
  return (
    <>
      <div>Hospital Admin dashboard</div>
      <button onClick={() => navigate('/hospital-admin/appointments')}>Open appointments</button>
    </>
  );
}

describe('HospitalRoleGuard', () => {
  afterEach(() => {
    cleanup();
    vi.useRealTimers();
    document.documentElement.removeAttribute('data-hms-auth-suspended');
  });

  beforeEach(() => {
    verifySession.mockReset();
    onAuthChange.mockReset();
    onAuthChange.mockImplementation(() => () => {});
    document.documentElement.removeAttribute('data-hms-auth-suspended');
  });

  it('does not render a dashboard until the backend session check succeeds', async () => {
    let resolveSession;
    verifySession.mockReturnValue(new Promise((resolve) => { resolveSession = resolve; }));

    renderGuard();

    expect(screen.queryByText('Hospital Admin dashboard')).not.toBeInTheDocument();
    expect(screen.getByRole('status', { name: 'Verifying session' })).toBeInTheDocument();

    await act(async () => resolveSession({ roles: ['HOSPITAL_ADMIN'] }));

    expect(await screen.findByText('Hospital Admin dashboard')).toBeInTheDocument();
  });

  it('redirects when the backend denies the requested role', async () => {
    verifySession.mockResolvedValue(null);

    renderGuard();

    expect(await screen.findByText('Hospital login')).toBeInTheDocument();
    expect(screen.queryByText('Hospital Admin dashboard')).not.toBeInTheDocument();
  });

  it('hides protected content immediately when the authenticated session is cleared', async () => {
    verifySession.mockResolvedValue({ roles: ['HOSPITAL_ADMIN'] });
    renderGuard();
    expect(await screen.findByText('Hospital Admin dashboard')).toBeInTheDocument();

    act(() => onAuthChange.mock.calls[0][0](null));

    expect(await screen.findByText('Hospital login')).toBeInTheDocument();
    expect(screen.queryByText('Hospital Admin dashboard')).not.toBeInTheDocument();
  });

  it('revalidates before rendering after browser history navigation', async () => {
    verifySession.mockResolvedValueOnce({ roles: ['HOSPITAL_ADMIN'] });
    renderGuard();
    expect(await screen.findByText('Hospital Admin dashboard')).toBeInTheDocument();

    let resolveSession;
    verifySession.mockReturnValueOnce(new Promise((resolve) => { resolveSession = resolve; }));
    fireEvent.click(screen.getByRole('button', { name: 'Open appointments' }));

    expect(screen.getByRole('status', { name: 'Verifying session' })).toBeInTheDocument();
    expect(screen.queryByText('Hospital Admin dashboard')).not.toBeInTheDocument();
    await act(async () => resolveSession({ roles: ['HOSPITAL_ADMIN'] }));
    expect(await screen.findByText('Hospital Admin dashboard')).toBeInTheDocument();
    expect(verifySession).toHaveBeenCalledTimes(2);
  });

  it('revalidates and hides restored content on browser back-forward cache pageshow', async () => {
    verifySession.mockResolvedValueOnce({ roles: ['HOSPITAL_ADMIN'] });
    renderGuard();
    expect(await screen.findByText('Hospital Admin dashboard')).toBeInTheDocument();

    vi.useFakeTimers();
    let resolveRestore;
    verifySession.mockReturnValueOnce(new Promise((resolve) => { resolveRestore = resolve; }));
    const pageshow = new Event('pageshow');
    Object.defineProperty(pageshow, 'persisted', { value: true });

    act(() => window.dispatchEvent(pageshow));

    expect(document.documentElement).toHaveAttribute('data-hms-auth-suspended', 'true');
    expect(screen.getByText('Hospital Admin dashboard')).toBeInTheDocument();
    await act(async () => vi.advanceTimersByTimeAsync(150));
    expect(screen.getByText('Hospital Admin dashboard')).toBeInTheDocument();
    expect(verifySession).toHaveBeenCalledTimes(2);

    await act(async () => resolveRestore({ roles: ['HOSPITAL_ADMIN'] }));

    expect(screen.getByText('Hospital Admin dashboard')).toBeInTheDocument();
    expect(document.documentElement).not.toHaveAttribute('data-hms-auth-suspended');
  });

  it('skips duplicate resume checks while the verified session response is cached', async () => {
    verifySession.mockResolvedValue({ roles: ['HOSPITAL_ADMIN'] });
    renderGuard();
    expect(await screen.findByText('Hospital Admin dashboard')).toBeInTheDocument();

    fireEvent.focus(window);
    fireEvent.online(window);
    fireEvent(document, new Event('visibilitychange'));

    expect(verifySession).toHaveBeenCalledTimes(1);
    expect(screen.getByText('Hospital Admin dashboard')).toBeInTheDocument();
    expect(document.documentElement).not.toHaveAttribute('data-hms-auth-suspended');
  });

  it('keeps resumed content hidden and mounted until session verification finishes', async () => {
    verifySession.mockResolvedValueOnce({ roles: ['HOSPITAL_ADMIN'] });
    renderGuard();
    expect(await screen.findByText('Hospital Admin dashboard')).toBeInTheDocument();

    vi.useFakeTimers();
    vi.advanceTimersByTime(1000);
    let resolveResume;
    verifySession.mockReturnValueOnce(new Promise((resolve) => { resolveResume = resolve; }));
    fireEvent.focus(window);
    fireEvent.online(window);
    fireEvent(document, new Event('visibilitychange'));

    expect(verifySession).toHaveBeenCalledTimes(1);
    expect(screen.getByText('Hospital Admin dashboard')).toBeInTheDocument();
    await act(async () => vi.advanceTimersByTimeAsync(150));
    expect(document.documentElement).toHaveAttribute('data-hms-auth-suspended', 'true');
    expect(screen.getByText('Hospital Admin dashboard')).toBeInTheDocument();
    expect(verifySession).toHaveBeenCalledTimes(2);
    await act(async () => resolveResume(null));

    expect(screen.getByText('Hospital login')).toBeInTheDocument();
    expect(screen.queryByText('Hospital Admin dashboard')).not.toBeInTheDocument();
    expect(document.documentElement).not.toHaveAttribute('data-hms-auth-suspended');
  });
});
