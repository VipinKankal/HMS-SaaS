import { expect, test } from '@playwright/test';

test('protected portal routes require the current login session', async ({ page }) => {
  await page.goto('/hospital-owner/alerts');
  await expect(page).toHaveURL(/\/hospital-owner\/login$/);

  await page.goto('/hospital-admin/pending-tasks');
  await expect(page).toHaveURL(/\/hospital-admin\/login$/);

  await page.goto('/super-admin/hospitals/example');
  await expect(page).toHaveURL(/\/super-admin\/login$/);
});

test('legacy admin demo setup does not grant portal access', async ({ page }) => {
  await page.goto('/demo-admin-setup');
  await expect(page.getByText('Hospital Admin onboarding is temporarily unavailable')).toBeVisible();
  await page.goto('/hospital-admin');
  await expect(page).toHaveURL(/\/hospital-admin\/login$/);
});
