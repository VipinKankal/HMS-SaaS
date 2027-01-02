import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { TestMasterWorkflow } from './test-master-workflow';
import { getInHouseTests, saveTestTemplate, getBranchTestPricing, getSavedTestTemplates } from '../services/testMasterService';

vi.mock('../services/testMasterService', () => ({
  getSavedTestTemplates: vi.fn(),
  getBranchTestPricing: vi.fn(),
  getInHouseTests: vi.fn(),
  saveTestTemplate: vi.fn(),
}));

const liveTests = [
  {
    id: 'test-1',
    code: 'SODIUM',
    name: 'Sodium',
    department: 'Biochemistry',
    sample: 'Serum',
    tat: '2h',
    active: true,
    method: 'ISE',
    version: 2,
  },
  {
    id: 'test-2',
    code: 'URINE',
    name: 'Urine Culture',
    department: 'Microbiology',
    sample: 'Urine',
    tat: '48h',
    active: false,
    method: 'Culture',
    version: 1,
  },
];

function addValidAnalyte(name = 'Sodium') {
  fireEvent.click(screen.getByRole('button', { name: 'Add analyte' }));
  fireEvent.change(screen.getByLabelText('Analyte 1 name'), { target: { value: name } });
  fireEvent.change(screen.getByLabelText('Analyte 1 low limit'), { target: { value: '1' } });
  fireEvent.change(screen.getByLabelText('Analyte 1 high limit'), { target: { value: '10' } });
}

