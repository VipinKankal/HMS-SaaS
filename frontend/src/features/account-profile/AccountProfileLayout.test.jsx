import userEvent from '@testing-library/user-event';
import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, waitFor } from '@testing-library/react';

import { AccountProfileLayout } from './layouts/AccountProfileLayout';
import { getProfileFieldPermissions } from './utils/profileFieldPermissions';
import { PersonalInformation } from './sections/personal/PersonalInformation';
import { ContactInformation } from './sections/contact/ContactInformation';
import { EmploymentInformation } from './sections/employment/EmploymentInformation';
import { HospitalBranchInformation } from './sections/hospital-branch/HospitalBranchInformation';
import { OwnershipInformation } from './sections/ownership/OwnershipInformation';
import { AccountInformation } from './sections/account/AccountInformation';
import { SecuritySettings } from './sections/security/SecuritySettings';
import { ProfilePreferences } from './sections/preferences/ProfilePreferences';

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

    render(<AccountProfileLayout profile={profile} onSave={onSave} role="HOSPITAL_ADMIN" />);
    expect(screen.queryByText('Profile completion')).toBeNull();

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
      <AccountProfileLayout
        profile={profile}
        onChangePassword={onChangePassword}
        role="HOSPITAL_ADMIN"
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

describe('Hospital profile role configuration', () => {
  afterEach(() => cleanup());

  it('shows ownership for owners and no staff-only hospital fields', () => {
    const permissions = getProfileFieldPermissions('HOSPITAL_OWNER');
    expect(permissions.allowedSections).toContain('ownership');
    expect(permissions.allowedSections).not.toContain('employment');

    render(
      <AccountProfileLayout
        profile={{ ...profile, role: 'Hospital Owner', hospitalName: 'Care Hospital', organizationStatus: 'Active' }}
        role="HOSPITAL_OWNER"
        roleName="Hospital Owner"
        allowedSections={permissions.allowedSections}
        editableFieldsBySection={permissions.editableFieldsBySection}
        initialSection="ownership"
      />
    );
    expect(screen.getByRole('heading', { name: 'Ownership Information' })).toBeTruthy();
  });

  it('restricts employment editing for non-admin roles', () => {
    for (const role of ['RECEPTIONIST', 'DOCTOR', 'LABORATORY_STAFF', 'RADIOLOGY_STAFF']) {
      const permissions = getProfileFieldPermissions(role);
      expect(permissions.allowedSections).toContain('employment');
      expect(permissions.editableFieldsBySection.employment).toBeUndefined();
    }
  });

  it('allows Hospital Admin employment editing', () => {
    expect(getProfileFieldPermissions('HOSPITAL_ADMIN').editableFieldsBySection.employment)
      .toEqual(['designation', 'employmentType', 'joiningDate']);
  });
});

describe('Account Profile section components', () => {
  afterEach(() => cleanup());

  it('renders personal, contact and employment sections', () => {
    const onChange = vi.fn();
    const { rerender } = render(
      <PersonalInformation profile={profile} draft={profile} editing={false} editableFields={[]} onChange={onChange} showPhotoActions />
    );
    expect(screen.getAllByText('Hospital Admin').length).toBeGreaterThan(0);
    rerender(<ContactInformation draft={profile} editing={false} editableFields={[]} onChange={onChange} />);
    expect(screen.getByText('Email Address')).toBeTruthy();
    rerender(<EmploymentInformation draft={profile} editing={false} editableFields={[]} onChange={onChange} />);
    expect(screen.getByText('Designation')).toBeTruthy();
  });

  it('renders hospital, ownership and account sections', () => {
    const ownerProfile = { ...profile, hospitalName: 'Care Hospital', hospitalId: 'HOS-1', organizationStatus: 'Active', ownerName: 'Owner Name', ownerEmail: 'owner@example.com', ownerMobile: '9876543210' };
    const { rerender } = render(<HospitalBranchInformation profile={ownerProfile} role="HOSPITAL_OWNER" />);
    expect(screen.getByText('Hospital Name')).toBeTruthy();
    rerender(<OwnershipInformation profile={ownerProfile} role="HOSPITAL_OWNER" />);
    expect(screen.getByText('Organization Code')).toBeTruthy();
    expect(screen.getByText('owner@example.com')).toBeTruthy();
    rerender(<AccountInformation profile={ownerProfile} />);
    expect(screen.getByText('Account Status')).toBeTruthy();
  });

  it('renders security and preferences with existing actions', async () => {
    const user = userEvent.setup();
    const onChangePassword = vi.fn().mockResolvedValue(undefined);
    const { rerender } = render(<SecuritySettings onChangePassword={onChangePassword} />);
    await user.type(screen.getByLabelText('Current Password'), 'old-password');
    await user.type(screen.getByLabelText('New Password'), 'new-password');
    await user.type(screen.getByLabelText('Confirm New Password'), 'new-password');
    await user.click(screen.getByRole('button', { name: 'Change Password' }));
    await waitFor(() => expect(onChangePassword).toHaveBeenCalled());

    rerender(<ProfilePreferences draft={profile} editing={false} editableFields={[]} onChange={vi.fn()} />);
    expect(screen.getByText('Preferred Language')).toBeTruthy();
  });
});
