import userEvent from '@testing-library/user-event';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { act, render, screen, within, cleanup, waitFor } from '@testing-library/react';

import { ClinicalConfigManagement } from './ClinicalConfigPage';
import {
  listIpdDepartments,
  createIpdDepartment,
  changeIpdDepartmentStatus,
} from './services/ipdDepartmentApi';
import {
  loadClinicalCatalog,
  changeClinicalRecordStatus,
  permanentlyDeleteClinicalRecord,
} from './services/clinicalCatalogApi';
import {
  listIpdPackages,
  createIpdPackage,
  getIpdPackageOptions,
  createIpdPackageVersion,
  permanentlyDeleteIpdPackage,
} from './services/ipdPackageApi';
import {
  createIpdPackageCategory,
  listIpdPackageCategories,
  updateIpdPackageCategory,
  archiveIpdPackageCategory,
  changeIpdPackageCategoryStatus,
  permanentlyDeleteIpdPackageCategory,
} from './services/ipdPackageCategoryApi';

vi.mock('../../../../components/RichTextEditor', () => ({
  RichTextEditor: ({ value, onChange, ariaLabel, label, placeholder }) => (
    <textarea
      aria-label={ariaLabel || label}
      placeholder={placeholder}
      value={value ?? ''}
      onChange={(event) => onChange?.(event.target.value)}
    />
  ),
}));

vi.mock('./services/clinicalCatalogApi', () => ({
  changeClinicalRecordStatus: vi.fn(),
  loadClinicalCatalog: vi.fn(),
  permanentlyDeleteClinicalRecord: vi.fn(),
  saveClinicalRecord: vi.fn(),
}));

vi.mock('./services/ipdPackageCategoryApi', () => ({
  archiveIpdPackageCategory: vi.fn(),
  changeIpdPackageCategoryStatus: vi.fn(),
  createIpdPackageCategory: vi.fn(),
  listIpdPackageCategories: vi.fn(),
  permanentlyDeleteIpdPackageCategory: vi.fn(),
  updateIpdPackageCategory: vi.fn(),
}));
vi.mock('./services/ipdDepartmentApi', () => ({
  changeIpdDepartmentStatus: vi.fn(),
  createIpdDepartment: vi.fn(),
  listIpdDepartments: vi.fn(),
  updateIpdDepartment: vi.fn(),
}));
vi.mock('./services/ipdPackageApi', () => ({
  archiveIpdPackage: vi.fn(),
  changeIpdPackageStatus: vi.fn(),
  createIpdPackage: vi.fn(),
  createIpdPackageVersion: vi.fn(),
  getIpdPackageOptions: vi.fn(),
  listIpdPackages: vi.fn(),
  permanentlyDeleteIpdPackage: vi.fn(),
}));

