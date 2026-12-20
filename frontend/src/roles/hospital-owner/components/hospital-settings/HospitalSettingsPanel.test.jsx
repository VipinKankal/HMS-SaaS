import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

const { apiFetch } = vi.hoisted(() => ({ apiFetch: vi.fn() }));
vi.mock('../../../../services/apiClient', () => ({ apiFetch }));

import HospitalSettingsPanel from './HospitalSettingsPanel';

beforeEach(() => {
  apiFetch.mockResolvedValue({
    ok: true,
    json: async () => ({
      success: true,
      data: {
        id: 'setting-1',
        organizationId: 'org-1',
        hospitalName: 'Gajanan Hospital',
        legalName: 'Gajanan Hospital Pvt Ltd',
        logoUrl: '',
        defaultLanguage: 'en',
        timezone: 'Asia/Kolkata',
        currencyCode: 'INR',
        dateFormat: 'dd-MM-yyyy',
        timeFormat: 'HH:mm',
        ipdPartialGraceMinutes: 120,
      },
    }),
  });
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('HospitalSettingsPanel', () => {
  it('loads and saves the IPD partial grace value', async () => {
    render(<HospitalSettingsPanel organizationId="org-1" />);

    const input = await screen.findByLabelText('IPD partial billing grace');
    expect(input.value).toBe('120');

    fireEvent.change(input, { target: { value: '60' } });
    expect(screen.getByText(/Partial-period bed charges up to 60 minutes/)).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Save settings' }));

    await waitFor(() =>
      expect(apiFetch).toHaveBeenCalledWith(
        '/api/v1/organizations/org-1/settings',
        expect.objectContaining({ method: 'PUT' })
      )
    );
    expect(JSON.parse(apiFetch.mock.calls[1][1].body).ipdPartialGraceMinutes).toBe(60);
  });

  it('rejects grace values outside 0 to 1440', async () => {
    render(<HospitalSettingsPanel organizationId="org-1" />);

    const input = await screen.findByLabelText('IPD partial billing grace');
    fireEvent.change(input, { target: { value: '1441' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save settings' }));

    expect((await screen.findByRole('alert')).textContent).toContain('0 to 1440 minutes');
  });
});
