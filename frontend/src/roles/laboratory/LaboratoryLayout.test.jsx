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
vi.mock('./context/LaboratoryDemoContext', () => ({
  LaboratoryDemoProvider: ({ children }) => children,
  useLaboratoryDemo: () => ({ state: { reports: [] } }),
}));

import { LaboratoryLayout } from './LaboratoryLayout';

afterEach(cleanup);

it('does not show Browser Recovery in laboratory navigation', () => {
  render(
    <MemoryRouter initialEntries={['/laboratory']}>
      <Routes>
        <Route path="/laboratory" element={<LaboratoryLayout />} />
      </Routes>
    </MemoryRouter>,
  );

  expect(screen.queryByRole('link', { name: 'Browser Recovery' })).toBeNull();
});
