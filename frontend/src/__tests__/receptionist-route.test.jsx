import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import ReceptionistRoute from '../roles/receptionist/routes/ReceptionistRoute';
import { useSession } from '../shared/hooks/useSession';

vi.mock('../shared/hooks/useSession', () => ({ useSession: vi.fn() }));

function renderRoute() {
  return render(<MemoryRouter initialEntries={['/receptionist/dashboard']}><Routes>
    <Route path="/receptionist/dashboard" element={<ReceptionistRoute><div>Reception desk</div></ReceptionistRoute>} />
    <Route path="/login" element={<div>Login</div>} />
    <Route path="/access-denied" element={<div>Denied</div>} />
  </Routes></MemoryRouter>);
}

describe('ReceptionistRoute', () => {
  it('admits only an authenticated receptionist', () => {
    useSession.mockReturnValue({ accessToken: 'token', roles: ['RECEPTIONIST'] });
    renderRoute();
    expect(screen.getByText('Reception desk')).toBeTruthy();
  });

  it('denies other authenticated roles', () => {
    useSession.mockReturnValue({ accessToken: 'token', roles: ['NURSE'] });
    renderRoute();
    expect(screen.getByText('Denied')).toBeTruthy();
  });
});
