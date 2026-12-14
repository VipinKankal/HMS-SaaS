import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import HospitalAdminSidebar from './Sidebar';

afterEach(cleanup);

function renderSidebar(canTransfer) {
  const selectModule = vi.fn();
  render(
    <MemoryRouter initialEntries={['/hospital-admin']}>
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
      />
    </MemoryRouter>,
  );
  return selectModule;
}

describe('Hospital Admin sidebar navigation', () => {
  it('shows an icon for every visible navigation item', () => {
    renderSidebar(true);

    const navigationItems = screen
      .getByRole('navigation', { name: 'Main navigation' })
      .querySelectorAll('button');
    const subnavigationIcons = screen
      .getByRole('navigation', { name: 'Main navigation' })
      .querySelectorAll('.nav-subitem > svg');

    expect([...navigationItems].every((item) => item.querySelector('svg'))).toBe(true);
    expect([...subnavigationIcons].every((icon) => icon.getAttribute('width') === '17')).toBe(true);
  });

  it('shows and opens IPD Management when transfer permission is present', () => {
    const selectModule = renderSidebar(true);

    fireEvent.click(screen.getByRole('button', { name: 'IPD Management' }));

    expect(selectModule).toHaveBeenCalledWith('ipd-management');
  });

  it('hides IPD Management when transfer permission is absent', () => {
    renderSidebar(false);

    expect(screen.queryByRole('button', { name: 'IPD Management' })).toBeNull();
  });

  it('does not show Browser Recovery in the sidebar', () => {
    renderSidebar(true);

    expect(screen.queryByRole('link', { name: 'Browser Recovery' })).toBeNull();
  });
});
