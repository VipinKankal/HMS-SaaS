import { test, expect } from '@playwright/test';
import {
  assertTenant,
  authorizedAccounts,
  disableSensitiveArtifacts,
  hasSuperAdminCredentials,
  loginThroughUi,
} from '../helpers/auth-fixtures';

disableSensitiveArtifacts(test);

test.describe('authenticated SUPER_ADMIN login flow (UI → backend)', () => {
  test.skip(!hasSuperAdminCredentials, 'Requires SUPER_ADMIN e2e credentials.');

  test('logs in through UI, verifies backend response, persists session across refresh, and logs out', async ({ page }) => {
    await page.goto('/login');

    const loginResponse = await loginThroughUi(page, authorizedAccounts.superAdmin);
    const payload = await loginResponse.json();

    expect(loginResponse.status()).toBe(200);
    expect(payload.success).toBe(true);
    expect(payload.data.accessToken).toBeTruthy();
    expect(payload.data.refreshToken).toBeTruthy();
    expect(payload.data.roles).toContain('SUPER_ADMIN');

    await expect(page).toHaveURL(/\/super-admin\/overview$/);
    await expect(page.getByRole('heading', { name: 'Super Admin Dashboard' })).toBeVisible();

    const sessionSlug = await page.evaluate(() => {
      const raw = window.sessionStorage.getItem('hms.auth.session.v1');
      return raw ? JSON.parse(raw)?.auth?.organization?.slug : null;
    });
    expect(sessionSlug).toBeNull();

    await page.reload();
    await expect(page).toHaveURL(/\/super-admin\/overview$/);
    await expect(page.getByRole('heading', { name: 'Super Admin Dashboard' })).toBeVisible();

    await page.getByRole('button', { name: 'Logout' }).click();
    await expect(page).toHaveURL(/\/login$/);
  });
});
