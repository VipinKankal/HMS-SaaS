import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, cleanup } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import LaboratoryCatalogPage from '../roles/hospital-admin/laboratory/LaboratoryCatalogPage';
import { laboratoryApi } from '../api/laboratoryPricing.api';

vi.mock('../api/laboratoryPricing.api', () => ({
  laboratoryApi: {
    tests: vi.fn(),
    createTest: vi.fn(),
    updateTest: vi.fn(),
    status: vi.fn(),
    samples: vi.fn(),
    categories: vi.fn(),
    billingUnits: vi.fn(),
  },
}));

const labTests = {
  content: [
    { id: 't-1', code: 'CBC', name: 'Complete Blood Count', categoryId: 'c-1', billingUnitId: 'u-1', status: 'ACTIVE' },
  ],
  totalPages: 1,
};
const samples = { content: [{ id: 's-1', name: 'Blood' }] };
const categories = { content: [{ id: 'c-1', name: 'Hematology' }] };
const units = { content: [{ id: 'u-1', label: 'Per test' }] };

const queryClient = new QueryClient();

function renderWithQuery(ui) {
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>{ui}</MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('LaboratoryCatalogPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    (laboratoryApi.tests).mockResolvedValue(labTests);
    (laboratoryApi.samples).mockResolvedValue(samples);
    (laboratoryApi.categories).mockResolvedValue(categories);
    (laboratoryApi.billingUnits).mockResolvedValue(units);
    (laboratoryApi.createTest).mockResolvedValue({});
    (laboratoryApi.updateTest).mockResolvedValue({});
    (laboratoryApi.status).mockResolvedValue({});
  });
  afterEach(() => cleanup());

  it('renders catalog and lists a test', async () => {
    renderWithQuery(<LaboratoryCatalogPage />);
    await screen.findByText('Complete Blood Count');
    expect(screen.getByText('CBC')).toBeInTheDocument();
  });

  it('opens create form and submits', async () => {
    renderWithQuery(<LaboratoryCatalogPage />);
    fireEvent.click(screen.getByRole('button', { name: /Create test/i }));
    await screen.findByLabelText(/Test code/i);
    fireEvent.change(screen.getByLabelText(/Test code/i), { target: { value: 'LIPID' } });
    fireEvent.change(screen.getByLabelText(/Test name/i), { target: { value: 'Lipid Profile' } });
    fireEvent.change(screen.getByLabelText(/Sample type/i), { target: { value: 's-1' } });
    fireEvent.change(screen.getByLabelText(/Category/i), { target: { value: 'c-1' } });
    fireEvent.change(screen.getByLabelText(/Billing unit/i), { target: { value: 'u-1' } });
    fireEvent.click(screen.getByRole('button', { name: /Save catalog metadata/i }));
    await waitFor(() => expect(laboratoryApi.createTest).toHaveBeenCalled());
  });

  async function waitFor(cb) {
    for (let i = 0; i < 50; i++) {
      try { cb(); return; } catch { await new Promise((r) => setTimeout(r, 50)); }
    }
    cb();
  }
});
