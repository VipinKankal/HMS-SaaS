import { it, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';

import { HospitalAdminDashboard } from './DashboardPage';

describe('Hospital Admin overview', () => {
  afterEach(() => cleanup());

  it('omits profile setup and recent activities while retaining dashboard sections', () => {
    render(
      <HospitalAdminDashboard
        onNavigate={() => {}}
        profile={{ fullName: 'Hospital Admin', role: 'Hospital Admin', branchName: 'Main Branch' }}
        overview={{ dashboard: {}, branches: [] }}
        loading={false}
      />
    );

    expect(screen.queryByText('PROFILE SETUP')).toBeNull();
    expect(screen.queryByRole('heading', { name: 'Recent activities' })).toBeNull();
    expect(screen.getByRole('heading', { name: 'Operational overview' })).toBeTruthy();
    expect(screen.getByRole('heading', { name: 'Quick Access' })).toBeTruthy();
  });
});
