import { beforeEach, afterEach, describe, it, expect, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import RadiologyPricingPage from '../roles/hospital-owner/radiology/RadiologyPricingPage';
import { radiologyPricingApi as api } from '../api/radiologyPricing.api';
vi.mock('../api/radiologyPricing.api', () => ({ radiologyPricingApi: { catalog: vi.fn(), history: vi.fn(), preview: vi.fn(), publish: vi.fn(), analytics: vi.fn() } }));
vi.mock('../api/branch.api', () => ({ branchService: { list: vi.fn().mockResolvedValue({ items: [{ id: 'b1', name: 'Branch one' }] }) } }));
const records = [{ id: 's1', name: 'Chest X-Ray', code: 'XR1', category: 'X-Ray', modality_id: 'xray', modality: 'Radiography', status: 'ACTIVE', pricing_status: 'PRICING_PENDING' },
  { id: 's2', name: 'CT Head', code: 'CT1', category: 'CT', modality_id: 'ct', modality: 'Computed tomography', status: 'ACTIVE', current_price: 1000, latest_version_id: 'v1', pricing_status: 'ACTIVE' }];
function setup() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(<QueryClientProvider client={client}><RadiologyPricingPage /></QueryClientProvider>);
}
beforeEach(() => { vi.clearAllMocks(); api.catalog.mockResolvedValue(records); api.history.mockResolvedValue([]); api.publish.mockResolvedValue({ published: true }); });
afterEach(cleanup);
describe('Radiology pricing', () => {
  it('filters the pricing catalog and analytics by the configured modality', async () => {
    api.analytics.mockResolvedValue({ services: [] });
    setup(); await screen.findByText('Chest X-Ray');
    fireEvent.change(screen.getByLabelText('Modality'), { target: { value: 'xray' } });
    expect(screen.getByText('Chest X-Ray')).toBeInTheDocument();expect(screen.queryByText('CT Head')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Pricing Analytics' }));
    await waitFor(() => expect(api.analytics).toHaveBeenCalledWith(expect.objectContaining({ modalityId: 'xray' })));
  });
  it('keeps unpriced services visible and filters pending services', async () => {
    setup(); await screen.findByText('Chest X-Ray'); fireEvent.click(screen.getByRole('button', { name: 'Pending Initial Pricing' }));
    expect(screen.getByText('Chest X-Ray')).toBeInTheDocument(); expect(screen.queryByText('CT Head')).not.toBeInTheDocument();
  });
  it('previews bulk rows and requires explicit publication confirmation', async () => {
    api.preview.mockResolvedValue({ operationId: 'op1', valid: true, rows: [{ change: { procedureId: 's1' }, oldPrice: null, proposedPrice: 500, currency: 'INR', errors: [] }] });
    setup(); await screen.findByText('Chest X-Ray');
    fireEvent.click(screen.getByLabelText('Select Chest X-Ray')); fireEvent.click(screen.getByLabelText('Select CT Head'));
    fireEvent.change(screen.getByLabelText('Amount Chest X-Ray'), { target: { value: '500' } });
    fireEvent.change(screen.getByLabelText('Amount CT Head'), { target: { value: '1100' } });
    fireEvent.change(screen.getByLabelText('Effective date (local time)'), { target: { value: '2026-11-01T10:00' } });
    fireEvent.change(screen.getByLabelText('Publication reason'), { target: { value: 'Approved revision' } });
    fireEvent.click(screen.getByRole('button', { name: 'Validate & preview selected prices' }));
    await waitFor(() => expect(api.preview).toHaveBeenCalled());
    expect(api.preview.mock.calls[0][0].rows).toHaveLength(2);
    const publish = await screen.findByRole('button', { name: 'Confirm and publish all rows' });
    expect(publish).toBeDisabled(); expect(api.publish).not.toHaveBeenCalled();
    fireEvent.click(screen.getByLabelText('I confirm all amounts, scopes and effective dates above.')); fireEvent.click(publish);
    await waitFor(() => expect(api.publish).toHaveBeenCalledWith('op1'));
  });
  it('clears selected prices when scope changes', async () => {
    setup(); await screen.findByText('Chest X-Ray'); fireEvent.click(screen.getByLabelText('Select Chest X-Ray'));
    fireEvent.change(screen.getByLabelText('Pricing scope'), { target: { value: 'b1' } });
    expect(await screen.findByLabelText('Select Chest X-Ray')).not.toBeChecked(); expect(screen.getByLabelText('Amount Chest X-Ray')).toBeDisabled();
  });
});
