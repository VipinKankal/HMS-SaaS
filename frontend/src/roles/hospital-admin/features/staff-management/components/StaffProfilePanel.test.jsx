import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, cleanup, screen, fireEvent } from '@testing-library/react';

import { StaffProfilePanel } from './StaffProfilePanel';

afterEach(cleanup);

describe('StaffProfilePanel role icon', () => {
  it('offers activation email resend for pending staff', () => {
    const onResendInvitation = vi.fn();
    render(
      <StaffProfilePanel
        member={{
          firstName: 'Aniket',
          lastName: 'Kankal',
          role: 'Doctor',
          staffId: 'EMP-002',
          status: 'Active',
          accountStatus: 'Pending Activation',
        }}
        onClose={() => {}}
        onEdit={() => {}}
        onRemove={() => {}}
        onStatus={() => {}}
        onResendInvitation={onResendInvitation}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: /Resend activation email/i }));
    expect(onResendInvitation).toHaveBeenCalledTimes(1);
  });
  it('shows the receptionist icon for receptionist profiles', () => {
    const { container } = render(
      <StaffProfilePanel
        member={{
          firstName: 'Ha',
          lastName: 'Kale',
          role: 'Receptionist',
          staffId: 'EMP-001',
          status: 'Active',
        }}
        onClose={() => {}}
        onEdit={() => {}}
        onRemove={() => {}}
        onStatus={() => {}}
      />,
    );

    expect(container.querySelector('.staff-profile-title .lucide-clipboard-list')).not.toBeNull();
  });

  it('shows the hospital icon for Hospital Admin profiles', () => {
    const { container } = render(
      <StaffProfilePanel
        member={{
          firstName: 'Vishu',
          lastName: 'Kankal',
          role: 'Hospital Admin',
          staffId: 'HADM-001',
          status: 'Active',
        }}
        onClose={() => {}}
        onEdit={() => {}}
        onRemove={() => {}}
        onStatus={() => {}}
      />,
    );

    expect(container.querySelector('.staff-profile-title .lucide-building2')).not.toBeNull();
  });
});
