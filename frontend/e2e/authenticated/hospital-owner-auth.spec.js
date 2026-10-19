import { test, expect } from '@playwright/test';
import {
  assertTenant,
  authorizedAccounts,
  disableSensitiveArtifacts,
  hasOwnerCredentials,
  loginThroughUi,
} from '../helpers/auth-fixtures';

disableSensitiveArtifacts(test);

test.describe('authenticated HOSPITAL_OWNER tenant login', () => {
  test.skip(!hasOwnerCredentials, 'Requires explicitly authorized HOSPITAL_OWNER credentials.');

  test('logs in on sveea, reaches the Owner Dashboard, survives refresh and logs out', async ({ page }) => {
    await page.goto('http://sveea.lvh.me:5173/login');
    await assertTenant(page, 'sveea');
    const response = await loginThroughUi(page, authorizedAccounts.owner);
    const payload = await response.json();
    expect(payload.data.roles).toContain('HOSPITAL_OWNER');
    expect(payload.data.organization).toBeTruthy();
    expect(payload.data.organization.name).toBeTruthy();

    await expect(page).toHaveURL(/\/hospital-owner\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Welcome to Hospital Owner Dashboard' })).toBeVisible();
    await expect(page.getByText(payload.data.organization.name, { exact: false }).first()).toBeVisible();

    const sessionSlug = await page.evaluate(() => {
      const raw = window.sessionStorage.getItem('hms.auth.session.v1');
      return raw ? JSON.parse(raw)?.auth?.organization?.slug : null;
    });
    expect(sessionSlug).toBe('sveea');

    await page.reload();
    await expect(page).toHaveURL(/\/hospital-owner\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Welcome to Hospital Owner Dashboard' })).toBeVisible();

    await page.getByRole('button', { name: 'Logout' }).click();
    await expect(page).toHaveURL(/\/login$/);
  });
});
