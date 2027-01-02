import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach } from 'vitest';
import { useLocation, MemoryRouter } from 'react-router-dom';
import { render, screen, within, cleanup, fireEvent } from '@testing-library/react';

import App from '../App';
import { getInHouseTests, saveTestTemplate, getBranchTestPricing, getSavedTestTemplates } from '../services/testMasterService';

vi.mock('../services/testMasterService', () => ({
  getSavedTestTemplates: vi.fn().mockReturnValue([]),
  getBranchTestPricing: vi.fn().mockResolvedValue([]),
  getInHouseTests: vi.fn().mockResolvedValue([]),
  saveTestTemplate: vi.fn(),
}));

const tabs = [
  ['Dashboard', 'dashboard'],
  ['Sample Collection', 'sample-collection'],
  ['Patient Requests', 'patient-requests'],
  ['Result Entry', 'result-entry'],
  ['Test Master', 'test-master'],
  ['Reports', 'reports'],
];

function CurrentUrl() {
  const { pathname, search } = useLocation();
  return <output aria-label="Current URL">{pathname}{search}</output>;
}

function renderLab(url) {
  return render(
    <MemoryRouter initialEntries={[url]}>
      <App />
      <CurrentUrl />
    </MemoryRouter>,
  );
}

describe('Laboratory tab navigation', () => {
  afterEach(cleanup);

  it.each(tabs)('restores the %s tab from its URL after remount', (label, tab) => {
    const url = `/laboratory?tab=${tab}`;
    const { unmount } = renderLab(url);
    const navigation = screen.getByRole('navigation', { name: 'Main navigation' });
    expect(within(navigation).getByRole('button', { name: new RegExp(`^${label}`) }))
      .toHaveClass('active');

    unmount();
    renderLab(url);

    const reloadedNavigation = screen.getByRole('navigation', { name: 'Main navigation' });
    expect(within(reloadedNavigation).getByRole('button', { name: new RegExp(`^${label}`) }))
      .toHaveClass('active');
  });

  it('updates the URL when a tab is selected', () => {
    renderLab('/laboratory');

    fireEvent.click(screen.getByRole('button', { name: 'Patient Requests' }));

    expect(screen.getByLabelText('Current URL')).toHaveTextContent(
      '/laboratory?tab=patient-requests',
    );
  });

  it('resets the desktop content scroll when switching tabs', () => {
    renderLab('/laboratory?tab=result-entry');
    const content = document.querySelector('.content-wrap');
    content.scrollTop = 137;

    fireEvent.click(screen.getByRole('button', { name: 'Reports' }));

    expect(content.scrollTop).toBe(0);
  });

  it('collapses and expands the desktop sidebar from the top bar', () => {
    renderLab('/laboratory');
    const sidebar = screen.getByRole('complementary', {
      name: 'Laboratory workspace navigation',
    });

    fireEvent.click(screen.getByRole('button', { name: 'Collapse navigation' }));

    expect(sidebar).toHaveClass('collapsed');
    expect(screen.getByRole('button', { name: 'Expand navigation' }))
      .toHaveAttribute('aria-expanded', 'false');

    fireEvent.click(screen.getByRole('button', { name: 'Expand navigation' }));

    expect(sidebar).not.toHaveClass('collapsed');
  });

  it('opens and closes the mobile sidebar using its close button and backdrop', () => {
    renderLab('/laboratory?tab=test-master');
    const sidebar = screen.getByRole('complementary', {
      name: 'Laboratory workspace navigation',
    });
    const openButton = screen.getByRole('button', { name: 'Open navigation' });

    fireEvent.click(openButton);
    expect(sidebar).toHaveClass('mobile-open');
    expect(within(screen.getByRole('navigation', { name: 'Main navigation' }))
      .getByRole('button', { name: 'Test Master' })).toHaveClass('active');
    fireEvent.click(screen.getByRole('button', { name: 'Dismiss navigation backdrop' }));
    expect(sidebar).not.toHaveClass('mobile-open');

    fireEvent.click(openButton);
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(sidebar).not.toHaveClass('mobile-open');

    fireEvent.click(openButton);
    fireEvent.click(screen.getByRole('button', { name: 'Close navigation' }));
    expect(sidebar).not.toHaveClass('mobile-open');
  });

  it('keeps Test Master filter names and selected values accessible', () => {
    renderLab('/laboratory?tab=test-master');

    for (const [label, value] of [
      ['Department', 'All departments'],
      ['Sample type', 'All sample types'],
      ['Status', 'All tests'],
    ]) {
      const select = screen.getByRole('combobox', { name: `${label}: ${value}` });
      expect(select).toHaveValue(value);
      expect(select).toHaveAttribute('title', value);
    }
  });

  it('hands a saved Test Master template to the Result Entry tab', async () => {
    getSavedTestTemplates.mockReturnValue([]);
    getInHouseTests.mockResolvedValueOnce([{
      id: 'test-1',
      code: 'LAB036',
      name: 'Kidney Profile',
      department: 'Biochemistry',
      sample: 'Serum',
      tat: '2h',
      active: true,
      method: 'Enzymatic',
      version: 1,
    }]);
    getBranchTestPricing.mockResolvedValueOnce([
      { code: 'LAB036', testId: 'test-1', price: 199, active: true },
    ]);
    saveTestTemplate.mockImplementationOnce((testId, template) => ({ testId, version: 1, template }));
    renderLab('/laboratory?tab=test-master');

    await screen.findByText('Pricing Set');
    fireEvent.click(screen.getByRole('button', { name: 'Configure template' }));
    fireEvent.click(screen.getByRole('button', { name: 'Add analyte' }));
    fireEvent.change(screen.getByLabelText('Analyte 1 name'), { target: { value: 'Creatinine' } });
    fireEvent.change(screen.getByLabelText('Analyte 1 low limit'), { target: { value: '0.6' } });
    fireEvent.change(screen.getByLabelText('Analyte 1 high limit'), { target: { value: '1.2' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Patient result entry' }));

    expect(screen.getByLabelText('Current URL')).toHaveTextContent('/laboratory?tab=result-entry');
    expect(await screen.findByText('Template preview — not a patient order.')).toBeInTheDocument();
    expect(screen.getByText('Creatinine')).toBeInTheDocument();
    expect(screen.getByLabelText('Creatinine result')).toBeDisabled();
  });

  it.each([
    ['/laboratory?tab=sample-collection', ['Sample type filter', 'Priority filter', 'Sort samples']],
    ['/laboratory?tab=result-entry', ['Department', 'Status']],
    ['/laboratory?tab=patient-requests', ['Priority filter', 'Status filter']],
  ])('hides filter labels while preserving accessible names at %s', (url, labels) => {
    renderLab(url);

    for (const label of labels) {
      expect(screen.getByRole('combobox', { name: label })).toBeInTheDocument();
      expect(screen.queryByText(label)).not.toBeInTheDocument();
    }
  });

  it('opens the profile dropdown and exposes logout', () => {
    renderLab('/laboratory');

    fireEvent.click(screen.getByRole('button', { name: 'Profile menu' }));

    expect(screen.getByRole('region', { name: 'Profile details' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Logout' })).toBeInTheDocument();
  });
});
