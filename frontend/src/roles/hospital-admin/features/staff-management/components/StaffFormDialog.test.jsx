import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { StaffFormDialog } from './StaffFormDialog';
import { listIpdDepartments } from '../../clinical-config/services/ipdDepartmentApi';

vi.mock('../../clinical-config/services/ipdDepartmentApi', () => ({
  listIpdDepartments: vi.fn().mockResolvedValue([]),
}));

afterEach(cleanup);

const validStaff = {
  role: 'Doctor',
  firstName: 'Ava',
  middleName: '',
  lastName: 'Patel',
  email: 'ava.patel@example.test',
  mobile: '+91 98765 43210',
  gender: 'Female',
  dateOfBirth: '1983-04-18',
  joiningDate: '2020-06-15',
  employmentType: 'Full-time',
  residentialAddress: '18 Willow Lane, Northfield',
  professionalQualification: 'MBBS',
  specialization: 'Internal Medicine',
  registrationNumber: 'SAMPLE-MC-2048',
  registrationAuthority: 'City Medical Board',
  registrationJurisdiction: 'North District',
  designation: 'Consultant',
};

describe('StaffFormDialog', () => {
  it('loads active branch departments for profile assignment', async () => {
    listIpdDepartments.mockResolvedValue([
      { id: 'department-1', name: 'Cardiology', status: 'Active' },
      { id: 'department-2', name: 'Archived', status: 'Inactive' },
    ]);

    render(
      <StaffFormDialog existing={validStaff} onCancel={() => {}} onSave={vi.fn()} />,
    );

    expect(await screen.findByRole('option', { name: 'Cardiology' })).toBeTruthy();
    expect(screen.queryByRole('option', { name: 'Archived' })).toBeNull();
  });

  it('uses stacked section headers and keeps actions outside the scrolling content', () => {
    const { container } = render(
      <StaffFormDialog existing={validStaff} onCancel={() => {}} onSave={vi.fn()} />,
    );
    const sectionHeading = screen.getByText('Staff identity').closest('.staff-form-section-heading');
    const formShell = container.querySelector('.staff-form-shell');
    const scrollBody = formShell.querySelector('.staff-form-body');
    const footer = formShell.querySelector('.staff-dialog-footer');

    expect(sectionHeading.querySelector('.staff-form-section-icon svg')).toBeTruthy();
    expect(sectionHeading.querySelector('.staff-form-section-copy strong').textContent).toBe(
      'Staff identity',
    );
    expect(
      sectionHeading.querySelector('.staff-form-section-copy span').textContent,
    ).toBe('Personal and contact information');
    expect(scrollBody.contains(footer)).toBe(false);
  });

  it('advances to review when the form is submitted', () => {
    const { container } = render(
      <StaffFormDialog existing={validStaff} onCancel={() => {}} onSave={vi.fn()} />,
    );

    fireEvent.submit(container.querySelector('form'));

    expect(screen.getByRole('button', { name: 'Save changes' })).toBeTruthy();
    expect(
      container
        .querySelector('.staff-review-body')
        .contains(container.querySelector('.staff-review-shell .staff-dialog-footer')),
    ).toBe(false);
  });

  it('accepts a 10-digit Indian mobile number without spaces', () => {
    const { container } = render(
      <StaffFormDialog
        existing={{ ...validStaff, mobile: '+919876543210' }}
        onCancel={() => {}}
        onSave={vi.fn()}
      />,
    );

    fireEvent.submit(container.querySelector('form'));

    expect(screen.getByRole('button', { name: 'Save changes' })).toBeTruthy();
  });

  it.each(['+1 202 555 0148', '+91 58765 43210', '+91 98765 4321'])(
    'rejects invalid Indian mobile number %s',
    (mobile) => {
      const { container } = render(
        <StaffFormDialog
          existing={{ ...validStaff, mobile }}
          onCancel={() => {}}
          onSave={vi.fn()}
        />,
      );

      fireEvent.submit(container.querySelector('form'));

      expect(screen.getByRole('alert').textContent).toContain('Indian mobile number');
    },
  );

  it('closes on Escape when a save is not in progress', () => {
    const onCancel = vi.fn();
    render(<StaffFormDialog existing={validStaff} onCancel={onCancel} onSave={vi.fn()} />);

    fireEvent.keyDown(screen.getByRole('dialog'), { key: 'Escape' });

    expect(onCancel).toHaveBeenCalledTimes(1);
  });

  it.each([
    ['Doctor', 'Medical credentials', 'Medical registration number'],
    ['Receptionist', 'Front desk assignment', 'Desk assignment'],
    ['Lab staff', 'Laboratory information', 'Laboratory section'],
    ['Radiology staff', 'Radiology information', 'Modality expertise'],
  ])('keeps the %s section and fields', (role, sectionTitle, fieldLabel) => {
    render(
      <StaffFormDialog
        existing={{ ...validStaff, role }}
        onCancel={() => {}}
        onSave={vi.fn()}
      />,
    );

    expect(screen.getByText(sectionTitle)).toBeTruthy();
    expect(screen.getByText(fieldLabel)).toBeTruthy();
  });
});
