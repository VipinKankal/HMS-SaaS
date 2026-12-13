import { it, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';

import { HospitalAdminDashboard } from './DashboardPage';

describe('Hospital Admin overview', () => {
  afterEach(() => cleanup());

  it('omits profile setup and recent activities while retaining dashboard sections', () => {
    render(
      <HospitalAdminDashboard
        onNavigate={() => {}}
        overview={{
          dashboard: {},
          branches: [{ name: 'Main Branch', code: 'BR-001', status: 'Active' }],
        }}
        loading={false}
      />
    );

    expect(screen.queryByText('PROFILE SETUP')).toBeNull();
    expect(screen.queryByRole('heading', { name: 'Recent activities' })).toBeNull();
    expect(screen.getByRole('heading', { name: 'Operational overview' })).toBeTruthy();
    expect(screen.getByRole('heading', { name: 'Quick Access' })).toBeTruthy();
    expect(screen.getByText(/BR-001/)).toBeTruthy();
  });
});
