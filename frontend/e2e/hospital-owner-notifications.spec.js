import { expect, test } from '@playwright/test';

const notificationKey = 'hms-owner-notification-center-v4';
const workspaceKey = 'hms-owner-workspace:v1:demo-aarogya-001';

const workspace = {
  version: 1,
  organizationId: 'demo-aarogya-001',
  branches: [],
  items: [],
  versions: [],
  history: [],
  notifications: [],
};

const incoming = {
  version: 1,
  records: [{
    id: 'E2E-OWNER-INCOMING-1',
    notificationId: 'E2E-OWNER-INCOMING-1',
    direction: 'INCOMING',
    sourceRole: 'SUPER_ADMIN',
    recipientRole: 'HOSPITAL_OWNER',
    recipientUserId: 'demo-owner',
    organizationId: 'demo-aarogya-001',
    branchId: '',
    title: 'E2E Incoming Notification',
    body: 'Disposable browser smoke fixture.',
    createdAt: '2026-11-04T10:00:00.000Z',
    read: false,
    cleared: false,
    inboxStatus: 'UNREAD',
    relatedPath: '/hospital-owner/alerts',
    navigationTarget: '/hospital-owner/alerts',
    deliveryStatus: 'DEMO_ONLY',
    metadata: { type: 'INFORMATION' },
  }, {
    id: 'E2E-OWNER-OUTGOING-1',
    notificationId: 'E2E-OWNER-OUTGOING-1',
    direction: 'OUTGOING',
    sourceRole: 'HOSPITAL_OWNER',
    recipientRole: 'SUPER_ADMIN',
    organizationId: 'demo-aarogya-001',
    title: 'Should not appear',
    body: 'Outgoing fixture.',
    createdAt: '2026-11-04T09:00:00.000Z',
    read: true,
    cleared: false,
  }],
};

test.beforeEach(async ({ page }) => {
  await page.addInitScript(({ notificationStorageKey, notificationState, ownerWorkspaceKey, ownerWorkspace }) => {
    localStorage.setItem(notificationStorageKey, JSON.stringify(notificationState));
    localStorage.setItem(ownerWorkspaceKey, JSON.stringify(ownerWorkspace));
  }, { notificationStorageKey: notificationKey, notificationState: incoming, ownerWorkspaceKey: workspaceKey, ownerWorkspace: workspace });
});

test('Hospital Owner incoming notification smoke flow', async ({ page }) => {
  const errors = [];
  page.on('console', (message) => { if (message.type() === 'error') errors.push(message.text()); });

  await page.goto('/hospital-owner/alerts');
  await expect(page.getByRole('heading', { name: 'Alerts & Notifications' })).toBeVisible();
  await expect(page.getByText('E2E Incoming Notification')).toBeVisible();
  await expect(page.getByText('Should not appear')).toHaveCount(0);
  await expect(page.getByText('Add Demo Notification')).toHaveCount(0);
  await expect(page.getByText('Outgoing')).toHaveCount(0);
  await expect(page.getByText('Reset Demo Notifications')).toHaveCount(0);

  await page.getByRole('button', { name: 'View Details' }).click();
  await expect(page.getByRole('dialog')).toContainText('Disposable browser smoke fixture.');
  await page.getByRole('button', { name: 'Close' }).click();
  await page.getByRole('button', { name: 'Mark as Read' }).click();
  await expect(page.getByText('Read', { exact: true })).toBeVisible();
  await page.reload();
  await expect(page.getByText('Read', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Clear' }).click();
  await expect(page.getByText('No notifications to display')).toBeVisible();
  expect(errors).toEqual([]);
});