describe('Test Master live catalog', () => {
  beforeEach(() => {
    localStorage.clear();
    getSavedTestTemplates.mockImplementation(() => JSON.parse(localStorage.getItem('hms-laboratory-result-templates-v1') || '[]'));
    saveTestTemplate.mockImplementation((testId, template) => {
      const templates = getSavedTestTemplates();
      const existing = templates.find(item => item.testId === testId);
      const saved = { testId, version: (existing?.version ?? 0) + 1, template };
      const updated = existing
        ? templates.map(item => item.testId === testId ? saved : item)
        : [...templates, saved];
      localStorage.setItem('hms-laboratory-result-templates-v1', JSON.stringify(updated));
      return saved;
    });
  });

  afterEach(() => {
    cleanup();
    vi.resetAllMocks();
    localStorage.clear();
  });

  it('loads live rows and filters them using the visible controls', async () => {
    getInHouseTests.mockResolvedValueOnce(liveTests);
    getBranchTestPricing.mockResolvedValueOnce([]);
    render(<TestMasterWorkflow />);

    expect(screen.getByRole('status')).toHaveTextContent('Loading in-house tests');
    expect(await screen.findByText('Sodium')).toBeInTheDocument();
    expect(screen.getByText('2 of 2 tests')).toBeInTheDocument();

    fireEvent.change(screen.getByRole('combobox', { name: 'Department: All departments' }), {
      target: { value: 'Microbiology' },
    });

    expect(screen.getByText('Urine Culture')).toBeInTheDocument();
    expect(screen.queryByText('Sodium')).not.toBeInTheDocument();
    expect(screen.getByText('1 of 2 tests')).toBeInTheDocument();
  });

  it('shows an explicit empty state when the API returns no tests', async () => {
    getInHouseTests.mockResolvedValueOnce([]);
    getBranchTestPricing.mockResolvedValueOnce([]);
    render(<TestMasterWorkflow />);

    expect(await screen.findByText('No in-house tests are configured.')).toBeInTheDocument();
    expect(screen.getByText('0 of 0 tests')).toBeInTheDocument();
    expect(screen.queryByText('CBC')).not.toBeInTheDocument();
  });

  it('shows API errors and can retry without falling back to demo rows', async () => {
    getInHouseTests
      .mockRejectedValueOnce(new Error('Service unavailable'))
      .mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValueOnce([]).mockResolvedValueOnce([]);
    render(<TestMasterWorkflow />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Service unavailable');
    expect(screen.queryByText('CBC')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));

    await waitFor(() => expect(screen.getByText('Sodium')).toBeInTheDocument());
    expect(getInHouseTests).toHaveBeenCalledTimes(2);
  });

  it('blocks templates until pricing is active and keeps Owner price read-only in the configurator', async () => {
    getInHouseTests.mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValueOnce([
      { code: 'SODIUM', testId: 'test-1', price: 1250, active: true },
    ]);
    render(<TestMasterWorkflow onNotice={vi.fn()} />);

    await waitFor(() => expect(getBranchTestPricing).toHaveBeenCalledWith(liveTests.slice(0, 1)));
    expect(await screen.findByText('Pricing Set')).toBeInTheDocument();
    const readyStatus = screen.getByText('Pricing Set').closest('.master-status');
    expect(readyStatus).toHaveClass('master-status-ready');
    expect(readyStatus.querySelector('svg')).toHaveAttribute('aria-hidden', 'true');
    expect(screen.getByRole('button', { name: 'Configure template' }).querySelector('svg')).toBeInTheDocument();
    expect(screen.getByText('₹1,250')).toBeInTheDocument();
    expect(screen.queryByText('ACTIVE', { selector: 'th' })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Configure template' }));

    expect(await screen.findByRole('dialog', { name: 'Sodium' })).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Pricing set — ready to configure template');
    const price = screen.getByRole('textbox', { name: 'Price (read-only)' });
    expect(price).toHaveValue('₹1,250');
    expect(price).toHaveAttribute('readonly');
    fireEvent.change(price, { target: { value: '1' } });
    expect(price).toHaveValue('₹1,250');
    fireEvent.click(screen.getByRole('button', { name: /Panels & Method/ }));
    fireEvent.change(screen.getByLabelText('Sample instructions'), { target: { value: 'Handle gently' } });
    expect(screen.getByLabelText('Sample instructions')).toHaveValue('Handle gently');
    fireEvent.click(screen.getByRole('button', { name: 'Close template configurator' }));
    expect(screen.queryByRole('dialog', { name: 'Sodium' })).not.toBeInTheDocument();
  });

  it('switches Configure to Edit, increments the template version, and restores saved details after reload', async () => {
    getInHouseTests.mockResolvedValue(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValue([
      { code: 'SODIUM', testId: 'test-1', price: 1250, active: true },
    ]);
    const renderWorkflow = () => render(<TestMasterWorkflow onNotice={vi.fn()} />);
    renderWorkflow();

    await screen.findByText('Pricing Set');
    fireEvent.click(screen.getByRole('button', { name: 'Configure template' }));
    expect(await screen.findByText('NEW TEMPLATE')).toBeInTheDocument();
    addValidAnalyte();
    fireEvent.click(screen.getByRole('button', { name: /Panels & Method/ }));
    fireEvent.change(screen.getByLabelText('Sample instructions'), { target: { value: 'Handle gently' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));

    expect(await screen.findByRole('button', { name: 'Edit template' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Edit template' })).toHaveClass('master-template-action', 'is-icon-only');
    expect(screen.getByRole('button', { name: 'Edit template' }).querySelector('svg')).toBeInTheDocument();
    expect(screen.getByText('TEMPLATE v1')).toBeInTheDocument();
    expect(JSON.parse(localStorage.getItem('hms-laboratory-result-templates-v1'))[0].template).not.toHaveProperty('price');

    fireEvent.click(screen.getByRole('button', { name: 'Close template configurator' }));
    fireEvent.click(screen.getByRole('button', { name: 'Edit template' }));
    fireEvent.click(await screen.findByRole('button', { name: /Panels & Method/ }));
    expect(await screen.findByLabelText('Sample instructions')).toHaveValue('Handle gently');
    fireEvent.change(screen.getByLabelText('Sample instructions'), { target: { value: 'Keep refrigerated' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));

    expect(screen.getByText('TEMPLATE v2')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Close template configurator' }));
    const testRow = screen.getByText('Sodium').closest('tr');
    expect(within(testRow).getByText('v2')).toBeInTheDocument();

    cleanup();
    renderWorkflow();
    expect(await screen.findByRole('button', { name: 'Edit template' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Edit template' }));
    expect(await screen.findByText('TEMPLATE v2')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Panels & Method/ }));
    expect(screen.getByLabelText('Sample instructions')).toHaveValue('Keep refrigerated');
  });

  it('validates analyte definitions, restores saved data, and hands the saved template to Result Entry', async () => {
    const onOpenResultEntry = vi.fn();
    getInHouseTests.mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValueOnce([
      { code: 'SODIUM', testId: 'test-1', price: 1250, active: true },
    ]);
    render(<TestMasterWorkflow onNotice={vi.fn()} onOpenResultEntry={onOpenResultEntry} />);

    await screen.findByText('Pricing Set');
    fireEvent.click(screen.getByRole('button', { name: 'Configure template' }));
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Add at least one analyte');

    addValidAnalyte();
    fireEvent.change(screen.getByLabelText('Analyte 1 name'), { target: { value: 'sodium' } });
    fireEvent.click(screen.getByRole('button', { name: 'Add analyte' }));
    fireEvent.change(screen.getByLabelText('Analyte 2 name'), { target: { value: ' Sodium ' } });
    fireEvent.change(screen.getByLabelText('Analyte 2 low limit'), { target: { value: '1' } });
    fireEvent.change(screen.getByLabelText('Analyte 2 high limit'), { target: { value: '10' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));
    expect(screen.getByRole('alert')).toHaveTextContent('analyte names must be unique');

    fireEvent.click(screen.getByRole('button', { name: 'Remove sodium' }));
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));
    expect(await screen.findByText('TEMPLATE v1')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Patient result entry' }));
    expect(onOpenResultEntry).toHaveBeenCalledWith(expect.objectContaining({
      test: expect.objectContaining({ code: 'SODIUM' }),
      template: expect.objectContaining({ analytes: [expect.objectContaining({ name: 'Sodium' })] }),
    }));

    fireEvent.change(screen.getByLabelText('Analyte 1 name'), { target: { value: 'Changed' } });
    fireEvent.click(screen.getByRole('button', { name: 'Reset to saved' }));
    expect(screen.getByLabelText('Analyte 1 name')).toHaveValue('Sodium');
  });

  it('opens the row actions menu and dismisses it with Escape or an outside click', async () => {
    getInHouseTests.mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValueOnce([
      { code: 'SODIUM', testId: 'test-1', price: 1250, active: true },
    ]);
    render(<TestMasterWorkflow />);

    await screen.findByText('Pricing Set');
    const trigger = screen.getByRole('button', { name: 'Row actions for SODIUM' });
    fireEvent.click(trigger);
    expect(screen.getByRole('menu', { name: 'Actions for SODIUM' })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: 'View' })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: 'Edit' })).toBeEnabled();

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.queryByRole('menu', { name: 'Actions for SODIUM' })).not.toBeInTheDocument();
    expect(trigger).toHaveFocus();

    fireEvent.click(trigger);
    fireEvent.pointerDown(document.body);
    expect(screen.queryByRole('menu', { name: 'Actions for SODIUM' })).not.toBeInTheDocument();
  });

  it('opens a read-only View preview with saved template details and Owner price', async () => {
    localStorage.setItem('hms-laboratory-result-templates-v1', JSON.stringify([{
      testId: 'test-1',
      version: 1,
      template: {
        test: { method: 'ISE', container: 'Serum tube', instructions: 'Separate promptly' },
        panelName: 'Electrolytes',
        analytes: [{ id: 'na', name: 'Sodium', unit: 'mmol/L', low: '135', high: '145', type: 'Manual' }],
        panelIds: ['na'],
        mappings: [{ analyzerCode: 'NA', analyteId: 'na' }],
        qc: { frequency: 'Daily', levels: ['Level 1'], status: 'Enabled' },
        verification: { deltaRule: 'Review significant changes', interpretationNotes: 'Review context', signOffInstructions: 'Supervisor sign-off' },
      },
    }]));
    getInHouseTests.mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValueOnce([
      { code: 'SODIUM', testId: 'test-1', price: 1250, active: true },
    ]);
    render(<TestMasterWorkflow />);

    await screen.findByText('Pricing Set');
    fireEvent.click(screen.getByRole('button', { name: 'Row actions for SODIUM' }));
    fireEvent.click(screen.getByRole('menuitem', { name: 'View' }));

    const preview = await screen.findByRole('dialog', { name: 'View test SODIUM' });
    expect(within(preview).getByText('₹1,250')).toBeInTheDocument();
    expect(within(within(preview).getByRole('list')).getByText('Sodium')).toBeInTheDocument();
    expect(within(preview).getByText('135–145')).toBeInTheDocument();
    expect(within(preview).getByText('ISE')).toBeInTheDocument();
    expect(within(preview).getByText('Separate promptly')).toBeInTheDocument();
    expect(within(preview).getByText('Electrolytes')).toBeInTheDocument();
    expect(within(preview).queryByRole('textbox')).not.toBeInTheDocument();
    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.queryByRole('dialog', { name: 'View test SODIUM' })).not.toBeInTheDocument();
  });

  it('edits through the row menu with versioning and locks Edit while pricing is pending', async () => {
    localStorage.setItem('hms-laboratory-result-templates-v1', JSON.stringify([{
      testId: 'test-1',
      version: 1,
      template: {
        test: { method: 'ISE', container: '', instructions: '' },
        analytes: [{ id: 'na', name: 'Sodium', unit: 'mmol/L', low: '1', high: '10', type: 'Manual' }],
        panelIds: ['na'],
        mappings: [],
        qc: { frequency: '', levels: [], status: 'Enabled' },
      },
    }]));
    getInHouseTests.mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValueOnce([
      { code: 'SODIUM', testId: 'test-1', price: 1250, active: true },
    ]);
    render(<TestMasterWorkflow onNotice={vi.fn()} />);

    await screen.findByRole('button', { name: 'Edit template' });
    fireEvent.click(screen.getByRole('button', { name: 'Row actions for SODIUM' }));
    fireEvent.click(screen.getByRole('menuitem', { name: 'Edit' }));
    expect(await screen.findByText('TEMPLATE v1')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Panels & Method/ }));
    fireEvent.change(screen.getByLabelText('Sample instructions'), { target: { value: 'Updated from row menu' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save template' }));
    expect(await screen.findByText('TEMPLATE v2')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Close template configurator' }));
    expect(within(screen.getByText('Sodium').closest('tr')).getByText('v2')).toBeInTheDocument();

    cleanup();
    getInHouseTests.mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValueOnce([]);
    render(<TestMasterWorkflow />);
    await screen.findByText('Pending Pricing');
    fireEvent.click(screen.getByRole('button', { name: 'Row actions for SODIUM' }));
    const lockedEdit = screen.getByRole('menuitem', { name: 'Edit' });
    expect(lockedEdit).toBeDisabled();
    expect(lockedEdit).toHaveAttribute('title', expect.stringContaining('Set pricing in Owner → Laboratory Pricing'));
    expect(screen.getByText('Set pricing in Owner → Laboratory Pricing to enable editing.')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('menuitem', { name: 'View' }));
    const pendingPreview = await screen.findByRole('dialog', { name: 'View test SODIUM' });
    expect(within(pendingPreview).getByText('Not set')).toBeInTheDocument();
  });

  it('opens a locked modal and blocks editing when price is missing', async () => {
    getInHouseTests.mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockResolvedValueOnce([]);
    render(<TestMasterWorkflow />);

    expect(await screen.findByText('Pending Pricing')).toBeInTheDocument();
    expect(screen.getByText('Not set')).toBeInTheDocument();
    const pendingRow = screen.getByText('Pending Pricing').closest('tr');
    expect(pendingRow.querySelector('.master-price-unset svg')).toBeInTheDocument();
    const lockedAction = within(pendingRow).getByRole('button', { name: 'Configure template' });
    expect(lockedAction).toHaveClass('master-template-action', 'is-locked');
    expect(lockedAction).toHaveAttribute('title', expect.stringContaining('Pricing required'));
    expect(screen.queryByRole('link', { name: 'Set pricing in Owner → Laboratory Pricing' })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Configure template' }));
    expect(await screen.findByRole('dialog', { name: 'Sodium' })).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Set pricing in Owner → Laboratory Pricing before creating or editing this Result Entry Template.',
    );
    expect(screen.getByRole('link', { name: 'Open Owner Laboratory Pricing' })).toHaveAttribute(
      'href',
      '/hospital-owner/laboratory-pricing',
    );
    expect(screen.queryByLabelText('Sample instructions')).not.toBeInTheDocument();
  });

  it('keeps live catalog rows visible and fails closed if Owner pricing cannot load', async () => {
    getInHouseTests.mockResolvedValueOnce(liveTests.slice(0, 1));
    getBranchTestPricing.mockRejectedValueOnce(new Error('Pricing service unavailable'));
    render(<TestMasterWorkflow />);

    expect(await screen.findByText('Sodium')).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('Unable to verify Owner pricing');
    expect(screen.getByText('Pricing unavailable')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Configure template' }));
    expect(await screen.findByRole('dialog', { name: 'Sodium' })).toBeInTheDocument();
    expect(screen.getByText('TEMPLATE CONFIGURATION LOCKED')).toBeInTheDocument();
  });
});
