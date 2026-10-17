import { test, expect } from '@playwright/test';

test.describe('FLOW-01/FLOW-02: negative and unauthorized browser paths', () => {
  test('an invitation link without a token is rejected', async ({ page }) => {
    await page.goto('/accept-invitation');
    await expect(page.getByRole('heading', { name: 'Invalid link' })).toBeVisible();
  });

  test('an unknown invitation token is reported as unavailable', async ({ page }) => {
    await page.goto('/accept-invitation?token=not-a-real-token');
    await expect(page.getByRole('heading', { name: 'Invitation unavailable' })).toBeVisible();
  });

  test('unauthenticated users are redirected away from internal pages', async ({ page }) => {
    await page.goto('/internal/dashboard');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('an unknown route renders the not-found page', async ({ page }) => {
    await page.goto('/this-route-does-not-exist');
    await expect(page.getByText(/not found/i)).toBeVisible();
  });
});
