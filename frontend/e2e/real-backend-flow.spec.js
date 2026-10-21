import { test, expect } from '@playwright/test';
import { currentCompany, createOrganization, login, newApiContext, SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD } from './support/api';

test.use({ trace: 'off' });

test.describe('Isolated real backend flow', () => {
  test.skip(process.env.E2E_ISOLATED !== 'true', 'Requires the disposable backend/database runner.');

  test('real login renders a persisted hospital through the Vite proxy and survives refresh', async ({ page }) => {
    const api = await newApiContext();
    let hospital;
    try {
      const auth = await login(api, SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD);
      const company = await currentCompany(api, auth.accessToken);
      hospital = await createOrganization(api, auth.accessToken, company.id);
    } finally {
      await api.dispose();
    }

    await page.goto('/login');
    await page.locator('input[type="email"]').fill(SUPER_ADMIN_EMAIL);
    await page.locator('input[type="password"]').fill(SUPER_ADMIN_PASSWORD);
    const loginResponse = page.waitForResponse(r => r.url().endsWith('/api/v1/auth/login') && r.request().method() === 'POST');
    await page.getByRole('button', { name: 'Sign in securely' }).click();
    expect((await loginResponse).status()).toBe(200);
    await expect(page).toHaveURL(/\/super-admin\/overview$/);

    const recordsResponse = page.waitForResponse(r => new URL(r.url()).pathname === '/api/v1/organizations' && r.request().method() === 'GET');
    await page.goto('/super-admin/hospitals');
    const records = await recordsResponse;
    expect(records.status()).toBe(200);
    expect(new URL(records.url()).origin).toBe(new URL(page.url()).origin);
    await expect(page.getByRole('heading', { name: 'Hospitals Directory' })).toBeVisible();
    const row = page.getByRole('row').filter({ hasText: hospital.name });
    await expect(row).toContainText(hospital.id);
    await page.reload();
    await expect(page.getByRole('row').filter({ hasText: hospital.name })).toContainText(hospital.id);

    // Real authenticated session, wrong role: the hospital-admin guard denies access.
    await page.goto('/hospital-admin/overview');
    await expect(page).toHaveURL(/\/access-denied$/);
  });
});
