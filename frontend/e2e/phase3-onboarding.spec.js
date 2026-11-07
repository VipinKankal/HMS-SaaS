import { expect, test } from '@playwright/test';

const onboardingKey = 'hms-super-admin-hospital-onboarding:v1';
const workflowKey = 'hms-super-admin-branch-workflow-v1';
const ids = {
  hospital: 'E2E-HOSP-20261103',
  organization: 'E2E-ORG-20261103',
  authorizedBranch: 'E2E-BRANCH-AUTHORIZED',
  inactiveBranch: 'E2E-BRANCH-INACTIVE',
  authorizedDraft: 'E2E-DRAFT-AUTHORIZED',
  inactiveDraft: 'E2E-DRAFT-INACTIVE',
};

function fixture() {
  const now = new Date().toISOString();
  const branch = (draftId, branchId, name, code, status, authorizationStatus) => ({
    draftId,
    branchId,
    name,
    code,
    contact: '+919900000001',
    email: `${code.toLowerCase()}@e2e.invalid`,
    address: '1 E2E Medical Campus',
    city: 'Pune',
    state: 'Maharashtra',
    pin: '411001',
    plan: 'professional',
    visitRequired: false,
    waiverReason: 'Disposable E2E authorization fixture.',
    status,
    authorizationStatus,
    subscription: { id: `SUB-${branchId}`, status: 'ACTIVE_PENDING_START', startedAt: null },
  });
  const hospital = {
    id: ids.hospital,
    organizationId: ids.organization,
    ownerReferenceId: 'E2E-OWNER-20261103',
    hospitalName: 'E2E Verification Hospital',
    hospitalCode: 'E2E-1103',
    hospitalType: 'GENERAL',
    officialEmail: 'e2e-hospital@invalid.test',
    contactNumber: '+919900000000',
    address: '1 E2E Medical Campus', city: 'Pune', state: 'Maharashtra', pinCode: '411001', country: 'India',
    ownerName: 'E2E Hospital Owner', ownerEmail: 'e2e-owner@invalid.test', ownerMobile: '+919900000002',
    registrationStatus: 'REGISTERED', setupStatus: 'SETUP_DRAFT_COMPLETE', ownerInvitationStatus: 'NOT_SENT',
    createdAt: now, updatedAt: now,
    registeredBranches: [
      branch(ids.authorizedDraft, ids.authorizedBranch, 'E2E Authorized Branch', 'E2EA', 'READY_FOR_OWNER_INVITATION', 'AUTHORIZED'),
      branch(ids.inactiveDraft, ids.inactiveBranch, 'E2E Inactive Branch', 'E2EI', 'VISIT_REQUIRED', 'PENDING'),
    ],
  };
  const request = (draftId, branchId, branchName, authorization) => ({
    id: `BRQ-${branchId}`,
    onboardingBranchId: draftId,
    source: 'SUPER_ADMIN_ONBOARDING',
    organizationId: ids.organization,
    hospitalId: ids.hospital,
    hospital: hospital.hospitalName,
    owner: hospital.ownerName,
    branch: branchName,
    branchCode: branchName.includes('Authorized') ? 'E2EA' : 'E2EI',
    city: 'Pune', state: 'Maharashtra', email: hospital.officialEmail, phone: hospital.contactNumber,
    address: hospital.address, pin: hospital.pinCode, preferredPlan: 'professional', ownerPlanId: 'professional',
    submittedAt: now, status: authorization === 'AUTHORIZED' ? 'READY_FOR_OWNER_INVITATION' : 'VISIT_REQUIRED',
    siteVisitRequired: authorization !== 'AUTHORIZED', siteVisitStatus: authorization === 'AUTHORIZED' ? 'NOT_REQUIRED' : 'PENDING',
    siteVisitDecision: authorization === 'AUTHORIZED' ? { reason: 'Disposable E2E authorization fixture.', authorizedBy: 'SUPER_ADMIN (E2E)', authorizedAt: now } : null,
    authorization: { status: authorization, planId: 'professional', authorizedBy: authorization === 'AUTHORIZED' ? 'SUPER_ADMIN (E2E)' : null, authorizedAt: authorization === 'AUTHORIZED' ? now : null, reason: 'E2E fixture' },
    timeline: [],
  });
  return {
    [onboardingKey]: { version: 1, hospitals: [hospital] },
    [workflowKey]: {
      requests: [
        request(ids.authorizedDraft, ids.authorizedBranch, 'E2E Authorized Branch', 'AUTHORIZED'),
        request(ids.inactiveDraft, ids.inactiveBranch, 'E2E Inactive Branch', 'PENDING'),
      ],
      visits: [], recommendations: [], approved: [], notifications: [],
    },
  };
}

