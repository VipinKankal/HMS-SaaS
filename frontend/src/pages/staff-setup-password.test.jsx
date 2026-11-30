import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { StaffSetupPasswordPage } from './staff-setup-password';

const { apiFetch } = vi.hoisted(() => ({ apiFetch: vi.fn() }));
vi.mock('../services/apiClient', () => ({ apiFetch }));

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe('staff invitation password setup', () => {
  it('validates the staff invitation and accepts it with the chosen password', async () => {
    apiFetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          data: {
            valid: true,
            email: 'staff@example.com',
            organizationName: 'Example Hospital',
            roleCode: 'RECEPTIONIST',
          },
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({ success: true }),
      });

    render(
      <MemoryRouter initialEntries={['/accept-invitation?token=sample-token&type=staff']}>
        <StaffSetupPasswordPage />
      </MemoryRouter>,
    );

    expect(await screen.findByDisplayValue('staff@example.com')).toBeTruthy();
    fireEvent.change(screen.getByLabelText(/Enter Password/), {
      target: { value: 'Regression-password-123' },
    });
    fireEvent.change(screen.getByLabelText(/Confirm Password/), {
      target: { value: 'Regression-password-123' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Set Password' }));

    expect(await screen.findByText('Your staff account is ready.')).toBeTruthy();
    expect(apiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/staff/invitations/validate?token=sample-token',
    );
    expect(apiFetch).toHaveBeenNthCalledWith(2, '/api/v1/staff/invitations/accept', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token: 'sample-token', password: 'Regression-password-123' }),
    });
  });

  it('shows a validation error without rendering the password fields', async () => {
    apiFetch.mockResolvedValue({
      ok: false,
      json: async () => ({
        success: false,
        error: { code: 'INVITATION_NOT_FOUND', message: 'Invitation not found' },
      }),
    });

    render(
      <MemoryRouter initialEntries={['/accept-invitation?token=sample-token&type=staff']}>
        <StaffSetupPasswordPage />
      </MemoryRouter>,
    );

    expect(await screen.findByText('Invitation not found')).toBeTruthy();
    expect(screen.queryByLabelText('Enter Password')).toBeNull();
  });
});
