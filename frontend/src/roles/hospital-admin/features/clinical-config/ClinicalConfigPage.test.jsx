import userEvent from '@testing-library/user-event';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor } from '@testing-library/react';

import { ClinicalConfigManagement } from './ClinicalConfigPage';
import {
  listIpdPackages,
  createIpdPackage,
  getIpdPackageOptions,
  createIpdPackageVersion,
} from './services/ipdPackageApi';
import {
  createIpdPackageCategory,
  listIpdPackageCategories,
  updateIpdPackageCategory,
  archiveIpdPackageCategory,
  changeIpdPackageCategoryStatus,
} from './services/ipdPackageCategoryApi';

vi.mock('./services/ipdPackageCategoryApi', () => ({
  archiveIpdPackageCategory: vi.fn(),
  changeIpdPackageCategoryStatus: vi.fn(),
  createIpdPackageCategory: vi.fn(),
  listIpdPackageCategories: vi.fn(),
  updateIpdPackageCategory: vi.fn(),
}));
vi.mock('./services/ipdPackageApi', () => ({
  archiveIpdPackage: vi.fn(),
  changeIpdPackageStatus: vi.fn(),
  createIpdPackage: vi.fn(),
  createIpdPackageVersion: vi.fn(),
  getIpdPackageOptions: vi.fn(),
  listIpdPackages: vi.fn(),
}));

