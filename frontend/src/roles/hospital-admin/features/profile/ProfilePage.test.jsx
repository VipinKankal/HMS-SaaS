import userEvent from '@testing-library/user-event';
import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, waitFor } from '@testing-library/react';

import { HospitalAdminProfile } from './ProfilePage';

const profile = {
  accountId: 'account-1',
  fullName: 'Hospital Admin',
  email: 'admin@example.com',
  mobile: '9876543210',
  gender: 'Female',
  residentialAddress: 'Main Road',
  emergencyContact: '9876543211',
  designation: 'Administrator',
  employmentType: 'Full-time',
  preferredLanguage: 'English',
  timeZone: 'Asia/Kolkata',
  dateFormat: 'DD/MM/YYYY',
  role: 'Hospital Admin',
  photoUrl: '',
};

describe('Hospital Admin profile', () => {
  afterEach(() => cleanup());

  it('persists edited profile fields through the supplied API callback', async () => {
    const user = userEvent.setup();
    const onSave = vi.fn(async (changes) => ({ ...profile, ...changes }));

    render(<HospitalAdminProfile profile={profile} onSave={onSave} />);

    await user.click(screen.getByRole('button', { name: 'Edit' }));
    await user.clear(screen.getByLabelText('Full Name'));
    await user.type(screen.getByLabelText('Full Name'), 'New Hospital Admin');
    await user.click(screen.getByRole('button', { name: 'Save Changes' }));

    await waitFor(() => {
      expect(onSave).toHaveBeenCalledWith(expect.objectContaining({
        fullName: 'New Hospital Admin',
        email: 'admin@example.com',
      }));
    });
    expect(await screen.findByText('Changes saved to your account.')).toBeTruthy();
  });

  it('changes the password through the supplied API callback', async () => {
    const user = userEvent.setup();
    const onChangePassword = vi.fn().mockResolvedValue(undefined);

    render(
      <HospitalAdminProfile
        profile={profile}
        onChangePassword={onChangePassword}
      />
    );

    await user.click(screen.getByRole('button', { name: 'Security' }));
    await user.type(screen.getByLabelText('Current Password'), 'old-password');
    await user.type(screen.getByLabelText('New Password'), 'new-password');
    await user.type(screen.getByLabelText('Confirm New Password'), 'new-password');
    await user.click(screen.getByRole('button', { name: 'Change Password' }));

    await waitFor(() => {
      expect(onChangePassword).toHaveBeenCalledWith({
        currentPassword: 'old-password',
        newPassword: 'new-password',
      });
    });
    expect(await screen.findByText('Password changed successfully.')).toBeTruthy();
  });
});
