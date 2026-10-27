import { beforeEach, afterEach, describe, it, expect, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import IpdPricingPage from '../roles/hospital-owner/ipdPricing/IpdPricingPage';
import { ipdPricingApi as api } from '../api/ipdPricing.api';
vi.mock('../api/ipdPricing.api', () => ({ ipdPricingApi: { admissionPrice: vi.fn(), branches: vi.fn(), catalog: vi.fn(), preview: vi.fn(), publish: vi.fn(), history: vi.fn(), adjustments: vi.fn(), overview: vi.fn(), reconciliation: vi.fn(), ledger: vi.fn(), payers: vi.fn(), billingPreview: vi.fn(), admissionReconciliation: vi.fn(), packageCoverage: vi.fn(), publishCoverage: vi.fn(), activations: vi.fn(), packagePreview: vi.fn(), clinicalConfirmations: vi.fn(), activatePackage: vi.fn(), paymentMethods: vi.fn(), entry: vi.fn() } }));
function setup(section = 'beds') {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(<QueryClientProvider client={client}><MemoryRouter initialEntries={[`/hospital-owner/ipd-pricing/${section}`]}><Routes><Route path="/hospital-owner/ipd-pricing/:section" element={<IpdPricingPage />} /></Routes></MemoryRouter></QueryClientProvider>);
}
beforeEach(() => {
  vi.clearAllMocks();api.branches.mockResolvedValue([{ id: 'b1', name: 'Main branch' }]);
  api.catalog.mockResolvedValue({ items: [{ service_id: 'bed1', name: 'Bed A', code: 'A', inventory_status: 'AVAILABLE', pricing_status: 'PRICING_REQUIRED', category: 'GENERAL' }], totalElements: 1 });
  api.history.mockResolvedValue({ items: [], totalElements: 0 });api.publish.mockResolvedValue({ published: true });
  api.reconciliation.mockResolvedValue({ items: [{ id: 'a1', admission_number: 'ADM-1', status: 'ADMITTED' }], totalElements: 1 });
  api.packageCoverage.mockResolvedValue([]);api.publishCoverage.mockResolvedValue({});api.activations.mockResolvedValue([]);api.clinicalConfirmations.mockResolvedValue([]);
  api.packagePreview.mockResolvedValue({ price: null, postingBlockers: ['STRUCTURED_COVERAGE_VALIDATION_REQUIRED'], includedServices: [] });
  api.paymentMethods.mockResolvedValue({ items: [{ id: 'm1', name: 'Cash' }] });api.entry.mockResolvedValue({});
  api.ledger.mockResolvedValue({ items: [], unappliedDeposit: 500, payments: [{ id: 'pay1', amount: 100 }], refunds: [] });
  api.admissionReconciliation.mockResolvedValue({ bills: [{ id: 'bill1', bill_number: 'BL-1', status: 'ISSUED', outstanding_amount: 500 }], discrepancies: [], outstanding: 500 });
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
  it('keeps legacy package activation blocked until structured coverage is validated', async () => {
    api.catalog.mockResolvedValue({ items: [{ service_id: 'p1', name: 'Legacy package', branch_id: 'b1', branch_name: 'Main', definition_version_id: 'd1' }], totalElements: 1 });
    setup('packages');await screen.findByLabelText('Package to review');
    await within(screen.getByLabelText('Package to review')).findByRole('option', { name: /Legacy package/ });
    fireEvent.change(screen.getByLabelText('Package to review'), { target: { value: 'p1' } });
    await screen.findByRole('option', { name: /ADM-1/ });
    fireEvent.change(screen.getByLabelText('Admission for package preview'), { target: { value: 'a1' } });
    expect(await screen.findByText('STRUCTURED_COVERAGE_VALIDATION_REQUIRED')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Review activation' })).toBeDisabled();expect(api.activatePackage).not.toHaveBeenCalled();
  });
  it('publishes only explicit package flags and the selected definition version', async () => {
    api.catalog.mockResolvedValue({ items: [{ service_id: 'p1', name: 'Package', branch_id: 'b1', definition_version_id: 'd1' }], totalElements: 1 });
    setup('packages');await screen.findByLabelText('Package to review');
    await within(screen.getByLabelText('Package to review')).findByRole('option', { name: /^Package ·/ });
    fireEvent.change(screen.getByLabelText('Package to review'), { target: { value: 'p1' } });
    fireEvent.change(await screen.findByLabelText('Explicit admission-fee inclusion'), { target: { value: 'false' } });
    fireEvent.change(screen.getByLabelText('Include defined accommodation'), { target: { value: 'false' } });
    fireEvent.change(screen.getByLabelText('Allow eligible upgrade differential'), { target: { value: 'false' } });
    fireEvent.change(screen.getByLabelText('Coverage approval reference'), { target: { value: 'Explicit Owner review' } });
    fireEvent.click(screen.getByRole('button', { name: 'Publish validated coverage' }));
    await waitFor(() => expect(api.publishCoverage).toHaveBeenCalledWith(expect.objectContaining({ packageId: 'p1', definitionVersionId: 'd1', includesAdmissionFee: false, includesAccommodation: false, upgradesAllowed: false })));
  });
  it('reviews deposit application against an issued invoice before posting once', async () => {
    setup('deposits');await screen.findByRole('option', { name: /ADM-1/ });
    fireEvent.change(screen.getByLabelText('Admission'), { target: { value: 'a1' } });
    fireEvent.change(await screen.findByLabelText('Entry type'), { target: { value: 'DEPOSIT_APPLIED' } });
    fireEvent.change(screen.getByLabelText('Amount'), { target: { value: '100' } });
    fireEvent.change(screen.getByLabelText('Approval / collection reason'), { target: { value: 'Apply advance' } });
    await screen.findByRole('option', { name: /BL-1/ });
    fireEvent.change(screen.getByLabelText('Issued invoice'), { target: { value: 'bill1' } });
    fireEvent.change(screen.getByLabelText('Deposit payment method'), { target: { value: 'm1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Review financial entry' }));expect(api.entry).not.toHaveBeenCalled();
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm financial entry' }));
    await waitFor(() => expect(api.entry).toHaveBeenCalledWith('a1', expect.objectContaining({ type: 'DEPOSIT_APPLIED', amount: '100', billId: 'bill1', paymentMethodId: 'm1' })));
  });
});
