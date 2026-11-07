import { expect, test } from '@playwright/test';

const key = 'hms-super-admin-hospital-onboarding:v1';
const ids = { hospital: 'P6-H', organization: 'P6-O', branch: 'P6-B', admin: 'P6-A', owner: 'P6-OWNER' };
const seed = { version: 1, hospitals: [{ id: ids.hospital, organizationId: ids.organization, ownerReferenceId: ids.owner, ownerAccount: { status: 'ACTIVE' }, hospitalName: 'Phase 6 Hospital', registeredBranches: [{ branchId: ids.branch, name: 'Main', admin: { id: ids.admin, status: 'ACTIVE' }, subscription: { id: 'SUB', status: 'ACTIVE', startedAt: '2026-01-01' }, pendingTaskReviews: [{ id: 'TASK-1', organizationId: ids.organization, branchId: ids.branch, category: 'STAFF_INVITATION', title: 'Pending staff invitation', status: 'PENDING', originalCreatorId: 'CREATOR', history: [], version: 1 }] }] }] };
test.beforeEach(async ({ page }) => { await page.addInitScript((state) => { if (!localStorage.getItem('hms-super-admin-hospital-onboarding:v1')) localStorage.setItem('hms-super-admin-hospital-onboarding:v1', JSON.stringify(state)); }, seed); await page.goto('/'); await page.evaluate((session) => sessionStorage.setItem('hms-onboarding-admin-session:v1', JSON.stringify(session)), { authenticated: true, role: 'HOSPITAL_ADMIN', hospitalId: ids.hospital, organizationId: ids.organization, branchId: ids.branch, adminId: ids.admin }); });
test('Phase 6: active Admin reviews a branch-scoped pending task without subscription mutation', async ({ page }) => { await page.goto('/hospital-admin'); await expect(page.getByText('1 unresolved tasks')).toBeVisible(); await page.getByRole('link', { name: 'Review verified tasks' }).first().click(); await expect(page).toHaveURL(/pending-tasks/); await page.getByRole('button', { name: 'Review' }).click(); const dialog = page.getByRole('dialog'); await dialog.getByLabel('Action').selectOption('ACCEPT'); await dialog.getByLabel('Reason').fill('Review responsibility'); await dialog.getByRole('button', { name: 'Confirm Review' }).click(); const branch = await page.evaluate((storageKey) => JSON.parse(localStorage.getItem(storageKey)).hospitals[0].registeredBranches[0], key); expect(branch.pendingTaskReviews[0].status).toBe('RESPONSIBILITY_ACCEPTED'); expect(branch.pendingTaskReviews[0].status).not.toBe('APPROVED'); expect(branch.subscription.id).toBe('SUB'); });

test('Phase 6: stale task write opens the conflict dialog and refresh does not retry', async ({ page }) => {
  await page.goto('/hospital-admin/pending-tasks');
  await page.getByRole('button', { name: 'Review' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Action').selectOption('ACCEPT');
  await dialog.getByLabel('Reason').fill('This submit will become stale');
  await page.evaluate((storageKey) => {
    const state = JSON.parse(localStorage.getItem(storageKey));
    state.hospitals[0].registeredBranches[0].pendingTaskReviews[0].version = 2;
    localStorage.setItem(storageKey, JSON.stringify(state));
  }, key);
  await dialog.getByRole('button', { name: 'Confirm Review' }).click();
  await expect(page.getByRole('dialog')).toContainText('Branch State Has Changed');
  await page.getByRole('button', { name: 'View Audit Details' }).click();
  await expect(page.getByRole('heading', { name: 'Audit Details' })).toBeVisible();
  await page.keyboard.press('Escape');
  await page.getByRole('button', { name: 'Refresh State' }).click();
  const branch = await page.evaluate((storageKey) => JSON.parse(localStorage.getItem(storageKey)).hospitals[0].registeredBranches[0], key);
  expect(branch.pendingTaskReviews[0].status).toBe('PENDING');
  expect(branch.subscription.id).toBe('SUB');
});
