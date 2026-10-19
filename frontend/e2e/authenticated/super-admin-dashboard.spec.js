import { test, expect } from '@playwright/test';
import {
  authorizedAccounts,
  disableSensitiveArtifacts,
  hasSuperAdminCredentials,
  loginThroughUi,
} from '../helpers/auth-fixtures';

disableSensitiveArtifacts(test);

test.describe('authenticated SUPER_ADMIN read-only dashboard navigation', () => {
  test.skip(!hasSuperAdminCredentials, 'Requires explicitly authorized SUPER_ADMIN credentials.');

  test('loads overview and reads the Hospitals Directory without mutating data', async ({ page }) => {
    await page.goto('http://admin.lvh.me:5173/login');
    await loginThroughUi(page, authorizedAccounts.superAdmin);
    await expect(page.getByRole('heading', { name: 'Platform Overview' })).toBeVisible();
    await page.getByRole('button', { name: /view all/i }).last().click();
    await expect(page.getByRole('heading', { name: 'Hospitals Directory' })).toBeVisible();
    await expect(page.getByLabel('Search hospitals')).toBeVisible();
    await expect(page.getByText('Live API directory')).toBeVisible();
  });
});
