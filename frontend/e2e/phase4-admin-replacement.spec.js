import { expect, test } from '@playwright/test';

const onboardingKey = 'hms-super-admin-hospital-onboarding:v1';
const workflowKey = 'hms-super-admin-branch-workflow-v1';
const ids = {
  hospital: 'E2E-P4-HOSPITAL',
  organization: 'E2E-P4-ORGANIZATION',
  owner: 'E2E-P4-OWNER',
  branch: 'E2E-P4-BRANCH',
  otherBranch: 'E2E-P4-OTHER-BRANCH',
  outgoingAdmin: 'E2E-P4-OUTGOING-ADMIN',
  ownerInvitation: 'E2E-P4-OWNER-INVITATION',
};

function fixture() {
  const at = '2026-11-01T10:00:00.000Z';
  const branch = (branchId, name, adminId) => ({
    draftId: `DRAFT-${branchId}`, branchId, name, code: branchId,
    city: 'Pune', state: 'Maharashtra', plan: 'professional', authorizationStatus: 'AUTHORIZED',
    status: 'ACTIVE',
    admin: { id: adminId, name: name === 'Replacement Branch' ? 'Outgoing Branch Admin' : 'Other Branch Admin', email: `${adminId.toLowerCase()}@invalid.test`, status: 'ACTIVE', firstLoginAt: at },
    adminInvitation: {
      id: `ORIGINAL-INV-${branchId}`, organizationId: ids.organization, hospitalId: ids.hospital,
      branchId, adminId, name: name === 'Replacement Branch' ? 'Outgoing Branch Admin' : 'Other Branch Admin',
      email: `${adminId.toLowerCase()}@invalid.test`, status: 'ACCEPTED',
      issuedAt: at, expiresAt: '2099-01-01T00:00:00.000Z', acceptedAt: at,
    },
    subscription: {
      id: `SUB-${branchId}`, status: 'ACTIVE', plan: 'professional', startedAt: at,
      expiresAt: '2027-11-01T10:00:00.000Z', usage: { visits: 84 },
      billingHistory: [{ id: 'BILL-ORIGINAL', amount: 9999 }],
      renewalRecords: [{ id: 'RENEWAL-ORIGINAL', renewsAt: '2027-11-01T10:00:00.000Z' }],
    },
  });
  const branches = [
    branch(ids.branch, 'Replacement Branch', ids.outgoingAdmin),
    branch(ids.otherBranch, 'Unaffected Branch', 'E2E-P4-OTHER-ADMIN'),
  ];
  return {
    [onboardingKey]: {
      version: 1,
      hospitals: [{
        id: ids.hospital, organizationId: ids.organization, ownerReferenceId: ids.owner,
        hospitalName: 'Phase 4 Verification Hospital', hospitalCode: 'E2E-P4', hospitalType: 'GENERAL',
        city: 'Pune', state: 'Maharashtra', contactNumber: '+919900000001',
        ownerName: 'Phase 4 Owner', ownerEmail: 'phase4-owner@invalid.test',
        registrationStatus: 'REGISTERED', setupStatus: 'SETUP_DRAFT_COMPLETE', ownerInvitationStatus: 'ACCEPTED',
        ownerInvitation: { id: ids.ownerInvitation, hospitalId: ids.hospital, organizationId: ids.organization, ownerReferenceId: ids.owner, status: 'ACCEPTED', expiresAt: '2099-01-01T00:00:00.000Z' },
        ownerAccount: { status: 'READY', firstLoginAt: null },
        registeredBranches: branches, createdAt: at, updatedAt: at,
      }],
    },
    [workflowKey]: {
      requests: branches.map((branch) => ({
        id: `REQUEST-${branch.branchId}`, source: 'SUPER_ADMIN_ONBOARDING',
        hospitalId: ids.hospital, organizationId: ids.organization, onboardingBranchId: branch.draftId,
        hospital: 'Phase 4 Verification Hospital', branch: branch.name, authorization: { status: 'AUTHORIZED' },
        status: 'ACTIVE', siteVisitRequired: false, siteVisitStatus: 'NOT_REQUIRED', timeline: [],
      })),
      visits: [], approved: [], recommendations: [], notifications: [],
    },
  };
}

async function readHospital(page) {
  return page.evaluate((key) => JSON.parse(localStorage.getItem(key)).hospitals[0], onboardingKey);
}

async function readBranch(page) {
  return (await readHospital(page)).registeredBranches.find((branch) => branch.branchId === ids.branch);
}

function branchCard(page) {
  return page.locator('.MuiCard-root').filter({ has: page.getByRole('heading', { name: 'Phase 4 Verification Hospital · Replacement Branch', exact: true }) });
}

