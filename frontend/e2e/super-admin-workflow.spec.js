import { expect, test } from '@playwright/test';

const BASE = process.env.E2E_BACKEND_URL || 'http://127.0.0.1:8080';

test('Super Admin registers a hospital and opens its details', async ({ page, request }) => {
  const login = await request.post(`${BASE}/api/v1/auth/login`, {
    data: {
      email: process.env.E2E_SUPER_ADMIN_EMAIL || 'superadmin@hms.test',
      password: process.env.E2E_SUPER_ADMIN_PASSWORD || 'SuperAdmin@2026',
    },
  });
  expect(login.ok(), await login.text()).toBeTruthy();
  const auth = (await login.json()).data;
  const suffix = `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`;
  const hospitalName = `E2E Hospital ${suffix}`;
  const headers = {
    Authorization: `Bearer ${auth.accessToken}`,
    'Idempotency-Key': `e2e-registration-${suffix}`,
  };

  const registration = await request.post(`${BASE}/api/v1/super-admin/hospital-registrations`, {
    headers,
    data: {
      hospitalName,
      hospitalType: 'GENERAL',
      establishedYear: 2020,
      officialEmail: `e2e-${suffix}@invalid.test`,
      contactNumber: '+919900000000',
      address: '1 E2E Medical Campus',
      city: 'Pune',
      state: 'Maharashtra',
      pinCode: '411001',
      country: 'India',
      ownerName: 'E2E Owner',
      ownerEmail: `e2e-owner-${suffix}@invalid.test`,
      ownerMobile: '+919900000001',
    },
  });
  expect(registration.ok(), await registration.text()).toBeTruthy();
  const hospitalId = (await registration.json()).data.id;
  expect(hospitalId).toBeTruthy();

  const details = await request.get(`${BASE}/api/v1/organizations/${hospitalId}`, { headers });
  expect(details.ok(), await details.text()).toBeTruthy();
  expect((await details.json()).data.id).toBe(hospitalId);

  await page.goto('/super-admin/login');
  await page.evaluate((session) => localStorage.setItem('hms-super-admin-auth', JSON.stringify(session)), auth);
  await page.goto(`/super-admin/hospitals/${hospitalId}`);
  await expect(page.getByRole('heading', { name: hospitalName })).toBeVisible();
});
