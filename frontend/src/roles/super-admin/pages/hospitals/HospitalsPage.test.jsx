import React from 'react';
import { MemoryRouter } from 'react-router-dom';
import { vi, it, expect, describe, afterEach, beforeEach } from 'vitest';
import { screen, render, waitFor, cleanup, fireEvent, waitForElementToBeRemoved } from '@testing-library/react';

import { HospitalsPage } from './HospitalsPage';
import { apiFetch } from '../../../../services/apiClient';

vi.mock('../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
// Decorative icon loading is unrelated to the delete workflow and outlives jsdom.
vi.mock('../../../../components/iconify', () => ({ Iconify: () => <span aria-hidden="true" /> }));

vi.mock('../../../../sections/user/view', () => ({
  UserView: ({ children, extraContent, data, onRemoveSelected }) => <>
    <button onClick={() => onRemoveSelected(data, () => {})}>Delete selected</button>
    {children}{extraContent}
  </>,
}));

const response = (body) => ({
  json: () => Promise.resolve(body),
  ok: true,
});

describe('HospitalsPage permanent deletion', () => {
  afterEach(() => cleanup());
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

  it('deletes selected hospitals after bulk confirmation', async () => {
    vi.mocked(apiFetch).mockReset();
    vi.mocked(apiFetch)
      .mockResolvedValueOnce(response({
        data: { content: [
          { id: 'hospital-1', name: 'Acme Hospital', city: 'Pune', status: 'ACTIVE' },
          { id: 'hospital-2', name: 'City Hospital', city: 'Pune', status: 'ACTIVE' },
        ] },
        meta: { totalItems: 2 },
      }))
      .mockResolvedValue(response({}));
    render(<HospitalsPage />, { wrapper: MemoryRouter });

    await screen.findByText('City Hospital');
    fireEvent.click(screen.getByRole('button', { name: 'Delete selected' }));
    expect(screen.getByText(/Selected hospitals: Acme Hospital, City Hospital/)).toBeTruthy();
    fireEvent.change(screen.getByLabelText('Hospital name'), { target: { value: 'DELETE 2' } });
    fireEvent.click(screen.getByRole('button', { name: 'Delete permanently' }));

    await waitForElementToBeRemoved(() => screen.queryByRole('dialog'));
    expect(apiFetch).toHaveBeenCalledWith('/api/v1/organizations/hospital-1', expect.objectContaining({ method: 'DELETE' }));
    expect(apiFetch).toHaveBeenCalledWith('/api/v1/organizations/hospital-2', expect.objectContaining({ method: 'DELETE' }));
  });

  it('filters archived hospitals through the popup menu', async () => {
    vi.mocked(apiFetch).mockReset();
    vi.mocked(apiFetch).mockResolvedValueOnce(response({
      data: { content: [
        { id: 'hospital-1', name: 'Active Hospital', city: 'Pune', status: 'ACTIVE' },
        { id: 'hospital-2', name: 'Archived Hospital', city: 'Pune', status: 'ARCHIVED' },
      ] },
      meta: { totalItems: 2 },
    }));
    render(<HospitalsPage />, { wrapper: MemoryRouter });

    await screen.findByText('Active Hospital');
    fireEvent.click(screen.getByRole('button', { name: 'Hospital status filter' }));
    fireEvent.click(screen.getByRole('menuitem', { name: 'Archived' }));

    expect(screen.getByText('Archived Hospital')).toBeTruthy();
    expect(screen.queryByText('Active Hospital')).toBeNull();
  });
});
