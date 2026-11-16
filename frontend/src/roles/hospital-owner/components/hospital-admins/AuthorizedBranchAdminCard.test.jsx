import { it, expect, afterEach } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';

import { AuthorizedBranchAdminCard } from './AuthorizedBranchAdminCard';

afterEach(cleanup);

const hospital = { hospitalName: 'Acme Hospital' };
const branch = { branchId: 'branch-1', name: 'Main Branch', invitationEligible: false };

it('explains why the owner cannot invite an admin before approval', () => {
  render(<AuthorizedBranchAdminCard hospital={hospital} branch={branch} />);
  expect(screen.getByText('Hospital Admin invitation will be available after Super Admin approval.')).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Invite Hospital Admin' })).toBeNull();
});

it('shows the admin invitation action after approval', () => {
  render(<AuthorizedBranchAdminCard hospital={hospital} branch={{ ...branch, invitationEligible: true }} />);
  expect(screen.getByRole('button', { name: 'Invite Hospital Admin' })).toBeTruthy();
});
