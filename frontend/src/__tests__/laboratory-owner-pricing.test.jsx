import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, cleanup, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import LaboratoryPricingPage from '../roles/hospital-owner/laboratory/LaboratoryPricingPage';
import { laboratoryApi } from '../api/laboratoryPricing.api';
vi.mock('../api/laboratoryPricing.api', () => ({ laboratoryApi: {
  catalog: vi.fn(), history: vi.fn(), preview: vi.fn(), previewAdjustments: vi.fn(), publish: vi.fn(),
} }));
vi.mock('../api/branch.api', () => ({ branchService: { list: vi.fn().mockResolvedValue({ items: [] }) } }));

beforeEach(() => {
  vi.clearAllMocks();
  laboratoryApi.catalog.mockResolvedValue([{ id: 'test-1', name: 'CBC', code: 'CBC', pricing_status: 'SCHEDULED',
    current_price: 100, scheduled_price: 120, latest_version_id: 'version-2' }]);
  laboratoryApi.previewAdjustments.mockResolvedValue({ valid: true, operationId: 'op-1', rows: [
    { change: { testId: 'test-1', price: 110 }, errors: [], oldPrice: 100, newPrice: 110, difference: 10 },
  ] });
});
afterEach(cleanup);
function mount() {
  render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <MemoryRouter><LaboratoryPricingPage /></MemoryRouter>
  </QueryClientProvider>);
}
describe('Owner laboratory pricing', () => {
  it('separates current billing price from scheduled price', async () => {
    mount();
    expect(await screen.findByText('Scheduled: 120')).toBeInTheDocument();
    expect(screen.getByText('100')).toBeInTheDocument();
  });
  it('previews adjustments on the server and requires a second publish action', async () => {
    mount(); await screen.findByText('Scheduled: 120');
    fireEvent.click(screen.getByLabelText('Select CBC'));
    fireEvent.change(screen.getByLabelText('Bulk method'), { target: { value: 'PERCENT_INCREASE' } });
    fireEvent.change(screen.getByLabelText('Adjustment amount'), { target: { value: '10' } });
    fireEvent.change(screen.getByLabelText(/Effective from/), { target: { value: '2026-12-01T10:00' } });
    fireEvent.change(screen.getByLabelText('Reason / notes'), { target: { value: 'Annual revision' } });
    fireEvent.click(screen.getByLabelText('I confirm these proposed prices and their scope.'));
    fireEvent.click(screen.getByText('Validate & preview selected prices'));
    await waitFor(() => expect(laboratoryApi.previewAdjustments).toHaveBeenCalledWith([
      expect.objectContaining({ testId: 'test-1', method: 'PERCENT_INCREASE', amount: '10', baseVersionId: 'version-2' }),
    ]));
    expect(await screen.findByText('Confirm and publish all rows')).toBeInTheDocument();
    expect(laboratoryApi.publish).not.toHaveBeenCalled();
    fireEvent.change(screen.getByLabelText('Adjustment amount'), { target: { value: '20' } });
    expect(screen.queryByText('Confirm and publish all rows')).not.toBeInTheDocument();
  });
});
