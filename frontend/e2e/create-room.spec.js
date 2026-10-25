import { test, expect } from '@playwright/test';
import { loginThroughUi, disableSensitiveArtifacts } from './helpers/auth-fixtures';
disableSensitiveArtifacts(test);
const isolated = process.env.E2E_ISOLATED === 'true';
const admin = {
  email: process.env.HMS_E2E_ADMIN_EMAIL,
  password: process.env.HMS_E2E_ADMIN_PASSWORD,
};
const receptionist = {
  email: process.env.HMS_E2E_RECEPTIONIST_EMAIL,
  password: process.env.HMS_E2E_RECEPTIONIST_PASSWORD,
};

test('hospital admin creates and opens a room and navigates to configured beds', async ({
  page,
}) => {
  test.skip(
    !isolated || !admin.email || !admin.password,
    'Requires isolated backend, an active ward, IPD entitlement and explicit admin credentials.',
  );
  await page.goto('/login');
  await loginThroughUi(page, admin);
  await page.getByRole('link', { name: 'Ward & Bed Management', exact: true }).click();
  await page.getByRole('link', { name: 'Create Room', exact: true }).click();
  await expect(page.getByLabel('Assigned Branch')).toHaveAttribute('readonly');
  await expect(page.getByLabel(/Select Ward/).locator('option')).not.toHaveCount(1);
  const ward = await page
    .getByLabel(/Select Ward/)
    .locator('option')
    .nth(1)
    .getAttribute('value');
  await page.getByLabel(/Select Ward/).selectOption(ward);
  const number = `E2E-${Date.now()}`;
  await page.getByLabel(/Room Number/).fill(number);
  await page.getByLabel(/Room Category/).selectOption('GENERAL');
  await page.getByLabel(/Floor \/ Location/).fill('E2E Ground Floor');
  await page.getByLabel(/Bed Capacity/).fill('2');
  await page.getByLabel('Oxygen Point').check();
  const saved = page.waitForResponse(
    (r) => r.url().endsWith('/api/v1/rooms') && r.request().method() === 'POST',
  );
  await page.getByRole('button', { name: 'Save Room' }).click();
  const response = await saved;
  expect(response.status()).toBe(201);
  const room = (await response.json()).data;
  await expect(page).toHaveURL(/\/hospital-admin\/rooms$/);
  await page.goto(`/hospital-admin/rooms/${room.id}`);
  await expect(
    page.getByRole('heading', { name: 'Room Details', exact: true }).first(),
  ).toBeVisible();
  await expect(page.getByLabel(/Room Number/)).toHaveValue(number);
  await page.goto(`/hospital-admin/rooms/${room.id}/beds`);
  await expect(page.getByText('No beds are configured in this room.')).toBeVisible();
});
test('receptionist sees the authorized branch bed board', async ({ page }) => {
  test.skip(
    !isolated || !receptionist.email || !receptionist.password,
    'Requires isolated backend and explicit receptionist credentials.',
  );
  await page.goto('/login');
  await loginThroughUi(page, receptionist);
  const loaded = page.waitForResponse(
    (r) => r.url().includes('/api/v1/receptionist/') && r.url().includes('beds'),
  );
  await page.goto('/receptionist/ipd/bed-board');
  expect((await loaded).status()).toBe(200);
  await expect(page.getByRole('heading', { name: 'Live bed board' })).toBeVisible();
});
