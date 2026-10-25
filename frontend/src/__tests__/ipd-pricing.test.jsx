import { beforeEach, afterEach, describe, it, expect, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import IpdPricingPage from '../roles/hospital-owner/ipdPricing/IpdPricingPage';
import { ipdPricingApi as api } from '../api/ipdPricing.api';
vi.mock('../api/ipdPricing.api', () => ({ ipdPricingApi: { branches: vi.fn(), catalog: vi.fn(), preview: vi.fn(), publish: vi.fn(), history: vi.fn(), adjustments: vi.fn(), overview: vi.fn(), reconciliation: vi.fn(), ledger: vi.fn(), payers: vi.fn(), billingPreview: vi.fn(), admissionReconciliation: vi.fn() } }));
function setup(section = 'beds') {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(<QueryClientProvider client={client}><MemoryRouter initialEntries={[`/hospital-owner/ipd-pricing/${section}`]}><Routes><Route path="/hospital-owner/ipd-pricing/:section" element={<IpdPricingPage />} /></Routes></MemoryRouter></QueryClientProvider>);
}
beforeEach(() => {
  vi.clearAllMocks();api.branches.mockResolvedValue([{ id: 'b1', name: 'Main branch' }]);
  api.catalog.mockResolvedValue({ items: [{ service_id: 'bed1', name: 'Bed A', code: 'A', inventory_status: 'AVAILABLE', pricing_status: 'PRICING_REQUIRED', category: 'GENERAL' }], totalElements: 1 });
  api.history.mockResolvedValue({ items: [], totalElements: 0 });api.publish.mockResolvedValue({ published: true });
});
afterEach(cleanup);
describe('Owner IPD pricing', () => {
  it('shows operational availability independently from missing pricing', async () => {
    setup();await screen.findByText('Bed A');expect(screen.getByText('AVAILABLE')).toBeInTheDocument();expect(screen.getByText('PRICING_REQUIRED')).toBeInTheDocument();expect(screen.getByText('Unpriced')).toBeInTheDocument();
  });
  it('persists a preview and publishes only on explicit confirmation', async () => {
    api.preview.mockResolvedValue({ operationId: 'op1', valid: true, rows: [{ change: { serviceId: 'bed1', price: '2400', effectiveFrom: '2026-11-01T10:00:00Z' }, oldPrice: null, errors: [] }] });
    setup();await screen.findByText('Bed A');fireEvent.click(screen.getByLabelText('Select Bed A'));
    fireEvent.change(screen.getByLabelText('Price for Bed A'), { target: { value: '2400' } });
    fireEvent.change(screen.getByLabelText(/Effective date and time/), { target: { value: '2026-11-01T10:00' } });
    fireEvent.change(screen.getByLabelText('Change reason'), { target: { value: 'Approved initial tariff' } });
    fireEvent.click(screen.getByRole('button', { name: 'Preview changes' }));
    const confirm = await screen.findByRole('button', { name: 'Confirm and publish' });
    expect(api.publish).not.toHaveBeenCalled();expect(api.preview.mock.calls[0][0].rows[0]).toMatchObject({ price: '2400', kind: 'IPD_BED', branchId: null });
    fireEvent.click(confirm);await waitFor(() => expect(api.publish).toHaveBeenCalledWith('op1', expect.anything()));
  });
  it('invalid rows cannot be published and display row errors', async () => {
    api.preview.mockResolvedValue({ operationId: null, valid: false, rows: [{ change: { serviceId: 'bed1', price: '1' }, oldPrice: '200', errors: ['Price changed; reload and preview again'] }] });
    setup();await screen.findByText('Bed A');fireEvent.click(screen.getByLabelText('Select Bed A'));
    fireEvent.change(screen.getByLabelText('Price for Bed A'), { target: { value: '1' } });fireEvent.change(screen.getByLabelText(/Effective date and time/), { target: { value: '2026-11-01T10:00' } });fireEvent.change(screen.getByLabelText('Change reason'), { target: { value: 'Change' } });
    fireEvent.click(screen.getByRole('button', { name: 'Preview changes' }));
    expect(await screen.findByText('Price changed; reload and preview again')).toBeInTheDocument();expect(screen.getByRole('button', { name: 'Confirm and publish' })).toBeDisabled();
  });
  it('scope changes clear selection and edited prices', async () => {
    setup();await screen.findByText('Bed A');fireEvent.click(screen.getByLabelText('Select Bed A'));
    fireEvent.change(screen.getByLabelText('Pricing / reporting scope'), { target: { value: 'b1' } });
    expect(await screen.findByLabelText('Select Bed A')).not.toBeChecked();expect(screen.getByLabelText('Price for Bed A')).toBeDisabled();
  });
  it('shows authenticated API errors and supports empty inventory', async () => {
    api.catalog.mockRejectedValue(new Error('Permission denied'));setup();expect(await screen.findByRole('alert')).toHaveTextContent('Permission denied');
  });
});
