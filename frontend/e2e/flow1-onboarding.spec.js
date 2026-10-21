import { test, expect } from '@playwright/test';
import {
  SUPER_ADMIN_EMAIL,
  SUPER_ADMIN_PASSWORD,
  currentCompany,
  createPlan,
  login,
  newApiContext,
  uniqueCode,
} from './support/api';
import { fillByLabel, login as uiLogin } from './support/ui';

test.describe('FLOW-01: super-admin hospital onboarding (browser)', () => {
  test('onboards a hospital and issues a hospital-owner invitation', async ({ page }) => {
    // Prerequisite the UI has no screen for: an ACTIVE plan to select in the wizard.
    // Seeded through the real backend API against the real database (no mocks).
    const api = await newApiContext();
    const superAuth = await login(api, SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD);
    const company = await currentCompany(api, superAuth.accessToken);
    const plan = await createPlan(api, superAuth.accessToken, company.id);
    await api.dispose();

    const hospitalCode = uniqueCode('HOSP');
    const hospitalName = `E2E Hospital ${hospitalCode}`;
    const ownerEmail = `owner-${hospitalCode.toLowerCase()}@example.test`;

    await uiLogin(page, SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD);
    await expect(page).toHaveURL(/\/internal\/dashboard$/);

    await page.locator('[aria-label="Hospital Onboarding"]').click();
    await expect(page).toHaveURL(/\/internal\/saas\/onboarding$/);

    // Step 1: My Company
    await expect(page.getByRole('heading', { name: 'My Company' })).toBeVisible();
    await expect(page.getByText(company.name, { exact: true }).first()).toBeVisible();
    await page.getByRole('button', { name: 'Continue to Plan Selection' }).click();

    // Step 2: Select Plan
    await expect(page.getByRole('heading', { name: 'Select Subscription Plan' })).toBeVisible();
    await expect(page.getByText(plan.name, { exact: true })).toBeVisible();
    await page.getByText(plan.name, { exact: true }).click();
    await page.getByRole('button', { name: 'Continue to Hospital' }).click();

    // Step 3: Create Hospital
    await expect(page.getByRole('heading', { name: 'Create Hospital' })).toBeVisible();
    await fillByLabel(page, 'Hospital name', hospitalName);
    await fillByLabel(page, 'Hospital code', hospitalCode);
    await fillByLabel(page, 'Email', `${hospitalCode.toLowerCase()}@example.test`);
    await page.getByRole('button', { name: 'Create Hospital' }).click();

    // Step 4: Branches (single-branch default)
    await expect(page.getByRole('heading', { name: 'Branches' })).toBeVisible();
    await expect(page.getByText('Subscription scope: Hospital (organization)-level.')).toBeVisible();
    await fillByLabel(page, 'Branch name', 'Main Branch');
    await fillByLabel(page, 'Branch code', uniqueCode('BR'));
    await page.getByRole('button', { name: 'Continue' }).click();

    // Step 5: Success
    await expect(page.getByText('Hospital created successfully.')).toBeVisible();
    await expect(page.getByText(hospitalName)).toBeVisible();
    await page.getByRole('button', { name: 'Continue to Owner Invitation' }).click();

    // Step 6: Invite Owner
    await expect(page.getByRole('heading', { name: 'Send Hospital Owner Invitation' })).toBeVisible();
    await fillByLabel(page, 'Owner email', ownerEmail);
    await page.getByRole('button', { name: 'Send Invitation Link' }).click();

    await expect(page.getByText(`Invitation sent to ${ownerEmail}.`)).toBeVisible();
    const inviteLink = page.locator('code').first();
    await expect(inviteLink).toContainText('accept-invitation?token=');
    const linkText = await inviteLink.textContent();
    expect(linkText).toMatch(/token=[A-Za-z0-9._-]+/);
  });
});