async function readHospital(page) {
  return page.evaluate((key) => JSON.parse(localStorage.getItem(key)).hospitals[0], onboardingKey);
}

test.beforeEach(async ({ page }) => {
  const state = fixture();
  await page.addInitScript((seed) => {
    Object.entries(seed).forEach(([key, value]) => {
      if (!localStorage.getItem(key)) localStorage.setItem(key, JSON.stringify(value));
    });
  }, state);
});

test('Phase 3 UI: invitation lifecycle activates only the authorized branch once', async ({ page }) => {
  await page.goto(`/super-admin/hospitals/${ids.hospital}`);
  await expect(page.getByRole('heading', { name: 'E2E Verification Hospital' })).toBeVisible();
  await page.getByRole('button', { name: 'Send Owner Invitation' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Send Invitation' }).click();

  let hospital = await readHospital(page);
  const ownerInvitation = hospital.ownerInvitation;
  expect(ownerInvitation.status).toBe('PENDING');

  await page.goto(`/demo-owner-setup?hospitalId=${ids.hospital}&invitationId=${ownerInvitation.id}`);
  await page.getByRole('button', { name: 'Complete Demo Account Setup' }).click();
  await page.getByRole('button', { name: 'Complete First Demo Login' }).click();
  await expect(page).toHaveURL(/\/hospital-owner$/);

  await page.goto('/hospital-owner/admins');
  await expect(page.getByText('E2E Authorized Branch')).toBeVisible();
  await page.getByRole('button', { name: 'Invite Hospital Admin' }).first().click();
  await page.getByLabel('Admin Full Name').fill('E2E Branch Admin');
  await page.getByLabel('Admin Email').fill('e2e-admin@invalid.test');
  await page.getByRole('dialog').getByRole('button', { name: 'Send Demo Invitation' }).click();

  hospital = await readHospital(page);
  const authorized = hospital.registeredBranches.find((branch) => branch.branchId === ids.authorizedBranch);
  const inactive = hospital.registeredBranches.find((branch) => branch.branchId === ids.inactiveBranch);
  expect(authorized.adminInvitation.status).toBe('PENDING');
  expect(inactive.adminInvitation).toBeUndefined();
  expect(inactive.subscription.startedAt).toBeNull();

  await page.goto(`/demo-admin-setup?hospitalId=${ids.hospital}&branchId=${ids.authorizedBranch}&invitationId=${authorized.adminInvitation.id}`);
  await page.getByRole('button', { name: 'Complete Demo Account Setup' }).click();
  await page.getByRole('button', { name: 'Complete First Demo Login' }).click();
  await expect(page).toHaveURL(/\/hospital-admin$/);

  hospital = await readHospital(page);
  const startedAt = hospital.registeredBranches.find((branch) => branch.branchId === ids.authorizedBranch).subscription.startedAt;
  expect(startedAt).toBeTruthy();
  expect(hospital.registeredBranches.find((branch) => branch.branchId === ids.authorizedBranch).subscription.status).toBe('ACTIVE');
  expect(hospital.registeredBranches.find((branch) => branch.branchId === ids.inactiveBranch).subscription.startedAt).toBeNull();

  await page.goto(`/demo-admin-setup?hospitalId=${ids.hospital}&branchId=${ids.authorizedBranch}&invitationId=${authorized.adminInvitation.id}`);
  await expect(page.getByText('Admin is active and the assigned branch subscription is active.')).toBeVisible();
  await page.reload();
  hospital = await readHospital(page);
  expect(hospital.registeredBranches.find((branch) => branch.branchId === ids.authorizedBranch).subscription.startedAt).toBe(startedAt);

  await page.goto(`/super-admin/hospitals/${ids.hospital}`);
  await expect(page.getByText('E2E Authorized Branch', { exact: true })).toBeVisible();
  await page.goto('/hospital-owner/admins');
  await expect(page.getByText('Plan: professional · Authorization: AUTHORIZED · Subscription: ACTIVE', { exact: true })).toBeVisible();
});

test('Phase 3 UI: invalid invitation and unauthorized branch stay blocked', async ({ page }) => {
  await page.goto(`/demo-owner-setup?hospitalId=${ids.hospital}&invitationId=OWNER-INV-INVALID`);
  await expect(page.getByText('This Owner invitation is invalid or unavailable.')).toBeVisible();

  await page.goto(`/demo-admin-setup?hospitalId=${ids.hospital}&branchId=${ids.inactiveBranch}&invitationId=ADMIN-INV-INVALID`);
  await expect(page.getByText('This Hospital Admin invitation is invalid or unavailable.')).toBeVisible();

  const hospital = await readHospital(page);
  expect(hospital.registeredBranches.find((branch) => branch.branchId === ids.inactiveBranch).subscription.startedAt).toBeNull();
});
