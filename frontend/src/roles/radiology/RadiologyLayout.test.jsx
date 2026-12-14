import '@testing-library/jest-dom/vitest';

import { it, vi, expect, afterEach } from 'vitest';
import { Route, Routes, MemoryRouter } from 'react-router-dom';
import { render, screen, cleanup } from '@testing-library/react';

vi.mock('../../components/HospitalRoleGuard', () => ({
  HospitalRoleGuard: ({ children }) => children,
}));
vi.mock('../../layouts/dashboard', () => ({
  DashboardLayout: ({ accountControl, children }) => (
    <>
      <nav aria-label="Account navigation">{accountControl}</nav>
      {children}
    </>
  ),
}));
vi.mock('./context/RadiologyDemoContext', () => ({
  RadiologyDemoProvider: ({ children }) => children,
  useRadiologyDemo: () => ({ state: { studies: [] } }),
}));

import { RadiologyLayout } from './RadiologyLayout';

afterEach(cleanup);

it('does not show Browser Recovery in radiology navigation', () => {
  render(
    <MemoryRouter initialEntries={['/radiology']}>
      <Routes>
        <Route path="/radiology" element={<RadiologyLayout />} />
      </Routes>
    </MemoryRouter>,
  );

  expect(screen.queryByRole('link', { name: 'Browser Recovery' })).toBeNull();
});
