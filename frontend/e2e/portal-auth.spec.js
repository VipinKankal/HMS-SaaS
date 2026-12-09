import { expect, test } from '@playwright/test';

test('protected portal routes require the current login session', async ({ page }) => {
  await page.route('**/api/v1/auth/refresh', (route) =>
    route.fulfill({ status: 401, contentType: 'application/json', body: '{"success":false}' }),
  );

  for (const route of [
    '/doctor',
    '/doctor/dashboard',
    '/doctor/appointments',
    '/doctor/my-patients',
    '/doctor/consultations',
    '/doctor/history',
    '/doctor/lab-radiology',
    '/doctor/templates',
    '/doctor/profile',
    '/doctor/profile-settings',
  ]) {
    await page.goto(route);
    await expect(page).toHaveURL(/\/login$/);
  }

  await page.goto('/hospital-owner/alerts');
  await expect(page).toHaveURL(/\/login$/);

  await page.goto('/hospital-admin/pending-tasks');
  await expect(page).toHaveURL(/\/login$/);

  await page.goto('/super-admin/hospitals/example');
  await expect(page).toHaveURL(/\/super-admin\/login$/);
});

test('legacy admin demo setup does not grant portal access', async ({ page }) => {
  await page.goto('/demo-admin-setup');
  await expect(page.getByRole('heading', { name: 'Sorry, page not found!' })).toBeVisible();
  await page.goto('/hospital-admin');
  await expect(page).toHaveURL(/\/login$/);
});