async function ownerLogin(page) {
  await page.goto(`/demo-owner-setup?hospitalId=${ids.hospital}&invitationId=${ids.ownerInvitation}`);
  await page.getByRole('button', { name: 'Complete First Demo Login', exact: true }).click();
  await expect(page).toHaveURL(/\/hospital-owner$/);
  await page.getByRole('link', { name: 'Hospital Admins', exact: true }).click();
  await expect(branchCard(page)).toBeVisible();
}

async function startReplacement(page, email = 'incoming-admin@invalid.test') {
  await branchCard(page).getByRole('button', { name: 'Replace Admin', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Replacement Reason').fill('Planned administrator change');
  await dialog.getByLabel('Reason Details').fill('The incoming administrator will take over the normal branch administration.');
  await dialog.getByLabel('Incoming Admin Full Name').fill('Incoming Branch Admin');
  await dialog.getByLabel('Incoming Admin Email').fill(email);
  await dialog.getByRole('checkbox').check();
  await dialog.getByRole('button', { name: 'Start Replacement', exact: true }).click();
  await expect(dialog).not.toBeVisible();
  const branch = await readBranch(page);
  expect(branch.admin.id).toBe(ids.outgoingAdmin);
  expect(branch.admin.status).toBe('ACTIVE');
  return branch.replacements.at(-1);
}

function invitationUrl(replacement, branchId = ids.branch) {
  return `/demo-admin-setup?hospitalId=${ids.hospital}&organizationId=${ids.organization}&branchId=${branchId}&replacementId=${replacement.id}&invitationId=${replacement.invitation.id}`;
}

async function setupIncoming(page, replacement) {
  await page.goto(invitationUrl(replacement));
  await page.getByRole('button', { name: 'Complete Demo Account Setup', exact: true }).click();
  await expect(page.getByText(/READY[ _]FOR[ _]HANDOVER/i)).toBeVisible();
  const branch = await readBranch(page);
  expect(branch.admin.id).toBe(ids.outgoingAdmin);
  expect(branch.admin.status).toBe('ACTIVE');
  expect(branch.replacements.at(-1).incomingAdmin.status).toBe('READY');
  return branch.replacements.at(-1);
}

async function handover(page, retry = false) {
  await page.goto('/hospital-owner/admins');
  await branchCard(page).getByRole('button', { name: retry ? 'Retry Handover' : 'Review Handover', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('checkbox').check();
  await dialog.getByLabel('Confirmation phrase').fill(retry ? 'RETRY' : 'CONFIRM');
  await dialog.getByRole('button', { name: retry ? 'Retry Handover' : 'Complete Handover', exact: true }).click();
}

test.beforeEach(async ({ page }) => {
  await page.addInitScript((seed) => {
    Object.entries(seed).forEach(([key, value]) => {
      if (localStorage.getItem(key) === null) localStorage.setItem(key, JSON.stringify(value));
    });
  }, fixture());
});

test('Phase 4 A: explicit handover preserves subscription and switches exactly one assignment', async ({ page }, testInfo) => {
  await ownerLogin(page);
  const original = await readBranch(page);
  const otherOriginal = (await readHospital(page)).registeredBranches.find((branch) => branch.branchId === ids.otherBranch);
  const replacement = await startReplacement(page);
  await setupIncoming(page, replacement);
  await page.getByRole('button', { name: 'Open Branch Workspace', exact: true }).click();
  await expect(page.getByText(/access denied|handover.*required|not.*active/i)).toBeVisible();
  await handover(page);
  await expect(page.getByRole('dialog')).not.toBeVisible();

  let branch = await readBranch(page);
  expect(branch.replacements.at(-1).status).toBe('HANDOVER_COMPLETED');
  expect(branch.admin.id).toBe(branch.replacements.at(-1).incomingAdminId);
  expect(branch.admin.status).toBe('ACTIVE');
  expect(branch.adminHistory.find((admin) => admin.id === ids.outgoingAdmin).status).toBe('REVOKED');
  expect([branch.admin, ...branch.adminHistory].filter((admin) => admin.status === 'ACTIVE')).toHaveLength(1);
  expect(branch.subscription).toEqual(original.subscription);
  expect((await readHospital(page)).registeredBranches.find((item) => item.branchId === ids.otherBranch)).toEqual(otherOriginal);
  await page.reload();
  branch = await readBranch(page);
  expect(branch.admin.status).toBe('ACTIVE');
  expect(branch.subscription).toEqual(original.subscription);
  await page.evaluate((identity) => sessionStorage.setItem('hms-onboarding-admin-session:v1', JSON.stringify(identity)), {
    authenticated: true, role: 'HOSPITAL_ADMIN', adminId: ids.outgoingAdmin,
    hospitalId: ids.hospital, organizationId: ids.organization, branchId: ids.branch,
  });
  await page.goto('/hospital-admin');
  await expect(page.getByText(/access denied/i)).toBeVisible();
  await page.goto(`/demo-admin-setup?hospitalId=${ids.hospital}&branchId=${ids.branch}&invitationId=ORIGINAL-INV-${ids.branch}`);
  await expect(page.getByText(/access denied/i)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Sign In to Branch Workspace', exact: true })).not.toBeVisible();
  await page.goto(invitationUrl(replacement));
  await page.getByRole('button', { name: 'Sign In to Branch Workspace', exact: true }).click();
  await expect(page).toHaveURL(/\/hospital-admin$/);
  await expect(page.getByText('Access denied', { exact: false })).not.toBeVisible();
  await testInfo.attach('replacement-completed', { body: await page.screenshot({ fullPage: true }), contentType: 'image/png' });
});

test('Phase 4 B: injected pre-commit failure preserves outgoing Admin and requires manual retry', async ({ page }) => {
  await ownerLogin(page);
  const original = await readBranch(page);
  const replacement = await startReplacement(page);
  await setupIncoming(page, replacement);
  await page.evaluate(() => sessionStorage.setItem('hms-e2e-handover-failure', 'precommit'));
  await handover(page);
  await expect(page.getByText(/pre.commit|failed|rollback/i).first()).toBeVisible();
  let branch = await readBranch(page);
  expect(branch.admin).toEqual(original.admin);
  expect(branch.subscription).toEqual(original.subscription);
  expect(branch.replacements.at(-1).status).toBe('READY_FOR_HANDOVER');
  expect(branch.replacements.at(-1).incomingAdmin.status).toBe('READY');
  expect(branch.replacements.at(-1).attemptHistory).toHaveLength(1);

  await page.evaluate(() => sessionStorage.removeItem('hms-e2e-handover-failure'));
  await handover(page, true);
  await expect(page.getByRole('dialog')).not.toBeVisible();
  branch = await readBranch(page);
  expect(branch.replacements.at(-1).status).toBe('HANDOVER_COMPLETED');
  expect(branch.replacements.at(-1).attemptHistory).toHaveLength(2);
  expect(branch.subscription).toEqual(original.subscription);
});

test('Phase 4 C: cancellation retains READY account and removes pending branch eligibility', async ({ page }) => {
  await ownerLogin(page);
  const original = await readBranch(page);
  const replacement = await startReplacement(page);
  await setupIncoming(page, replacement);
  await page.goto('/hospital-owner/admins');
  await branchCard(page).getByRole('button', { name: 'Cancel Replacement', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel(/^Cancellation reason/i).fill('Owner retains the current administrator');
  await dialog.getByLabel(/^Cancellation details/i).fill('The outgoing administrator will continue managing this branch.');
  await dialog.getByRole('checkbox').check();
  await dialog.getByLabel('Confirmation phrase').fill('CANCEL');
  await dialog.getByRole('button', { name: 'Confirm Cancellation', exact: true }).click();
  await expect(dialog).not.toBeVisible();
  const branch = await readBranch(page);
  const cancelled = branch.replacements.at(-1);
  expect(cancelled.status).toBe('CANCELLED');
  expect(cancelled.incomingAdmin.status).toBe('READY');
  expect(cancelled.incomingAdmin.branchEligibility).toBe('REMOVED');
  expect(branch.admin).toEqual(original.admin);
  expect(branch.subscription).toEqual(original.subscription);
  await page.goto(invitationUrl(replacement));
  await expect(page.getByRole('button', { name: 'Complete Demo Account Setup', exact: true })).not.toBeVisible();
  await expect(page.getByRole('button', { name: 'Sign In to Branch Workspace', exact: true })).not.toBeVisible();
});

test('Phase 4 D: unauthorized Owner, cross-branch invitation, duplicate replacement and missing confirmation are blocked', async ({ page }) => {
  await page.goto('/hospital-owner/admins');
  await expect(page.getByRole('button', { name: 'Replace Admin', exact: true })).not.toBeVisible();
  await ownerLogin(page);
  const replacement = await startReplacement(page);
  await expect(branchCard(page).getByRole('button', { name: 'Replace Admin', exact: true })).not.toBeVisible();
  expect((await readBranch(page)).replacements).toHaveLength(1);
  await page.goto(invitationUrl(replacement, ids.otherBranch));
  await expect(page.getByRole('button', { name: 'Complete Demo Account Setup', exact: true })).not.toBeVisible();
  await setupIncoming(page, replacement);
  await page.goto('/hospital-owner/admins');
  await branchCard(page).getByRole('button', { name: 'Review Handover', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('button', { name: 'Complete Handover', exact: true })).toBeDisabled();
  await dialog.getByRole('checkbox').check();
  await dialog.getByLabel('Confirmation phrase').fill('WRONG');
  await expect(dialog.getByRole('button', { name: 'Complete Handover', exact: true })).toBeDisabled();
  expect((await readBranch(page)).admin.id).toBe(ids.outgoingAdmin);
});
