import React from 'react';
import { vi, it, expect, describe, afterEach, beforeEach } from 'vitest';
import { screen, render, waitFor, cleanup, fireEvent } from '@testing-library/react';

import { HospitalUrlControls } from './HospitalUrlPage';
import { apiFetch } from '../../../../../services/apiClient';

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../../../../../layouts/dashboard', () => ({ DashboardContent: ({ children }) => <div>{children}</div> }));
const response = (data, ok = true) => ({ ok, json: async () => data });

describe('Hospital URL controls', () => {
  beforeEach(() => vi.mocked(apiFetch).mockReset());
  afterEach(cleanup);

  it('preserves reservation on the existing URL page with server-derived authority', async () => {
    vi.mocked(apiFetch).mockResolvedValueOnce(response({}, false))
      .mockResolvedValueOnce(response({ data: { status: 'RESERVED' } }))
      .mockResolvedValueOnce(response({ data: { status: 'RESERVED', fullUrl: 'http://hospital.localhost:5173/login' } }))
      .mockResolvedValueOnce(response({ data: [] }));
    render(<HospitalUrlControls hospitalId="1" showHistory />);
    fireEvent.click(await screen.findByRole('button', { name: 'Reserve URL' }));
    fireEvent.change(await screen.findByLabelText(/Hospital slug/), { target: { value: 'hospital' } });
    fireEvent.submit(screen.getByLabelText(/Hospital slug/).closest('form'));
    await waitFor(() => expect(apiFetch).toHaveBeenCalledWith('/api/v1/super-admin/hospitals/1/url',
      expect.objectContaining({ method: 'POST', body: JSON.stringify({ urlSlug: 'hospital' }) })));
    await screen.findByText('http://hospital.localhost:5173/login');
  });

  it('explains the rename blocker without submitting a containing metadata form', async () => {
    vi.mocked(apiFetch).mockResolvedValue(response({ data: { status: 'ACTIVE', urlSlug: 'hospital' } }));
    const submit = vi.fn((event) => event.preventDefault());
    render(<form onSubmit={submit}><input aria-label="Hospital name" defaultValue="Unsaved name" /><HospitalUrlControls hospitalId="1" /></form>);
    fireEvent.click(await screen.findByRole('button', { name: 'Edit URL' }));
    expect(await screen.findByText(/retired slugs/)).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Close' }));
    expect(screen.getByLabelText('Hospital name').value).toBe('Unsaved name');
    expect(submit).not.toHaveBeenCalled();
    expect(apiFetch).toHaveBeenCalledTimes(1);
  });

  it('keeps unlock inside Lock URL and displays backend setup rejection', async () => {
    vi.mocked(apiFetch)
      .mockResolvedValueOnce(response({ data: { status: 'LOCKED', urlSlug: 'hospital' } }))
      .mockResolvedValueOnce(response({ error: { message: 'Main Branch setup required' } }, false));
    render(<HospitalUrlControls hospitalId="1" />);
    await screen.findByRole('button', { name: 'Lock URL' });
    expect(screen.queryByRole('button', { name: 'Unlock URL' })).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Lock URL' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Unlock URL' }));
    await waitFor(() => expect(apiFetch).toHaveBeenCalledWith('/api/v1/super-admin/hospitals/1/url/unlock', expect.objectContaining({ method: 'POST' })));
    expect((await screen.findAllByText('Main Branch setup required')).length).toBeGreaterThan(0);
  });
});
