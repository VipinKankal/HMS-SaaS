import React from 'react';
import { MemoryRouter } from 'react-router-dom';
import { apiFetch } from 'src/services/apiClient';
import { vi, it, expect, describe, beforeEach } from 'vitest';
import { screen, render, waitFor, fireEvent, waitForElementToBeRemoved } from '@testing-library/react';

import { HospitalsPage } from './HospitalsPage';

vi.mock('src/services/apiClient', () => ({ apiFetch: vi.fn() }));
// Decorative icon loading is unrelated to the delete workflow and outlives jsdom.
vi.mock('src/components/iconify', () => ({ Iconify: () => <span aria-hidden="true" /> }));

vi.mock('src/sections/user/view', () => ({
  UserView: ({ children, extraContent }) => <>{children}{extraContent}</>,
}));

const response = (body) => ({
  json: () => Promise.resolve(body),
  ok: true,
});

describe('HospitalsPage permanent deletion', () => {
  beforeEach(() => {
    vi.mocked(apiFetch)
      .mockResolvedValueOnce(response({
        data: { content: [{ id: 'hospital-1', name: 'Acme Hospital', city: 'Pune', status: 'ACTIVE' }] },
        meta: { totalItems: 1 },
      }))
      .mockResolvedValueOnce(response({}));
  });

  it('sends the exact selected hospital name to the supported delete endpoint', async () => {
    render(<HospitalsPage />, { wrapper: MemoryRouter });

    await screen.findByText('Acme Hospital');
    fireEvent.click(screen.getAllByLabelText('Delete permanently')[0]);
    fireEvent.change(screen.getByLabelText('Hospital name'), { target: { value: 'Acme Hospital' } });
    fireEvent.click(screen.getByRole('button', { name: 'Delete permanently' }));

    await waitForElementToBeRemoved(() => screen.queryByRole('dialog'));
    await waitFor(() => expect(apiFetch).toHaveBeenLastCalledWith(
      '/api/v1/organizations/hospital-1',
      expect.objectContaining({
        body: JSON.stringify({ organizationName: 'Acme Hospital' }),
        method: 'DELETE',
      })
    ));
    expect(screen.queryByText('Acme Hospital')).toBeNull();
  });
});
