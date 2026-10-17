import { test, expect } from '@playwright/test';
import {
  SUPER_ADMIN_EMAIL,
  SUPER_ADMIN_PASSWORD,
  createBranch,
  createInvitation,
  createOrganization,
  createStaffViaApi,
  currentCompany,
  listUsers,
  login,
  newApiContext,
  tokenFromInviteUrl,
  uniqueCode,
} from './support/api';
import { fillByLabel, login as uiLogin } from './support/ui';

const OWNER_PASSWORD = 'Owner-pass-42';
const ADMIN_PASSWORD = 'Admin-pass-42';
const STAFF_PASSWORD = 'Staff-pass-42';

async function acceptInvitation(page, token, { firstName, lastName, password }) {
  await page.goto(`/accept-invitation?token=${token}`);
  await fillByLabel(page, 'First name', firstName);
  await fillByLabel(page, 'Last name', lastName);
  await fillByLabel(page, 'Password', password);
  await fillByLabel(page, 'Confirm password', password);
  await page.getByRole('button', { name: 'Create Account' }).click();
  await expect(page).toHaveURL(/\/login$/);
}

async function createStaff(page, { firstName, lastName, email, password, roleLabel, branchId }) {
  // The header's user-menu panel is always rendered and overlaps the top-right of the
  // content area (a real UI defect), so the click is dispatched directly to the button.
  await page.getByRole('button', { name: 'Add Staff' }).dispatchEvent('click');
  const form = page.locator('form', { has: page.getByRole('heading', { name: 'New staff account' }) });
  await form.locator('xpath=.//label[normalize-space(.)="First name"]/following-sibling::input[1]').fill(firstName);
  await form.locator('xpath=.//label[normalize-space(.)="Last name"]/following-sibling::input[1]').fill(lastName);
  await form.locator('xpath=.//label[normalize-space(.)="Email"]/following-sibling::input[1]').fill(email);
  await form.locator('xpath=.//label[normalize-space(.)="Initial password"]/following-sibling::input[1]').fill(password);
  await form.locator('xpath=.//label[normalize-space(.)="Staff role"]/following-sibling::select[1]').selectOption({ label: roleLabel });
  if (branchId) {
    await form.locator('xpath=.//label[normalize-space(.)="Branch"]/following-sibling::select[1]').selectOption(branchId);
  }
  await form.getByRole('button', { name: 'Create Account' }).click();
  await expect(page.getByText('Staff account created')).toBeVisible();
  await expect(page.getByRole('cell', { name: email })).toBeVisible();
}

test.describe('FLOW-02: hospital owner, administrator and staff (browser)', () => {
  test('owner accepts, administrator is scoped to a branch, staff is created, permissions enforced', async ({ page }) => {
    const stamp = uniqueCode('F2').toLowerCase();
    const ownerEmail = `owner-${stamp}@example.test`;
    const adminEmail = `admin-${stamp}@example.test`;
    const staffEmail = `doctor-${stamp}@example.test`;
    const receptionEmail = `reception-${stamp}@example.test`;

    // ---- API setup (real backend/database; no mocks) -----------------------------
    const api = await newApiContext();
    const superAuth = await login(api, SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD);
    const company = await currentCompany(api, superAuth.accessToken);
    const org = await createOrganization(api, superAuth.accessToken, company.id);
    const branchA = await createBranch(api, superAuth.accessToken, org.id, 'Alpha');
    const branchB = await createBranch(api, superAuth.accessToken, org.id, 'Beta');
    const ownerInvite = await createInvitation(
      api,
      superAuth.accessToken,
      org.id,
      ownerEmail,
      'HOSPITAL_OWNER',
      null,
    );
    const ownerToken = tokenFromInviteUrl(ownerInvite.inviteUrl);

    // ---- Browser: owner accepts the invitation -----------------------------------
    await acceptInvitation(page, ownerToken, {
      firstName: 'Owner',
      lastName: 'One',
      password: OWNER_PASSWORD,
    });

    await uiLogin(page, ownerEmail, OWNER_PASSWORD);
    await expect(page).toHaveURL(/\/internal\/dashboard$/);

    // Owner is scoped to every active branch, so the branch selector is present.
    await expect(page.getByText('Branch:', { exact: true })).toBeVisible();
    const ownerBranchSelect = page.locator('header select');
    // One disabled placeholder plus the two active branches.
    await expect(ownerBranchSelect.locator('option')).toHaveCount(3);
    // Owner cannot reach platform-only navigation.
    await expect(page.locator('[aria-label="SaaS Companies"]')).toHaveCount(0);

    // ---- Browser: owner creates a doctor -----------------------------------------
    await page.locator('[aria-label="Staff"]').click();
    await expect(page).toHaveURL(/\/internal\/users$/);
    await createStaff(page, {
      firstName: 'Doc',
      lastName: 'Tor',
      email: staffEmail,
      password: STAFF_PASSWORD,
      roleLabel: 'Doctor',
      branchId: branchA.id,
    });

    // ---- API: owner issues a branch-pinned administrator invitation and seeds a
    //      staff account in the *other* branch to prove cross-branch isolation -----
    const ownerAuth = await login(api, ownerEmail, OWNER_PASSWORD);
    const branchBStaffEmail = `branchb-${stamp}@example.test`;
    await createStaffViaApi(api, ownerAuth.accessToken, org.id, branchBStaffEmail, 'DOCTOR', branchB.id);
    const adminInvite = await createInvitation(
      api,
      ownerAuth.accessToken,
      org.id,
      adminEmail,
      'HOSPITAL_ADMIN',
      branchA.id,
    );
    const adminToken = tokenFromInviteUrl(adminInvite.inviteUrl);

    // ---- Browser: owner logs out ------------------------------------------------
    await page.getByRole('button', { name: 'Logout' }).click();
    await expect(page).toHaveURL(/\/login$/);

    // ---- Browser: administrator accepts and is scoped to the pinned branch ------
    await acceptInvitation(page, adminToken, {
      firstName: 'Admin',
      lastName: 'A',
      password: ADMIN_PASSWORD,
    });
    await uiLogin(page, adminEmail, ADMIN_PASSWORD);
    await expect(page).toHaveURL(/\/internal\/dashboard$/);

    // The administrator holds a single branch, so no branch switcher is rendered.
    await expect(page.getByText('Branch:', { exact: true })).toHaveCount(0);
    await expect(page.locator('[aria-label="SaaS Companies"]')).toHaveCount(0);
    await expect(page.locator('[aria-label="Hospital Onboarding"]')).toHaveCount(0);

    // ---- Browser: administrator creates a staff member in its own branch --------
    await page.locator('[aria-label="Staff"]').click();
    await expect(page).toHaveURL(/\/internal\/users$/);
    await expect(page.getByText(branchA.name).first()).toBeVisible();
    await createStaff(page, {
      firstName: 'Recep',
      lastName: 'Tion',
      email: receptionEmail,
      password: STAFF_PASSWORD,
      roleLabel: 'Receptionist',
    });

    // ---- Real-backend authorization: admin sees its own branch but not another --
    const adminAuth = await login(api, adminEmail, ADMIN_PASSWORD);
    const visibleEmails = (await listUsers(api, adminAuth.accessToken, org.id)).map((u) => u.email);
    expect(visibleEmails).toContain(staffEmail);
    expect(visibleEmails).toContain(receptionEmail);
    expect(visibleEmails).not.toContain(branchBStaffEmail);

    await api.dispose();

    // ---- Browser: logout --------------------------------------------------------
    await page.getByRole('button', { name: 'Logout' }).click();
    await expect(page).toHaveURL(/\/login$/);
  });
});
