import { expect } from '@playwright/test';

const requiredNames = [
  'HMS_E2E_SUPER_ADMIN_EMAIL',
  'HMS_E2E_SUPER_ADMIN_PASSWORD',
  'HMS_E2E_OWNER_EMAIL',
  'HMS_E2E_OWNER_PASSWORD',
];

export const hasAuthorizedCredentials = requiredNames.every((name) => Boolean(process.env[name]?.trim()));
export const hasSuperAdminCredentials = ['HMS_E2E_SUPER_ADMIN_EMAIL', 'HMS_E2E_SUPER_ADMIN_PASSWORD']
  .every((name) => Boolean(process.env[name]?.trim()));
export const hasOwnerCredentials = ['HMS_E2E_OWNER_EMAIL', 'HMS_E2E_OWNER_PASSWORD']
  .every((name) => Boolean(process.env[name]?.trim()));

export const authorizedAccounts = Object.freeze({
  superAdmin: Object.freeze({
    email: process.env.HMS_E2E_SUPER_ADMIN_EMAIL,
    password: process.env.HMS_E2E_SUPER_ADMIN_PASSWORD,
  }),
  owner: Object.freeze({
    email: process.env.HMS_E2E_OWNER_EMAIL,
    password: process.env.HMS_E2E_OWNER_PASSWORD,
  }),
});

export function disableSensitiveArtifacts(test) {
  test.use({ trace: 'off', video: 'off', screenshot: 'off' });
}

export async function loginThroughUi(page, account) {
  await page.getByLabel('Email address').fill(account.email);
  await page.getByLabel('Password').fill(account.password);
  const loginResponse = page.waitForResponse((response) =>
    response.url().includes('/api/v1/auth/login') && response.request().method() === 'POST',
  );
  await page.getByRole('button', { name: 'Sign in securely' }).click();
  const response = await loginResponse;
  expect(response.status()).toBe(200);
  return response;
}

export async function assertTenant(page, slug) {
  await expect(page.getByText(`Tenant: ${slug}`)).toBeVisible();
}
