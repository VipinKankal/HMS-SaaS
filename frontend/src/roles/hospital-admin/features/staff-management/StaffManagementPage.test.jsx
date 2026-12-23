import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { StaffManagement } from './StaffManagementPage';
import {
  getStaffProfile,
  getStaffDirectory,
  resendStaffInvitation,
  sendStaffPasswordReset,
} from './services/staffApi';

vi.mock('./services/staffApi', () => ({
  createStaff: vi.fn(),
  removeStaff: vi.fn(),
  updateStaff: vi.fn(),
  getStaffProfile: vi.fn(),
  getStaffDirectory: vi.fn(),
  resendStaffInvitation: vi.fn(),
  sendStaffPasswordReset: vi.fn(),
  changeStaffEmploymentStatus: vi.fn(),
}));

describe('StaffManagement access actions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    getStaffDirectory.mockResolvedValue({
      content: [{
        id: 'staff-id',
        staffId: 'EMP-001',
        firstName: 'Ava',
        lastName: 'Stone',
        email: 'ava@example.test',
        mobile: '+12025550112',
        role: 'Doctor',
        status: 'Active',
        accountStatus: 'Pending Activation',
        invitationStatus: 'EXPIRED',
      }],
      totalPages: 1,
      totalElements: 1,
    });
    getStaffProfile.mockResolvedValue({
      id: 'staff-id',
      staffId: 'EMP-001',
      firstName: 'Ava',
      lastName: 'Stone',
      email: 'ava@example.test',
      mobile: '+12025550112',
      role: 'Doctor',
      status: 'Active',
      accountStatus: 'Pending Activation',
      invitationStatus: 'EXPIRED',
    });
  });

  afterEach(cleanup);

  it('shows backend resend errors inline and in an error toast', async () => {
    const error = Object.assign(new Error('This staff account cannot be re-invited.'), {
      code: 'STAFF_ACCOUNT_ALREADY_ACTIVATED',
      status: 409,
    });
    resendStaffInvitation.mockRejectedValue(error);

    render(<StaffManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'View profile' }));
    fireEvent.click(await screen.findByRole('button', { name: /Resend activation email/i }));

    await waitFor(() => {
      expect(document.querySelector('.staff-profile-drawer .form-error')).toHaveTextContent(
        'This staff account cannot be re-invited.'
      );
    });
    expect(document.querySelector('.toast-message')).toHaveClass('toast-error');
    expect(document.querySelector('.toast-message')).not.toHaveClass('toast-success');
    await waitFor(() => expect(getStaffDirectory).toHaveBeenCalledTimes(1));
    expect(getStaffProfile).toHaveBeenCalledTimes(1);
  });

  it('shows success feedback when a pending activation invitation is resent', async () => {
    resendStaffInvitation.mockResolvedValue({});
    render(<StaffManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'View profile' }));
    fireEvent.click(await screen.findByRole('button', { name: /Resend activation email/i }));

    expect(await screen.findByText('Staff activation invitation sent.')).toBeInTheDocument();
    expect(document.querySelector('.toast-message')).not.toHaveClass('toast-error');
    expect(sendStaffPasswordReset).not.toHaveBeenCalled();
  });

  it('shows password reset instead of activation resend for an active account', async () => {
    getStaffDirectory.mockResolvedValue({
      content: [{ id: 'staff-id', staffId: 'EMP-001', firstName: 'Ava', lastName: 'Stone',
        email: 'ava@example.test', mobile: '+12025550112', role: 'Doctor', status: 'Active',
        accountStatus: 'Active' }],
      totalPages: 1,
      totalElements: 1,
    });
    getStaffProfile.mockResolvedValue({
      id: 'staff-id', staffId: 'EMP-001', firstName: 'Ava', lastName: 'Stone',
      email: 'ava@example.test', mobile: '+12025550112', role: 'Doctor', status: 'Active',
      accountStatus: 'Active',
    });
    sendStaffPasswordReset.mockResolvedValue({});

    render(<StaffManagement />);
    fireEvent.click(await screen.findByRole('button', { name: 'View profile' }));

    expect(await screen.findByRole('button', { name: /Send password reset/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Resend activation email/i })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Send password reset/i }));
    expect(await screen.findByText('Password reset email sent.')).toBeInTheDocument();
    expect(sendStaffPasswordReset).toHaveBeenCalledWith('staff-id');
    expect(resendStaffInvitation).not.toHaveBeenCalled();
  });
});
