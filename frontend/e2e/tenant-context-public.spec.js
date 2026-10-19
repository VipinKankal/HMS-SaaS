import { test, expect } from '@playwright/test';

test.use({ trace: 'off', video: 'off', screenshot: 'off' });

test('public tenant context does not send a stale session bearer token', async ({ page }) => {
  await page.addInitScript(() => {
    sessionStorage.setItem('hms.auth.session.v1', JSON.stringify({
      accessToken: 'stale-test-token', refreshToken: 'stale-refresh-token',
      auth: { organization: { slug: 'sveea' }, roles: ['HOSPITAL_OWNER'] }, selectedBranch: null,
    }));
  });

  const tenantContext = page.waitForResponse((response) =>
    response.url().includes('/api/v1/auth/tenant-context') && response.request().method() === 'GET',
  );
  await page.goto('/login');
  const response = await tenantContext;
  expect(response.status()).toBe(200);
  await expect(page.getByText('Tenant: sveea')).toBeVisible();
});
