import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import StaffProfilePage from './StaffProfilePage';

vi.mock('@tanstack/react-query', () => ({ useQuery: vi.fn() }));
vi.mock('../../components/AdminContext', () => ({
  useAdmin: () => ({ api: {}, branch: { id: 'branch-1', name: 'Main' }, session: { roles: ['HOSPITAL_ADMIN'] } }),
  can: () => true,
}));

describe('StaffProfilePage', () => {
  beforeEach(() => {
    useQuery.mockReturnValue({ isPending: true, isError: false, data: undefined, refetch: vi.fn() });
  });
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('renders the loading state without dereferencing a missing profile', () => {
    render(
      <MemoryRouter initialEntries={['/hospital-admin/staff/staff-1']}>
        <Routes>
          <Route path="/hospital-admin/staff/:staffId" element={<StaffProfilePage />} />
        </Routes>
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { name: 'Staff Profile' })).toBeTruthy();
  });

  it('shows a compact onboarding summary without showing document data', () => {
    const profile = {
      id: 'staff-1', firstName: 'Aniket', lastName: 'Kankal', email: 'aniket@example.com',
      employmentStatus: 'ACTIVE', accountStatus: 'ACTIVE', roles: [{ code: 'HOSPITAL_ADMIN', name: 'Hospital Administrator' }],
      branches: [{ id: 'branch-id-that-should-not-be-shown', name: 'Main Branch' }],
      departments: [{ id: 'department-1', name: 'Laboratory' }],
      documents: { total: 8 }, onboarding: { completionPercent: 60, checkpoints: [{ key: 'profile', label: 'Profile created', completed: true }] },
      createdAt: '2026-11-18T10:00:00Z',
    };
    useQuery.mockImplementation(({ queryKey }) => {
      if (queryKey[0] === 'staff') return { data: profile, isPending: false, isError: false, refetch: vi.fn() };
      if (queryKey[0] === 'staff-access') return { data: { accountStatus: 'ACTIVE' }, isPending: false, refetch: vi.fn() };
      if (queryKey[0] === 'staff-professional-details') return { data: { details: {} }, isPending: false };
      return { data: [], isPending: false, refetch: vi.fn() };
    });

    render(
      <MemoryRouter initialEntries={['/hospital-admin/staff/staff-1']}>
        <Routes><Route path="/hospital-admin/staff/:staffId" element={<StaffProfilePage />} /></Routes>
      </MemoryRouter>,
    );

    expect(screen.getByText('Main Branch')).toBeTruthy();
    expect(screen.getByText('Profile created')).toBeTruthy();
    expect(screen.getByText('60%')).toBeTruthy();
    expect(screen.queryByText(/documents/i)).toBeNull();
    expect(screen.queryByText('branch-id-that-should-not-be-shown')).toBeNull();
  });
});
