import { test, expect } from '@playwright/test';
import { readFileSync } from 'node:fs';
import { loginThroughUi, disableSensitiveArtifacts } from './helpers/auth-fixtures';
disableSensitiveArtifacts(test);
const isolated =
  process.env.E2E_ISOLATED === 'true' &&
  Boolean(process.env.E2E_BED_FIXTURE) &&
  Boolean(process.env.HMS_E2E_FIXTURE_PASSWORD);
const fixture = isolated ? JSON.parse(readFileSync(process.env.E2E_BED_FIXTURE, 'utf8')) : {};
const password = process.env.HMS_E2E_FIXTURE_PASSWORD;
let createdDirect;
async function adminLogin(page) {
  await page.goto('/login');
  const response = await loginThroughUi(page, { email: fixture.adminEmail, password });
  const auth = (await response.json()).data;
  expect(auth.roles).toContain('HOSPITAL_ADMIN');
  return auth.accessToken;
}
async function fill(page, number, placement) {
  await page.goto('/hospital-admin/beds/new');
  await expect(page.getByLabel('Assigned Branch')).toHaveAttribute('readonly');
  await page.getByLabel('Select Ward *').selectOption(fixture.wardId);
  if (placement === 'room') await page.getByLabel('Select Room *').selectOption(fixture.roomId);
  else await page.getByLabel('Directly inside Ward (No Room)').check();
  await page.getByLabel('Bed Number *').fill(number);
  await page.getByLabel('Bed Type *').selectOption('STANDARD');
}
async function save(page) {
  const saved = page.waitForResponse(
    (r) => new URL(r.url()).pathname === '/api/v1/beds' && r.request().method() === 'POST',
  );
  await page.getByRole('button', { name: 'Save Bed' }).click();
  const response = await saved;
  expect(response.status()).toBe(201);
  return (await response.json()).data;
}
test.describe('Isolated authenticated Bed Inventory', () => {
  test.describe.configure({ mode: 'serial' });
  test.skip(
    !isolated,
    'Run verify-bed-inventory.ps1 with a fresh disposable database and generated test accounts.',
  );
  test('E2E-01 room-based Bed persists and is visible in inventory', async ({ page }) => {
    const pageErrors = [];
    page.on('pageerror', (error) => pageErrors.push(error.name));
    const token = await adminLogin(page);
    const number = `E2E-R-${Date.now()}`;
    await fill(page, number, 'room');
    await page.screenshot({
      path: process.env.E2E_BED_FIXTURE.replace(/fixture\.json$/, 'create-bed-form.png'),
      fullPage: true,
    });
    const bed = await save(page);
    expect(bed.roomId).toBe(fixture.roomId);
    expect(bed.branchId).toBe(fixture.branchId);
    await expect(page).toHaveURL(/\/hospital-admin\/beds$/);
    await page.getByLabel('Search Bed Number').fill(number);
    await expect(page.getByRole('row').filter({ hasText: number })).toContainText('AVAILABLE');
    const persisted = await page.request.get(`/api/v1/beds/${bed.id}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    expect(persisted.status()).toBe(200);
    expect((await persisted.json()).data.bedNumber).toBe(number);
    await page.goto(`/hospital-admin/beds/${bed.id}`);
    await expect(page.getByRole('heading', { name: 'Bed Details' })).toBeVisible();
    expect(pageErrors).toEqual([]);
  });
  test('E2E-02 direct Ward Bed has no Room reference', async ({ page }) => {
    await adminLogin(page);
    const number = `E2E-W-${Date.now()}`;
    await fill(page, number, 'ward');
    await expect(page.getByLabel('Select Room *')).not.toBeVisible();
    createdDirect = await save(page);
    expect(createdDirect.roomId).toBeNull();
    expect(createdDirect.wardId).toBe(fixture.wardId);
    await expect(page).toHaveURL(/\/hospital-admin\/beds$/);
    await page.getByLabel('Search Bed Number').fill(number);
    await expect(page.getByRole('row').filter({ hasText: number })).toContainText('Direct Ward');
  });
  test('E2E-03 backend rejects room overcapacity', async ({ page }) => {
    const token = await adminLogin(page);
    const headers = { Authorization: `Bearer ${token}` };
    const body = {
      wardId: fixture.wardId,
      roomId: fixture.capacityRoomId,
      bedType: 'STANDARD',
      status: 'AVAILABLE',
      active: true,
    };
    const first = await page.request.post('/api/v1/beds', {
      headers,
      data: { ...body, bedNumber: `CAP-A-${Date.now()}` },
    });
    expect(first.status()).toBe(201);
    const second = await page.request.post('/api/v1/beds', {
      headers,
      data: { ...body, bedNumber: `CAP-B-${Date.now()}` },
    });
    expect(second.status()).toBe(409);
    expect((await second.json()).error.code).toBe('ROOM_CAPACITY_EXCEEDED');
  });
  test('E2E-04 foreign Branch Bed read and create are rejected', async ({ page }) => {
    const token = await adminLogin(page);
    const headers = { Authorization: `Bearer ${token}` };
    const read = await page.request.get(`/api/v1/beds/${fixture.foreignBedId}`, { headers });
    expect(read.status()).toBe(403);
    const create = await page.request.post('/api/v1/beds', {
      headers,
      data: {
        wardId: fixture.foreignWardId,
        bedNumber: 'FOREIGN-ATTEMPT',
        bedType: 'STANDARD',
        status: 'AVAILABLE',
      },
    });
    expect(create.status()).toBe(403);
  });
  test('E2E-05 Receptionist sees the new eligible Bed on the branch Bed Board', async ({
    page,
  }) => {
    expect(createdDirect?.id).toBeTruthy();
    await page.goto('/login');
    await loginThroughUi(page, { email: fixture.receptionistEmail, password });
    const loading = page.waitForResponse(
      (r) => new URL(r.url()).pathname === '/api/v1/receptionist/ipd/beds',
    );
    await page.goto('/receptionist/ipd/bed-board');
    const response = await loading;
    expect(response.status()).toBe(200);
    const records = (await response.json()).data.content;
    expect(
      records.some((b) => b.id === createdDirect.id && b.status === 'AVAILABLE' && b.active),
    ).toBe(true);
    expect(records.some((b) => b.id === fixture.foreignBedId)).toBe(false);
    await expect(page.getByRole('heading', { name: 'Live Bed Board', exact: true })).toBeVisible();
    await expect(page.getByRole('row').filter({ hasText: createdDirect.bedNumber })).toContainText(
      'AVAILABLE',
    );
  });
});
