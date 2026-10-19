import { test, expect } from '@playwright/test';
import {
  authorizedAccounts,
  disableSensitiveArtifacts,
  hasSuperAdminCredentials,
  loginThroughUi,
} from '../helpers/auth-fixtures';

disableSensitiveArtifacts(test);

test.describe('authenticated SUPER_ADMIN session', () => {
  test.skip(!hasSuperAdminCredentials, 'Requires explicitly authorized SUPER_ADMIN credentials.');

  test('logs in through the UI and reaches the platform dashboard', async ({ page }) => {
    await page.goto('http://admin.lvh.me:5173/login');
    await expect(page.getByLabel('Email address')).toBeVisible();
    await expect(page.getByLabel('Password')).toBeVisible();
    await loginThroughUi(page, authorizedAccounts.superAdmin);
    await expect(page).toHaveURL(/\/super-admin\/overview$/);
    await expect(page.getByRole('heading', { name: 'Platform Overview' })).toBeVisible();
  });

  test('uses the normal UI logout flow and removes protected-page access', async ({ page }) => {
    await page.goto('http://admin.lvh.me:5173/login');
    await loginThroughUi(page, authorizedAccounts.superAdmin);
    await page.getByRole('button', { name: /platform administrator/i }).click();
    await page.getByRole('button', { name: 'Sign Out' }).click();
    await page.getByRole('button', { name: 'Yes, Logout' }).click();
    await expect(page).toHaveURL(/\/login$/);
    await page.goto('http://admin.lvh.me:5173/super-admin/overview');
    await expect(page).toHaveURL(/\/login$/);
  });
});
