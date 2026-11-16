import { expect, test } from '@playwright/test';

const onboardingKey = 'hms-super-admin-hospital-onboarding:v1';
const sessionKey = 'hms-onboarding-owner-session:v1';
const ids = { hospital: 'V57-H', organization: 'V57-O', owner: 'V57-OWNER', branch: 'V57-B' };

test.beforeEach(async ({ page }) => {
  await page.addInitScript(({ storageKey, ownerSessionKey, identity }) => {
    localStorage.setItem(storageKey, JSON.stringify({ version: 1, hospitals: [{ id: identity.hospitalId, organizationId: identity.organizationId, ownerReferenceId: identity.ownerId, hospitalName: 'V5.7 Hospital', ownerAccount: { status: 'ACTIVE' }, registeredBranches: [{ branchId: identity.branchId, name: 'Inbox Branch' }] }], notifications: [{ id: 'V57-NOTIF', recipient: 'HOSPITAL_OWNER', recipientId: identity.ownerId, organizationId: identity.organizationId, hospitalId: identity.hospitalId, branchId: identity.branchId, title: 'Inspection update', body: 'Inspection remains pending review.', createdAt: '2026-11-04T00:00:00.000Z', read: false, cleared: false, metadata: { type: 'INSPECTION_REPORT' } }] }));
    sessionStorage.setItem(ownerSessionKey, JSON.stringify({ authenticated: true, role: 'HOSPITAL_OWNER', ...identity }));
  }, { storageKey: onboardingKey, ownerSessionKey: sessionKey, identity: { ...ids, hospitalId: ids.hospital, organizationId: ids.organization, ownerId: ids.owner, branchId: ids.branch } });
});

test('V5.7 renders the Owner incoming inbox without deprecated manual controls', async ({ page }) => {
  const errors = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.goto('/hospital-owner/alerts');
  await expect(page.getByRole('heading', { name: 'Alerts & Notifications' })).toBeVisible();
  await expect(page.getByText('Inspection update')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Add Demo Notification' })).toHaveCount(0);
  await expect(page.getByRole('tab', { name: 'Outgoing' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Reset Demo Notifications' })).toHaveCount(0);
  await page.getByRole('button', { name: 'View Details' }).click();
  await expect(page.getByRole('dialog', { name: 'Notification Details' })).toBeVisible();
  await page.getByRole('button', { name: 'Close' }).click();
  await page.getByRole('button', { name: 'Mark as Read' }).click();
  await expect(page.getByText('Read', { exact: true })).toBeVisible();
  await page.reload();
  await expect(page.getByText('Read', { exact: true })).toBeVisible();
  expect(errors).toEqual([]);
});
