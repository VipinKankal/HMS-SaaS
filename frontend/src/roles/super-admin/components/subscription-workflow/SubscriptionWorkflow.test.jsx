import React from 'react';
import { MemoryRouter } from 'react-router-dom';
import { apiFetch } from 'src/services/apiClient';
import { vi, it, expect, describe, beforeEach } from 'vitest';
import { screen, render, waitFor, cleanup, fireEvent } from '@testing-library/react';

import { FormPage, CustomerPage } from './SubscriptionWorkflow';

vi.mock('src/services/apiClient', () => ({ apiFetch: vi.fn() }));

vi.mock('src/layouts/dashboard', () => ({
  DashboardContent: ({ children }) => children,
}));

vi.mock('src/roles/super-admin/components/SubscriptionTabs', () => ({
  SubscriptionTabs: () => null,
}));

describe('CustomerPage subscription table states', () => {
  beforeEach(() => {
    vi.mocked(apiFetch).mockReset();
  });

  it('shows loading, then a retryable API error instead of an empty table', async () => {
    let rejectRequest;
    vi.mocked(apiFetch).mockImplementationOnce(
      () => new Promise((_, reject) => {
        rejectRequest = reject;
      })
    );
    vi.mocked(apiFetch).mockImplementationOnce(() => new Promise(() => {}));

    render(<CustomerPage />, { wrapper: MemoryRouter });

    expect(screen.getByText('Loading subscriptions...')).toBeTruthy();
    rejectRequest(new Error('Subscriptions service is unavailable.'));

    await screen.findByText('Subscriptions service is unavailable.');
    expect(screen.queryByText('No subscriptions found.')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    await waitFor(() => expect(apiFetch).toHaveBeenCalledTimes(2));
    expect(screen.getByText('Loading subscriptions...')).toBeTruthy();
  });

  it('keeps the subscription visible and reports a failed cancel response', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    vi.mocked(apiFetch).mockImplementation((path) => {
      if (path === '/api/v1/subscriptions?size=100') {
        return Promise.resolve({
          ok: true,
          json: async () => ({ data: { content: [{ id: 'sub-1', organizationId: 'org-1', branchId: 'branch-1', planId: 'plan-1', status: 'ACTIVE' }] } }),
        });
      }
      return Promise.resolve({
        ok: false,
        json: async () => ({ message: 'Cancellation was rejected.' }),
      });
    });

    render(<CustomerPage />, { wrapper: MemoryRouter });

    expect(await screen.findByText('sub-1')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    await waitFor(() => expect(screen.getByText('Cancellation was rejected.')).toBeTruthy());
    expect(screen.getByText('sub-1')).toBeTruthy();
  });

  it('blocks an add-on custom duration below the backend minimum', async () => {
    cleanup();
    render(
      <MemoryRouter initialEntries={["/super-admin/plans/add-ons/create"]}>
        <FormPage addOn />
      </MemoryRouter>
    );

    fireEvent.change(screen.getByRole('textbox', { name: /Add-on Name/ }), { target: { value: 'Extra visits' } });
    fireEvent.change(screen.getByRole('spinbutton', { name: /Price/ }), { target: { value: '0' } });
    fireEvent.change(screen.getByRole('textbox', { name: 'Entitlement' }), { target: { value: 'Visits' } });
    fireEvent.mouseDown(screen.getByRole('combobox', { name: 'Billing Cycle' }));
    fireEvent.click(screen.getByRole('option', { name: 'CUSTOM' }));
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Duration (Months)' }), { target: { value: '0' } });
    fireEvent.click(screen.getByRole('button', { name: 'Create Add-on' }));

    expect(await screen.findByText('Duration must be between 1 and a valid limit.')).toBeTruthy();
    expect(apiFetch).not.toHaveBeenCalled();
  });
});
