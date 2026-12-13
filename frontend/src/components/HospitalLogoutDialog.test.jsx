import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { Route, Routes, useLocation, useNavigate, MemoryRouter } from 'react-router-dom';
import { act, render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { HospitalLogoutDialog } from './HospitalLogoutDialog';

const mocks = vi.hoisted(() => ({ logout: vi.fn() }));

vi.mock('../services/sessionManager', () => ({
  getSessionManager: () => ({ logout: mocks.logout }),
  loginPathForRole: () => '/login',
}));

function NavigationProbe() {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  return (
    <>
      <output aria-label="Current path">{pathname}</output>
      <button onClick={() => navigate(-1)}>Back</button>
    </>
  );
}

describe('HospitalLogoutDialog', () => {
  beforeEach(() => mocks.logout.mockResolvedValue(undefined));
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('waits for server logout and replaces the protected history entry', async () => {
    let resolveLogout;
    mocks.logout.mockReturnValue(new Promise((resolve) => { resolveLogout = resolve; }));
    render(
      <MemoryRouter initialEntries={['/before', '/hospital-admin']} initialIndex={1}>
        <Routes>
          <Route path="/hospital-admin" element={<HospitalLogoutDialog role="HOSPITAL_ADMIN" />} />
          <Route path="/login" element={<div>Hospital login</div>} />
          <Route path="/before" element={<div>Previous page</div>} />
        </Routes>
        <NavigationProbe />
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Confirm Logout' }));

    expect(screen.getByLabelText('Current path')).toHaveTextContent('/hospital-admin');
    await act(async () => resolveLogout());
    expect(await screen.findByText('Hospital login')).toBeInTheDocument();
    expect(mocks.logout).toHaveBeenCalledTimes(1);
    expect(screen.getByLabelText('Current path')).toHaveTextContent('/login');

    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent('/before');
    });
  });

  it('closes only through explicit Cancel or Confirm buttons', () => {
    render(
      <MemoryRouter>
        <HospitalLogoutDialog role="HOSPITAL_ADMIN" onCancel={vi.fn()} />
      </MemoryRouter>,
    );

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.getByRole('dialog')).toBeInTheDocument();
  });
});
