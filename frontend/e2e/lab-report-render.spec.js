import { expect, test } from '@playwright/test';

test('lab report renders header, result table, and footer end to end', async ({ page }) => {
  await page.goto('/lab-report-pdf?uhid=1003&regNo=1003');

  await expect(page.getByRole('heading', { name: 'Labsmart Software' })).toBeVisible();
  await expect(page.getByText('Mrs. Sha Bosco')).toBeVisible();
  await expect(page.getByRole('cell', { name: 'SERUM CREATININE' })).toBeVisible();
  await expect(page.getByText('NOT VALID FOR MEDICO LEGAL PURPOSE')).toBeVisible();
  await expect(page.getByText('Mr. Sachin Sharma')).toBeVisible();
  await expect(page.getByText('Dr. A. K. Asthana')).toBeVisible();

  await page.screenshot({
    path: 'test-results/lab-report-render.png',
    fullPage: true,
  });
});
