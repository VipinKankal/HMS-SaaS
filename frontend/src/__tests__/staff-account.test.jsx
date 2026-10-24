import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import OnboardingPage from '../roles/hospital-admin/onboarding/OnboardingPage';
import * as api from '../api/staff.api';
import { EMPTY_STAFF, PROFESSIONAL_FIELDS, STAFF_ROLES, staffPayload, validateStaff } from '../roles/hospital-admin/onboarding/staffForm';

vi.mock('../shared/hooks/useSession', () => ({ useSession: () => ({ selectedBranch: 'branch-a', branches: [{ id: 'branch-a', name: 'Main Branch' }], organization: { name: 'Test Hospital' } }) }));
vi.mock('../api/staff.api', () => ({ getStaffRoleOptions: vi.fn(), listDepartments: vi.fn(), listShiftDefinitions: vi.fn(), onboardStaff: vi.fn(), uploadStaffDocument: vi.fn(), resendStaffInvitation: vi.fn() }));
let client;
beforeEach(() => {
  vi.clearAllMocks();
  client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  api.getStaffRoleOptions.mockResolvedValue(Object.entries(STAFF_ROLES).map(([code, name]) => ({ code, name })));
  api.listDepartments.mockResolvedValue({ content: [{ id: 'dept-a', name: 'Finance' }] });
  api.listShiftDefinitions.mockResolvedValue([]);
  api.onboardStaff.mockResolvedValue({ staffId: 'staff-a', invitationId: 'invite-a', email: 'staff@example.test', roleCode: 'ACCOUNTANT', accountStatus: 'PENDING_ACTIVATION', invitationStatus: 'PENDING' });
});
function show() { return render(<MemoryRouter><QueryClientProvider client={client}><OnboardingPage /></QueryClientProvider></MemoryRouter>); }
async function personal(role = 'ACCOUNTANT') {
  await screen.findByRole('option', { name: STAFF_ROLES[role] });
  fireEvent.change(screen.getByLabelText(/Staff role/), { target: { value: role } });
  for (const [label, value] of [['First Name', '  Asha '], ['Last Name', 'Shah'], ['Email Address', 'Staff@Example.test'], ['Mobile Number', '+919876543210']]) {
    fireEvent.change(screen.getByLabelText(new RegExp(label)), { target: { value } });
  }
  fireEvent.click(screen.getByRole('button', { name: 'Next' }));
}
async function reviewAccount() {
  await personal();
  fireEvent.change(screen.getByRole('textbox', { name: /^Qualification/ }), { target: { value: 'BCom' } });
  fireEvent.change(screen.getByLabelText(/Designation/), { target: { value: 'Accountant' } });
  fireEvent.click(screen.getByRole('button', { name: 'Next' }));
  expect(screen.getByLabelText('Assigned Branch')).toHaveAttribute('readonly');
  fireEvent.click(screen.getByRole('button', { name: 'Next' }));
  fireEvent.change(screen.getByLabelText('Account Activation Method'), { target: { value: 'false' } });
  fireEvent.click(screen.getByRole('button', { name: 'Review Account' }));
}

describe('staff account wizard', () => {
  it('shows the five supported roles and blocks invalid personal details', async () => {
    show(); await screen.findByRole('option', { name: 'Radiologist' });
    expect(screen.getByRole('list', { name: 'Account creation steps' }).children).toHaveLength(4);
    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    expect(screen.getAllByText('This field is required.').length).toBeGreaterThan(0);
    expect(api.onboardStaff).not.toHaveBeenCalled();
  });
  it.each(Object.keys(STAFF_ROLES))('renders professional fields for %s', async (role) => {
    show(); await personal(role);
    for (const field of PROFESSIONAL_FIELDS[role]) expect(screen.getByLabelText(new RegExp(`^${field.label.replace(/[()]/g, '\\$&')}(?:\\s*\\*)?$`))).toBeInTheDocument();
    expect(screen.queryByLabelText(/Consultation fee/)).not.toBeInTheDocument();
  });
  it('reviews, saves with branch scope, and refreshes staff queries', async () => {
    show(); const invalidate = vi.spyOn(client, 'invalidateQueries'); await reviewAccount();
    expect(api.onboardStaff).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole('button', { name: 'Save and Invite Later' }));
    await screen.findByText('Staff account created');
    expect(api.onboardStaff).toHaveBeenCalledWith(expect.objectContaining({ branchId: 'branch-a', email: 'staff@example.test', firstName: 'Asha', sendInvitation: false, roleCode: 'ACCOUNTANT', requestKey: expect.any(String) }));
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['hospital-admin'] });
    expect(screen.getByText(/Invitation status: PENDING/)).toBeInTheDocument();
  });
  it('retains the request key on API failure and supports retry', async () => {
    api.onboardStaff.mockRejectedValueOnce(new Error('A user with this email already exists'));
    show(); await reviewAccount();
    fireEvent.click(screen.getByRole('button', { name: 'Save and Invite Later' }));
    await screen.findByRole('alert');
    expect(screen.getByRole('alert')).toHaveTextContent('already exists');
    fireEvent.click(screen.getByRole('button', { name: 'Save and Invite Later' }));
    await screen.findByText('Staff account created');
    expect(api.onboardStaff.mock.calls[0][0].requestKey).toBe(api.onboardStaff.mock.calls[1][0].requestKey);
  });
  it('disables submission while saving', async () => {
    let finish;
    api.onboardStaff.mockImplementation(() => new Promise((resolve) => { finish = resolve; }));
    show(); await reviewAccount(); fireEvent.click(screen.getByRole('button', { name: 'Save and Invite Later' }));
    await waitFor(() => expect(screen.getByRole('button', { name: /Saving/ })).toBeDisabled());
    finish({ staffId: 'a', invitationStatus: 'PENDING', warnings: [] });
    await screen.findByText('Staff account created');
  });
});

describe('staff validation and payload', () => {
  it('validates international phone, dates and clinical registration', () => {
    expect(validateStaff({ ...EMPTY_STAFF, phone: '123', professionalDetails: { dateOfBirth: '2999-01-01' } }, 0)).toMatchObject({ phone: expect.any(String), dateOfBirth: expect.any(String) });
    expect(validateStaff({ ...EMPTY_STAFF, roleCode: 'DOCTOR' }, 1)).toMatchObject({ registrationNumber: expect.any(String), medicalCouncil: expect.any(String) });
  });
  it('normalizes identity and excludes empty optional fields', () => {
    const payload = staffPayload({ ...EMPTY_STAFF, firstName: ' A ', lastName: ' B ', email: ' A@EXAMPLE.TEST ', phone: '+12345678', professionalDetails: { employmentType: 'FULL_TIME', experienceYears: '2', joiningDate: '' } }, 'branch', 'key', false);
    expect(payload.email).toBe('a@example.test'); expect(payload.professionalDetails.experienceYears).toBe(2);
    expect(payload.professionalDetails).not.toHaveProperty('joiningDate');
  });
});
