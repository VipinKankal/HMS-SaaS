import { test, expect } from '@playwright/test';

const routes = ['/super-admin/overview', '/hospital-owner/dashboard', '/hospital-admin/overview', '/receptionist/dashboard', '/doctor/dashboard'];
for (const route of routes) {
  test(`anonymous role deep link ${route} redirects to login`, async ({ page }) => {
    await page.goto(route);
    await expect(page).toHaveURL(/\/login$/);
    await expect(page.locator('input[type="password"]')).toBeVisible();
  });
}
for (const route of routes.slice(0, 4)) {
  test(`wrong role is denied for ${route}`, async ({ page }) => {
    await page.addInitScript(() => sessionStorage.setItem('hms.auth.session.v1', JSON.stringify({
      accessToken: 'ui-guard-test', refreshToken: 'ui-guard-test',
      auth: { roles: ['UNASSIGNED_TEST_ROLE'], permissions: [], organization: null },
    })));
    await page.goto(route);
    await expect(page).toHaveURL(/\/access-denied$/);
  });
}
