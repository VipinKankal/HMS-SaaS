import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import HospitalAdminSidebar from './Sidebar';

afterEach(cleanup);

function renderSidebar(canTransfer) {
  const selectModule = vi.fn();
  render(
    <HospitalAdminSidebar
      sidebarOpen
      setSidebarOpen={vi.fn()}
      activeModule="dashboard"
      selectModule={selectModule}
      clinicalOpen
      setClinicalOpen={vi.fn()}
      facilitiesOpen
      setFacilitiesOpen={vi.fn()}
      canTransfer={canTransfer}
    />,
  );
  return selectModule;
}

describe('Hospital Admin IPD navigation', () => {
  it('shows and opens IPD Management when transfer permission is present', () => {
    const selectModule = renderSidebar(true);

    fireEvent.click(screen.getByRole('button', { name: 'IPD Management' }));

    expect(selectModule).toHaveBeenCalledWith('ipd-management');
  });

  it('hides IPD Management when transfer permission is absent', () => {
    renderSidebar(false);

    expect(screen.queryByRole('button', { name: 'IPD Management' })).toBeNull();
  });
});
