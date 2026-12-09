import { it, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import OwnerStaffManagement from './OwnerStaffManagement';

afterEach(cleanup);

const branches = [
  { id: 'branch-main', name: 'Main Branch' },
  { id: 'branch-west', name: 'Westside Branch' },
];

const staffMembers = [
  {
    id: 'staff-ananya',
    employeeCode: 'STF-201',
    firstName: 'Ananya',
    lastName: 'Rao',
    roleCodes: ['RECEPTIONIST'],
    branchIds: ['branch-main'],
    employmentStatus: 'ACTIVE',
  },
  {
    id: 'staff-meera',
    employeeCode: 'STF-202',
    firstName: 'Meera',
    lastName: 'Iyer',
    roleCodes: ['NURSE'],
    branchIds: ['branch-main'],
    employmentStatus: 'ACTIVE',
  },
  {
    id: 'staff-neha',
    employeeCode: 'STF-204',
    firstName: 'Neha',
    lastName: 'Kulkarni',
    roleCodes: ['RADIOLOGY_STAFF'],
    branchIds: ['branch-main'],
    employmentStatus: 'ON_LEAVE',
  },
  {
    id: 'staff-rohan',
    employeeCode: 'STF-205',
    firstName: 'Rohan',
    lastName: 'Desai',
    roleCodes: ['PHARMACIST'],
    branchIds: ['branch-west'],
    employmentStatus: 'ACTIVE',
  },
];

function renderStaffDirectory() {
  render(
    <OwnerStaffManagement
      branch="Main Branch"
      branches={branches}
      liveStaff={staffMembers}
    />
  );
}

describe('OwnerStaffManagement filters', () => {
  it('shows loading and API error states instead of a false empty directory', () => {
    const { rerender } = render(
      <OwnerStaffManagement branch="Main Branch" branches={branches} liveLoading />
    );
    expect(screen.getByRole('status').textContent).toContain('Loading staff directory');
    expect(screen.queryByText('No staff found')).toBeNull();

    rerender(
      <OwnerStaffManagement
        branch="Main Branch"
        branches={branches}
        error="Missing required permission: USER_VIEW"
      />
    );
    expect(screen.getByRole('alert').textContent).toContain('Missing required permission: USER_VIEW');
    expect(screen.queryByText('No staff found')).toBeNull();
  });

  it('filters staff by branch from the popup menu', async () => {
    renderStaffDirectory();

    expect(screen.getByText('Rohan Desai')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Filter staff by branch' }));
    fireEvent.click(await screen.findByRole('menuitem', { name: 'Westside Branch' }));

    expect(screen.getByText('Rohan Desai')).toBeTruthy();
    expect(screen.queryByText('Ananya Rao')).toBeNull();
  });

  it('filters staff by role and status from popup menus', async () => {
    renderStaffDirectory();

    expect(screen.getByText('Ananya Rao')).toBeTruthy();
    expect(screen.getByText('Meera Iyer')).toBeTruthy();

    fireEvent.click(screen.getByRole('button', { name: 'Filter staff by role' }));
    fireEvent.click(await screen.findByRole('menuitem', { name: 'Receptionist' }));

    expect(screen.getByText('Ananya Rao')).toBeTruthy();
    expect(screen.queryByText('Meera Iyer')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Filter staff by role' }));
    fireEvent.click(await screen.findByRole('menuitem', { name: 'All roles' }));
    fireEvent.click(screen.getByRole('button', { name: 'Filter staff by status' }));
    fireEvent.click(await screen.findByRole('menuitem', { name: 'Inactive' }));

    expect(screen.getByText('Neha Kulkarni')).toBeTruthy();
    expect(screen.queryByText('Ananya Rao')).toBeNull();
  });
});
