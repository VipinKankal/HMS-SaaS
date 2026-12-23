import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { OwnerSetupPasswordPage } from './owner-setup-password';

const { apiFetch } = vi.hoisted(() => ({ apiFetch: vi.fn() }));
vi.mock('../services/apiClient', () => ({ apiFetch }));

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

function renderOwnerSetup() {
  render(
    <MemoryRouter initialEntries={['/accept-invitation?token=sample-token&type=owner']}>
      <OwnerSetupPasswordPage />
    </MemoryRouter>,
  );
}

async function submitValidPassword() {
  expect(await screen.findByDisplayValue('owner@example.com')).toBeTruthy();
  const [, , password, confirmPassword] = document.querySelectorAll('input');
  fireEvent.change(password, {
    target: { value: 'Regression-password-123' },
  });
  fireEvent.change(confirmPassword, {
    target: { value: 'Regression-password-123' },
  });
  fireEvent.click(screen.getByRole('button', { name: 'Set Password' }));
}

describe('owner invitation password setup', () => {
  const validInvitation = {
    data: {
      valid: true,
      roleCode: 'HOSPITAL_OWNER',
      ownerName: 'Owner Example',
      email: 'owner@example.com',
    },
  };

  it('shows nested API errors when accepting an invitation', async () => {
    apiFetch
      .mockResolvedValueOnce({ ok: true, json: async () => validInvitation })
      .mockResolvedValueOnce({
        ok: false,
        json: async () => ({
          success: false,
          error: { message: 'Invitation can no longer be accepted' },
          message: 'Fallback message',
        }),
      });

    renderOwnerSetup();
    await submitValidPassword();

    expect(await screen.findByText('Invitation can no longer be accepted')).toBeTruthy();
    expect(screen.queryByText('Owner Account Activated')).toBeNull();
  });

  it('rejects a 2xx response with success false', async () => {
    apiFetch
      .mockResolvedValueOnce({ ok: true, json: async () => validInvitation })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          success: false,
          error: { message: 'Invitation was rejected' },
        }),
      });

    renderOwnerSetup();
    await submitValidPassword();

    expect(await screen.findByText('Invitation was rejected')).toBeTruthy();
    expect(screen.queryByText('Owner Account Activated')).toBeNull();
  });
});