describe('IPD package category integration', () => {
  afterEach(() => {
    cleanup();
  });

  beforeEach(() => {
    vi.clearAllMocks();
    loadClinicalCatalog.mockResolvedValue({ records: {}, options: {} });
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
    listIpdDepartments.mockResolvedValue([]);
    listIpdPackages.mockResolvedValue([]);
    getIpdPackageOptions.mockResolvedValue({
      departments: [{ id: 'department-1', name: 'General', code: 'GEN' }],
      laboratoryTests: [{ id: 'lab-1', name: 'CBC', code: 'LAB-001' }],
      radiologyServices: [{ id: 'rad-1', name: 'Chest X-Ray', code: 'RAD-001' }],
    });

  });

  it('omits the configuration snapshot panel while keeping the configuration directory', async () => {
    render(<ClinicalConfigManagement module="laboratory" />);

    expect(await screen.findByText('CONFIGURATION DIRECTORY')).toBeTruthy();
    expect(screen.queryByText('CONFIGURATION SNAPSHOT')).toBeNull();
  });

  it.each([
    ['laboratory', 'Laboratory Management', 'Add Laboratory test'],
    ['radiology', 'Radiology Services', 'Add Radiology service'],
  ])('allows opening the %s add form when catalog loading fails', async (module, title, formTitle) => {
    const user = userEvent.setup();
    loadClinicalCatalog.mockRejectedValue(new Error('Catalog unavailable.'));

    render(<ClinicalConfigManagement module={module} />);

    expect(await screen.findByText(`${title} could not be loaded`)).toBeTruthy();
    const addButton = screen.getByRole('button', { name: /Add/ });
    expect(addButton.disabled).toBe(false);
    await user.click(addButton);

    expect(screen.getByRole('dialog', { name: formTitle })).toBeTruthy();
  });

  it.each([
    ['laboratory', 'Add Laboratory test'],
    ['radiology', 'Add Radiology service'],
  ])('allows opening the %s add form while catalogs are loading', async (module, formTitle) => {
    const user = userEvent.setup();
    let finishCatalogLoad;
    loadClinicalCatalog.mockReturnValue(new Promise((resolve) => {
      finishCatalogLoad = resolve;
    }));

    render(<ClinicalConfigManagement module={module} />);
    await user.click(screen.getByRole('button', { name: /Add/ }));

    expect(screen.getByRole('dialog', { name: formTitle })).toBeTruthy();

    await act(async () => {
      finishCatalogLoad({ records: {}, options: {} });
    });
  });

  it('retries a failed clinical catalog load and displays backend restart guidance when needed', async () => {
    const user = userEvent.setup();
    loadClinicalCatalog
      .mockRejectedValueOnce(new Error('Clinical equipment status must be ACTIVE or INACTIVE'))
      .mockResolvedValueOnce({
        records: {
          'lab-tests': [
            {
              id: 'test-1',
              code: 'LAB-001',
              name: 'CBC',
              status: 'Active',
              isLive: true,
            },
          ],
          'lab-categories': [],
          'lab-samples': [],
          'lab-equipment': [],
        },
        options: { labCategories: [], labSamples: [] },
      });

    render(<ClinicalConfigManagement module="laboratory" />);

    expect(
      await screen.findByText('Restart the backend to load the updated catalog API, then retry.')
    ).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Retry' }));

    expect(await screen.findByText('CBC')).toBeTruthy();
    expect(loadClinicalCatalog).toHaveBeenCalledTimes(2);
  });

  describe('laboratory catalog archival with historical references', () => {
    beforeEach(() => {
      vi.clearAllMocks();
      loadClinicalCatalog.mockResolvedValue({
        records: {
          'lab-tests': [
            {
              id: 'test-1',
              code: 'LAB003',
              name: 'CBC',
              category: 'Hematology',
              sampleType: 'Blood',
              status: 'Inactive',
              isLive: true,
            },
          ],
          'lab-categories': [
            { id: 'category-1', code: 'LC002', name: 'Hematology', status: 'Active', isLive: true },
          ],
          'lab-samples': [
            { id: 'sample-1', code: 'BLOOD', name: 'Blood', status: 'Active', isLive: true },
          ],
          'lab-equipment': [],
        },
        options: {},
      });
      changeClinicalRecordStatus.mockResolvedValue({ status: 'Archived' });
    });

    it('allows archived records to be viewed and reactivated without edit or archive actions', async () => {
      const user = userEvent.setup();
      loadClinicalCatalog.mockResolvedValue({
        records: {
          'lab-tests': [],
          'lab-categories': [
            { id: 'category-1', code: 'LC002', name: 'Hematology', status: 'Archived', isLive: true },
          ],
          'lab-samples': [],
          'lab-equipment': [],
        },
        options: {},
      });
      changeClinicalRecordStatus.mockResolvedValue({ status: 'Active' });
      render(<ClinicalConfigManagement module="laboratory" />);

      await user.click(await screen.findByRole('tab', { name: /Categories/ }));
      await user.click(screen.getByRole('button', { name: 'Configuration status' }));
      await user.click(screen.getByRole('menuitem', { name: 'Archived' }));
      await user.click(await screen.findByRole('button', { name: 'View details' }));

      expect(screen.queryByRole('button', { name: /^Edit$/ })).toBeNull();
      expect(screen.queryByRole('button', { name: /Archive this category/ })).toBeNull();
      await user.click(screen.getByRole('button', { name: /Reactivate/ }));
      await user.type(
        screen.getByPlaceholderText('Enter a reason for this status change'),
        'Service restored'
      );
      await user.click(screen.getByRole('button', { name: 'Review changes' }));
      await user.click(screen.getByRole('button', { name: 'Confirm status change' }));

      await waitFor(() => {
        expect(changeClinicalRecordStatus).toHaveBeenCalledWith(
          'lab-categories',
          expect.objectContaining({ id: 'category-1', status: 'Archived' }),
          'Active',
          'Service restored'
        );
      });
    });

    it.each([
      ['laboratory', 'lab-tests', 'lab-1', 'LAB-001', 'Archived CBC', 'laboratory test'],
      ['radiology', 'radiology-services', 'rad-1', 'RAD-001', 'Archived X-Ray', 'radiology service'],
      ['ipd-packages', 'ipd-packages', 'package-1', 'IPD-001', 'Archived package', 'package'],
    ])(
      'permanently deletes archived live records in %s without asking for a reason',
      async (module, type, id, code, name, label) => {
        const user = userEvent.setup();
        const record = { id, code, name, status: 'Archived', isLive: true };
        if (module === 'ipd-packages') {
          listIpdPackages.mockResolvedValue([record]);
        } else {
          loadClinicalCatalog.mockResolvedValue({
            records: { [type]: [record] },
            options: {},
          });
        }
        permanentlyDeleteClinicalRecord.mockResolvedValue(undefined);
        permanentlyDeleteIpdPackage.mockResolvedValue(undefined);

        render(<ClinicalConfigManagement module={module} />);
        await user.click(screen.getByRole('button', { name: 'Configuration status' }));
        await user.click(screen.getByRole('menuitem', { name: 'Archived' }));
        await screen.findByText(name);
        await user.click(await screen.findByRole('button', { name: 'View details' }));
        await user.click(screen.getByRole('button', { name: /Delete permanently/ }));

        expect(screen.queryByText('Reason for permanent deletion')).toBeNull();
        await user.type(
          screen.getByRole('textbox', { name: 'Type the record name to confirm' }),
          name
        );
        await user.click(screen.getByRole('button', { name: 'Review permanent deletion' }));
        await user.click(screen.getByRole('button', { name: `Delete ${label} permanently` }));

        if (module === 'ipd-packages') {
          await waitFor(() => expect(permanentlyDeleteIpdPackage).toHaveBeenCalledWith(id));
        } else {
          await waitFor(() =>
            expect(permanentlyDeleteClinicalRecord).toHaveBeenCalledWith(
              type,
              expect.objectContaining({ id, code, name })
            )
          );
        }
        expect(await screen.findByText(`${code} permanently deleted from this branch.`)).toBeTruthy();
      }
    );

    it('permanently deletes an archived IPD package category through its live endpoint', async () => {
      const user = userEvent.setup();
      listIpdPackageCategories.mockResolvedValue([
        {
          id: 'category-2',
          code: 'IPC-002',
          name: 'Archived category',
          status: 'Archived',
          isLive: true,
        },
      ]);
      permanentlyDeleteIpdPackageCategory.mockResolvedValue(undefined);

      render(<ClinicalConfigManagement module="ipd-packages" />);
      await user.click(screen.getByRole('tab', { name: /Categories/ }));
      await user.click(screen.getByRole('button', { name: 'Configuration status' }));
      await user.click(screen.getByRole('menuitem', { name: 'Archived' }));
      await screen.findByText('Archived category');
      await user.click(await screen.findByRole('button', { name: 'View details' }));
      await user.click(screen.getByRole('button', { name: /Delete permanently/ }));
      await user.type(
        screen.getByRole('textbox', { name: 'Type the record name to confirm' }),
        'Archived category'
      );
      await user.click(screen.getByRole('button', { name: 'Review permanent deletion' }));
      await user.click(screen.getByRole('button', { name: 'Delete package category permanently' }));

      await waitFor(() => {
        expect(permanentlyDeleteIpdPackageCategory).toHaveBeenCalledWith('category-2');
      });
    });

    it.each([
      ['lab-categories', 'Categories', 'Hematology', 'LC002', 'test category'],
      ['lab-samples', 'Sample Types', 'Blood', 'BLOOD', 'sample type'],
    ])(
      'archives a referenced live %s without deleting its history',
      async (type, tab, name, code, label) => {
        const user = userEvent.setup();
        render(<ClinicalConfigManagement module="laboratory" />);

        await user.click(await screen.findByRole('tab', { name: new RegExp(tab) }));
        await screen.findByText(name);
        await user.click(screen.getByRole('button', { name: 'View details' }));
        await user.click(screen.getByRole('button', { name: /Archive this category/ }));
        await user.type(screen.getByPlaceholderText('Why should this record be archived?'), 'No longer offered');

        expect(screen.queryByText('Action blocked by dependencies')).toBeNull();
        await user.click(screen.getByRole('button', { name: 'Review archive' }));
        await user.click(screen.getByRole('button', { name: `Archive ${label}` }));

        await waitFor(() => {
          expect(changeClinicalRecordStatus).toHaveBeenCalledWith(
            type,
            expect.objectContaining({ code, name }),
            'ARCHIVED',
            'No longer offered'
          );
        });
        expect(await screen.findByText(`${code} archived from this branch.`)).toBeTruthy();
      }
    );

    it.each([
      ['Categories', 'Hematology'],
      ['Sample Types', 'Blood'],
    ])(
      'still blocks archiving %s while an active test uses the configuration',
      async (tab, name) => {
        const user = userEvent.setup();
        loadClinicalCatalog.mockResolvedValue({
          records: {
            'lab-tests': [
              {
                id: 'test-1',
                code: 'LAB003',
                name: 'CBC',
                category: 'Hematology',
                sampleType: 'Blood',
                status: 'Active',
                isLive: true,
              },
            ],
            'lab-categories': [
              {
                id: 'category-1',
                code: 'LC002',
                name: 'Hematology',
                status: 'Active',
                isLive: true,
              },
            ],
            'lab-samples': [
              { id: 'sample-1', code: 'BLOOD', name: 'Blood', status: 'Active', isLive: true },
            ],
            'lab-equipment': [],
          },
          options: {},
        });

        render(<ClinicalConfigManagement module="laboratory" />);
        await user.click(await screen.findByRole('tab', { name: new RegExp(tab) }));
        await screen.findByText(name);
        await user.click(screen.getByRole('button', { name: 'View details' }));
        await user.click(screen.getByRole('button', { name: /Archive this category/ }));

        expect(await screen.findByText('Action blocked by dependencies')).toBeTruthy();
        expect(changeClinicalRecordStatus).not.toHaveBeenCalled();
      }
    );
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
    await user.click(screen.getByRole('button', { name: 'Configuration status' }));
    await user.click(screen.getByRole('menuitem', { name: 'Inactive' }));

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

  it('creates a live department from the IPD Departments tab', async () => {
    const user = userEvent.setup();
    const savedDepartment = {
      id: 'department-2',
      code: 'MAT',
      name: 'Maternity',
      description: 'Maternity and newborn care.',
      status: 'Active',
      isLive: true,
    };
    createIpdDepartment.mockResolvedValue(savedDepartment);

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await user.click(await screen.findByRole('tab', { name: /Departments/ }));
    await user.click(await screen.findByRole('button', { name: 'Add Department' }));
    const dialog = screen.getByRole('dialog', { name: 'Add Department' });
    await user.type(within(dialog).getByPlaceholderText('Enter department name'), 'Maternity');
    await user.type(within(dialog).getByPlaceholderText('e.g. MED'), 'MAT');
    await user.type(
      within(dialog).getByPlaceholderText('Add a short description'),
      'Maternity and newborn care.'
    );
    await user.click(screen.getByRole('button', { name: 'Review Department' }));
    await user.click(screen.getByRole('button', { name: 'Confirm & Save' }));

    await waitFor(() => {
      expect(createIpdDepartment).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'Maternity',
          code: 'MAT',
          description: 'Maternity and newborn care.',
          status: 'Active',
        })
      );
    });
    expect(await screen.findByText('MAT')).toBeTruthy();
    expect(screen.getByText('Maternity')).toBeTruthy();
  });

  it('allows activating and deactivating a department without requiring an unsaved reason', async () => {
    const user = userEvent.setup();
    listIpdDepartments.mockResolvedValue([
      {
        id: 'department-1',
        code: 'MED',
        name: 'General Medicine',
        status: 'Inactive',
        isLive: true,
      },
    ]);
    changeIpdDepartmentStatus.mockResolvedValue({
      id: 'department-1',
      code: 'MED',
      name: 'General Medicine',
      status: 'Active',
      isLive: true,
    });

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await user.click(await screen.findByRole('tab', { name: /Departments/ }));
    await user.click(await screen.findByRole('button', { name: 'Configuration status' }));
    await user.click(screen.getByRole('menuitem', { name: 'Inactive' }));
    await user.click(await screen.findByRole('button', { name: 'View details' }));
    await user.click(screen.getByRole('button', { name: /Reactivate/ }));

    expect(screen.queryByPlaceholderText('Enter a reason for this status change')).toBeNull();
    await user.click(screen.getByRole('button', { name: 'Review changes' }));
    await user.click(screen.getByRole('button', { name: 'Confirm status change' }));

    await waitFor(() => {
      expect(changeIpdDepartmentStatus).toHaveBeenCalledWith('department-1', 'ACTIVE');
    });
  });

  it('prevents deactivating a department used by an active IPD package', async () => {
    const user = userEvent.setup();
    listIpdDepartments.mockResolvedValue([
      {
        id: 'department-1',
        code: 'MED',
        name: 'General Medicine',
        status: 'Active',
        isLive: true,
      },
    ]);
    listIpdPackages.mockResolvedValue([
      {
        id: 'package-1',
        code: 'IPD-001',
        name: 'General Admission',
        departmentId: 'department-1',
        status: 'Active',
        isLive: true,
      },
    ]);

    render(<ClinicalConfigManagement module="ipd-packages" />);

    await user.click(await screen.findByRole('tab', { name: /Departments/ }));
    await user.click(await screen.findByRole('button', { name: 'View details' }));
    await user.click(screen.getByRole('button', { name: /Mark inactive/ }));

    expect(await screen.findByText('Action blocked by dependencies')).toBeTruthy();
    expect(screen.getByText(/used by 1 active IPD package/)).toBeTruthy();
    expect(changeIpdDepartmentStatus).not.toHaveBeenCalled();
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
    await user.click(screen.getByRole('button', { name: /Mark inactive/ }));
    await user.type(screen.getByPlaceholderText('Enter a reason for this status change'), 'Temporarily unavailable');
    await user.click(screen.getByRole('button', { name: 'Review changes' }));
    await user.click(screen.getByRole('button', { name: 'Confirm status change' }));

    await waitFor(() => {
      expect(changeIpdPackageCategoryStatus).toHaveBeenCalledWith(
        'category-1',
        'INACTIVE',
        'Temporarily unavailable'
      );
    });
    await user.click(screen.getByRole('button', { name: /Archive this category/ }));
    await user.type(screen.getByPlaceholderText('Why should this record be archived?'), 'Category retired');
    await user.click(screen.getByRole('button', { name: 'Review archive' }));
    await user.click(screen.getByRole('button', { name: 'Archive package category' }));

    await waitFor(() => {
      expect(archiveIpdPackageCategory).toHaveBeenCalledWith('category-1', 'Category retired');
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
    expect(within(dialog).getAllByText('Required', { exact: true })).toHaveLength(4);
    expect(within(dialog).queryByLabelText('Accommodation notes')).toBeNull();
    expect(within(dialog).queryByLabelText('Clinical eligibility notes')).toBeNull();
    expect(within(dialog).queryByLabelText('Exclusions')).toBeNull();
    expect(within(dialog).queryByLabelText('Additional charges notes')).toBeNull();
    expect(within(dialog).queryByLabelText('Internal notes')).toBeNull();
    await screen.findByRole('option', { name: 'General' });
    await screen.findByRole('option', { name: 'General (GEN)' });

    await user.type(within(dialog).getByPlaceholderText('Enter package name'), 'General Admission');
    await user.selectOptions(within(dialog).getAllByRole('combobox')[0], 'General');
    await user.selectOptions(within(dialog).getAllByRole('combobox')[1], 'department-1');
    await user.type(
      within(dialog).getByRole('textbox', { name: 'Description' }),
      'General inpatient care.'
    );
    await user.click(within(dialog).getByRole('button', { name: 'Review package' }));
    await user.click(within(dialog).getByRole('button', { name: 'Confirm & Save' }));
    await user.click(screen.getByRole('button', { name: 'Configuration status' }));
    await user.click(screen.getByRole('menuitem', { name: 'Draft' }));

    await waitFor(() => {
      expect(createIpdPackage).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'General Admission',
          category: 'General',
          departmentId: 'department-1',
          roomCategory: '',
          includedDays: '',
          coverageStartRule: '',
          includedServices: [],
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
