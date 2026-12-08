import { expect, test } from '@playwright/test';

test('lab report footer and header QR images load with valid data URLs', async ({ page }) => {
  await page.goto('/lab-report-pdf?uhid=1003&regNo=1003');

  const qrImages = page.locator('.pdf-footer-qr img');
  await expect(qrImages).toHaveCount(1);

  const qr = qrImages.first();
  await expect(qr).toBeVisible();
  await expect(qr).toHaveAttribute('src', /^data:image\/png;base64,/);
  await expect(page.getByText('Scan for Patient UHID')).toBeVisible();

  await expect
    .poll(async () =>
      qr.evaluate((image) => ({
        complete: image.complete,
        width: image.naturalWidth,
        height: image.naturalHeight,
      })),
    )
    .toEqual({ complete: true, width: 150, height: 150 });

  await expect(page.getByRole('alert')).toHaveCount(0);
});
