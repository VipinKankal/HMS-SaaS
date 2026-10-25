import { beforeEach, afterEach, it, expect, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import RadiologyBillingPanel from '../roles/receptionist/billing/RadiologyBillingPanel';
import { radiologyPricingApi as api } from '../api/radiologyPricing.api';
import { billingService } from '../api/billing.api';
vi.mock('../api/radiology.api', () => ({ radiologyService: { listOrders: vi.fn().mockResolvedValue({ items: [{ id: 'order1', accessionNumber: 'RAD-1', procedureName: 'Chest X-Ray', status: 'ORDERED' }] }) } }));
vi.mock('../api/radiologyPricing.api', () => ({ radiologyPricingApi: { chargePreview: vi.fn(), charge: vi.fn() } }));
vi.mock('../api/billing.api', () => ({ billingService: { createBill: vi.fn() } }));
beforeEach(() => vi.clearAllMocks());
afterEach(cleanup);
function setup() { return render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })}><RadiologyBillingPanel /></QueryClientProvider>); }
it('uses the backend snapshot to create the imaging invoice', async () => {
  api.chargePreview.mockResolvedValue({ price: 500, currency: 'INR', versionId: 'version1' });
  api.charge.mockResolvedValue({ id: 'charge1', patient_id: 'patient1', gross_amount: 500, radiology_currency_code: 'INR', status: 'ACTIVE' });
  billingService.createBill.mockResolvedValue({ id: 'bill1' });
  setup(); await screen.findByRole('option', { name: 'RAD-1 — Chest X-Ray' });
  fireEvent.change(screen.getByLabelText('Imaging order'), { target: { value: 'order1' } });
  fireEvent.click(await screen.findByRole('button', { name: 'Confirm imaging charge' }));
  fireEvent.click(await screen.findByRole('button', { name: 'Create imaging invoice' }));
  await waitFor(() => expect(billingService.createBill).toHaveBeenCalledWith(expect.objectContaining({ patientId: 'patient1', chargeIds: ['charge1'] })));
  expect(api.charge).toHaveBeenCalledWith('order1');
});
it('keeps an unpriced order unavailable for charging', async () => {
  api.chargePreview.mockRejectedValue(new Error('Publish an applicable imaging price before billing'));
  setup(); await screen.findByRole('option', { name: 'RAD-1 — Chest X-Ray' });
  fireEvent.change(screen.getByLabelText('Imaging order'), { target: { value: 'order1' } });
  await screen.findByRole('alert'); expect(screen.queryByRole('button', { name: 'Confirm imaging charge' })).not.toBeInTheDocument();
});