describe('IPD package category integration', () => {
  afterEach(() => {
    cleanup();
  });

  beforeEach(() => {
    vi.clearAllMocks();
    listIpdPackageCategories.mockResolvedValue([
      {
        id: 'category-1',
        code: 'IPC-001',
        name: 'General',
        description: 'General inpatient care.',
        status: 'Active',
        isLive: true,
      },
    ]);
    listIpdPackages.mockResolvedValue([]);
    getIpdPackageOptions.mockResolvedValue({
      departments: [{ id: 'department-1', name: 'General', code: 'GEN' }],
      laboratoryTests: [{ id: 'lab-1', name: 'CBC', code: 'LAB-001' }],
      radiologyServices: [{ id: 'rad-1', name: 'Chest X-Ray', code: 'RAD-001' }],
    });
  });

  it('creates a category through the API and displays the saved backend response', async () => {
    const user = userEvent.setup();
    const savedCategory = {
      id: 'category-2',
      code: 'IPC-002',
      name: 'Maternity',
      description: 'Maternity inpatient care.',
      status: 'Inactive',
      isLive: true,
    };
    createIpdPackageCategory.mockResolvedValue(savedCategory);

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await user.click(screen.getByRole('tab', { name: /Categories/ }));
    expect(await screen.findByText('General')).toBeTruthy();

    await user.click(screen.getByRole('button', { name: 'Add Category' }));
    await user.type(screen.getByPlaceholderText('Enter package category name'), 'Maternity');
    await user.type(
      screen.getByPlaceholderText('Add a short description'),
      'Maternity inpatient care.'
    );
    await user.selectOptions(within(screen.getByRole('dialog')).getByRole('combobox'), 'Inactive');
    await user.click(screen.getByRole('button', { name: 'Review Package category' }));
    await user.click(screen.getByRole('button', { name: 'Confirm & Save' }));

    await waitFor(() => {
      expect(createIpdPackageCategory).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'Maternity',
          description: 'Maternity inpatient care.',
          status: 'Inactive',
        })
      );
    });
    expect(await screen.findByText('IPC-002')).toBeTruthy();
    expect(screen.getByText('Maternity')).toBeTruthy();
    expect(within(screen.getByRole('tabpanel')).getByText('Inactive')).toBeTruthy();
  });

  it('shows a live API error instead of demo category records when loading fails', async () => {
    listIpdPackageCategories.mockRejectedValue(new Error('Branch session is unavailable.'));
    const user = userEvent.setup();

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await user.click(screen.getByRole('tab', { name: /Categories/ }));
    await screen.findByText('Branch session is unavailable.');
    expect(screen.getByText('Package categories could not be loaded')).toBeTruthy();
    expect(screen.queryByText('General IPD Package')).toBeNull();
  });

  it('restores category editing and saves changes through the update endpoint', async () => {
    const user = userEvent.setup();
    const updatedCategory = {
      id: 'category-1',
      code: 'IPC-001',
      name: 'General Care',
      description: 'Updated branch category.',
      status: 'Active',
      isLive: true,
    };
    updateIpdPackageCategory.mockResolvedValue(updatedCategory);

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await user.click(screen.getByRole('tab', { name: /Categories/ }));
    await screen.findByText('General');
    await user.click(screen.getByRole('button', { name: 'View details' }));
    await user.click(screen.getByRole('button', { name: /Edit/ }));

    const dialog = screen.getByRole('dialog', { name: 'Edit Package category' });
    await user.clear(within(dialog).getByPlaceholderText('Enter package category name'));
    await user.type(
      within(dialog).getByPlaceholderText('Enter package category name'),
      'General Care'
    );
    await user.clear(within(dialog).getByPlaceholderText('Add a short description'));
    await user.type(
      within(dialog).getByPlaceholderText('Add a short description'),
      'Updated branch category.'
    );
    await user.click(screen.getByRole('button', { name: 'Review Package category' }));
    await user.click(screen.getByRole('button', { name: 'Save Package category' }));

    await waitFor(() => {
      expect(updateIpdPackageCategory).toHaveBeenCalledWith(
        expect.objectContaining({
          id: 'category-1',
          name: 'General Care',
          description: 'Updated branch category.',
        })
      );
    });
    expect(await within(screen.getByRole('tabpanel')).findByText('General Care')).toBeTruthy();
  });

  it('changes category status and archives it through the backend actions', async () => {
    const user = userEvent.setup();
    changeIpdPackageCategoryStatus.mockResolvedValue({
      id: 'category-1',
      code: 'IPC-001',
      name: 'General',
      description: 'General inpatient care.',
      status: 'Inactive',
      isLive: true,
    });
    archiveIpdPackageCategory.mockResolvedValue({
      id: 'category-1',
      code: 'IPC-001',
      name: 'General',
      description: 'General inpatient care.',
      status: 'Inactive',
      isLive: true,
    });

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await user.click(screen.getByRole('tab', { name: /Categories/ }));
    await screen.findByText('General');
    await user.click(screen.getByRole('button', { name: 'View details' }));
    await user.click(screen.getByRole('button', { name: /Change status/ }));
    await user.click(screen.getByRole('button', { name: 'Review changes' }));
    await user.click(screen.getByRole('button', { name: 'Confirm status change' }));

    await waitFor(() => {
      expect(changeIpdPackageCategoryStatus).toHaveBeenCalledWith('category-1', 'INACTIVE');
    });
    await user.click(screen.getByRole('button', { name: /Archive this category/ }));
    await user.click(screen.getByRole('button', { name: 'Review archive' }));
    await user.click(screen.getByRole('button', { name: 'Archive category' }));

    await waitFor(() => {
      expect(archiveIpdPackageCategory).toHaveBeenCalledWith('category-1');
    });
    expect(await screen.findByText('No categories found')).toBeTruthy();
  });

  it('creates an IPD package with live category, department, and included service selections', async () => {
    const user = userEvent.setup();
    createIpdPackage.mockResolvedValue({
      id: 'package-1',
      code: 'IPD-001',
      name: 'General Admission',
      category: 'GENERAL IPD',
      status: 'Draft',
      description: 'General inpatient care.',
      includedDays: 3,
      duration: 3,
      inclusions: ['CBC'],
      includedServices: [
        { serviceName: 'CBC', serviceType: 'LAB', serviceId: 'lab-1', quantity: 1 },
      ],
      isLive: true,
    });

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await screen.findByText('Live IPD packages');
    await user.click(screen.getByRole('button', { name: 'Add IPD Package' }));
    const dialog = screen.getByRole('dialog', { name: 'Add IPD package' });
    await screen.findByRole('option', { name: 'General' });
    await screen.findByRole('option', { name: 'General (GEN)' });

    await user.type(within(dialog).getByPlaceholderText('Enter package name'), 'General Admission');
    await user.selectOptions(within(dialog).getAllByRole('combobox')[0], 'General');
    await user.selectOptions(within(dialog).getAllByRole('combobox')[1], 'department-1');
    await user.type(
      within(dialog).getByPlaceholderText('Describe what this package covers'),
      'General inpatient care.'
    );
    await user.type(within(dialog).getByPlaceholderText('e.g. General'), 'General');
    await user.type(within(dialog).getByPlaceholderText('e.g. 3'), '3');
    await user.type(
      within(dialog).getByPlaceholderText('e.g. From admission date'),
      'From admission'
    );
    await user.selectOptions(within(dialog).getAllByRole('combobox')[2], 'LAB');
    await user.selectOptions(within(dialog).getAllByRole('combobox')[3], 'lab-1');
    await user.click(within(dialog).getByRole('button', { name: 'Review package' }));
    await user.click(within(dialog).getByRole('button', { name: 'Confirm & Save' }));

    await waitFor(() => {
      expect(createIpdPackage).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'General Admission',
          category: 'General',
          departmentId: 'department-1',
          includedDays: '3',
          includedServices: [
            expect.objectContaining({ serviceType: 'LAB', serviceId: 'lab-1', quantity: 1 }),
          ],
        })
      );
    });
    expect(await screen.findByText('IPD-001')).toBeTruthy();
    expect(screen.getByText('General Admission')).toBeTruthy();
  });

  it('keeps RECORD ACTIONS visible and saves package edits as a new version', async () => {
    const user = userEvent.setup();
    const packageRecord = {
      id: 'package-1',
      code: 'IPD-001',
      status: 'Active',
      currentVersion: 1,
      name: 'General Admission',
      category: 'General',
      departmentId: 'department-1',
      departmentName: 'General',
      description: 'General inpatient care.',
      roomCategory: 'General',
      bedCategory: '',
      includedDays: 3,
      coverageStartRule: 'From admission',
      accommodationNotes: '',
      clinicalEligibilityNotes: '',
      exclusions: '',
      additionalChargesNotes: '',
      internalNotes: '',
      includedServices: [
        { serviceType: 'LAB', serviceId: 'lab-1', serviceName: 'CBC', quantity: 1 },
      ],
      isLive: true,
    };
    listIpdPackages.mockResolvedValue([packageRecord]);
    createIpdPackageVersion.mockResolvedValue({
      ...packageRecord,
      name: 'Updated Admission',
      currentVersion: 2,
    });

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await screen.findByText('IPD-001');
    await user.click(screen.getByRole('button', { name: 'View details' }));
    expect(screen.getByText('RECORD ACTIONS')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: /Edit/ }));

    const dialog = screen.getByRole('dialog', { name: 'Edit IPD package' });
    const nameInput = within(dialog).getByPlaceholderText('Enter package name');
    expect(nameInput.value).toBe('General Admission');
    await user.clear(nameInput);
    await user.type(nameInput, 'Updated Admission');
    await user.click(within(dialog).getByRole('button', { name: 'Review package' }));
    await user.click(within(dialog).getByRole('button', { name: 'Confirm & Save' }));

    await waitFor(() => {
      expect(createIpdPackageVersion).toHaveBeenCalledWith(
        'package-1',
        expect.objectContaining({ code: 'IPD-001', name: 'Updated Admission', category: 'General' })
      );
    });
  });
});
