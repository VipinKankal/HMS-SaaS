import { expect, test } from '@playwright/test';

test('lab report remains usable on mobile and in print layout', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/lab-report-pdf');

  await expect(page.locator('[data-lab-page]').first()).toBeVisible();
  await expect(page.getByText('KIDNEY FUNCTION TEST (KFT)').first()).toBeVisible();
  await expect(page.locator('.a4sd-footer').first()).toBeAttached();

  const mobileOverflow = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth,
  }));
  expect(mobileOverflow.scrollWidth).toBeLessThanOrEqual(mobileOverflow.clientWidth + 1);

  await page.emulateMedia({ media: 'print' });
  await expect(page.locator('.pdf-viewer-stage')).toBeVisible();
  await expect(page.locator('.pdf-pages-wrapper')).toBeVisible();
  await expect(page.locator('.pdf-footer-qr img').first()).toBeVisible();

  await page.screenshot({
    path: 'test-results/lab-report-mobile-print.png',
    fullPage: true,
  });
});
