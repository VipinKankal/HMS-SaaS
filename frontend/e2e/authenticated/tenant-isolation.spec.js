import { test, expect } from '@playwright/test';
import {
  assertTenant,
  authorizedAccounts,
  disableSensitiveArtifacts,
  hasAuthorizedCredentials,
  loginThroughUi,
} from '../helpers/auth-fixtures';

disableSensitiveArtifacts(test);

test.describe('authenticated platform and tenant isolation', () => {
  test.skip(!hasAuthorizedCredentials, 'Requires explicitly authorized HMS_E2E_* credentials.');

  test('does not share Hospital Owner authentication with a separate platform context', async ({ browser }) => {
    const ownerContext = await browser.newContext();
    const platformContext = await browser.newContext();
    try {
      const ownerPage = await ownerContext.newPage();
      await ownerPage.goto('http://sveea.lvh.me:5173/login');
      await assertTenant(ownerPage, 'sveea');
      await loginThroughUi(ownerPage, authorizedAccounts.owner);
      await expect(ownerPage).toHaveURL(/\/hospital-owner\/dashboard$/);

      const platformPage = await platformContext.newPage();
      await platformPage.goto('http://admin.lvh.me:5173/super-admin/overview');
      await expect(platformPage).toHaveURL(/\/login$/);

      await ownerPage.goto('http://sveea.lvh.me:5173/super-admin/overview');
      await expect(ownerPage).toHaveURL(/\/access-denied$/);

      await ownerPage.goto('http://admin.lvh.me:5173/hospital-owner/dashboard');
      await expect(ownerPage).toHaveURL(/\/login$/);
    } finally {
      await ownerContext.close();
      await platformContext.close();
    }
  });
});
