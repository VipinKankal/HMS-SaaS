import { test, expect } from '@playwright/test';
import { createPlan, currentCompany, login as apiLogin, newApiContext, uniqueCode } from './support/api';

const API = `${process.env.E2E_API_ORIGIN || 'http://localhost:8080'}/api/v1`;
const SUPER_EMAIL = process.env.E2E_SUPER_EMAIL;
const SUPER_PASSWORD = process.env.E2E_SUPER_PASSWORD;
const OWNER_PASSWORD = 'Owner-flow-pass-42';
const ADMIN_PASSWORD = 'Admin-flow-pass-42';

async function apiCall(api, method, path, token, data) {
  const response = await api[method](`${API}${path}`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    ...(data === undefined ? {} : { data }),
  });
  const body = await response.json().catch(() => ({}));
  expect(response.ok(), `${method.toUpperCase()} ${path}: ${JSON.stringify(body)}`).toBeTruthy();
  return body.data;
}

async function browserLogin(page, email, password, tenant = '') {
  const base = process.env.E2E_BASE_URL || 'http://127.0.0.1:15173';
  const loginUrl = tenant ? tenantPageUrl(tenant, '/login') : '/login';
  await page.goto(loginUrl);
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  const responsePromise = page.waitForResponse((response) =>
    response.url().includes('/api/v1/auth/login') && response.request().method() === 'POST');
  await page.getByRole('button', { name: 'Sign in securely' }).click();
  expect((await responsePromise).status()).toBe(200);
}

function tenantPageUrl(tenant, path) {
  const base = new URL(process.env.E2E_BASE_URL || 'http://127.0.0.1:15173');
  return `${base.protocol}//${tenant}.lvh.me:${base.port}${path}`;
}

async function acceptOwner(page, token, email) {
  await page.goto(`/accept-invitation?token=${encodeURIComponent(token)}&type=owner`);
  await expect(page.getByText(email, { exact: true })).toBeVisible();
  const inputs = page.locator('form input');
  await inputs.nth(0).fill('E2E');
  await inputs.nth(1).fill('Owner');
  await inputs.nth(3).fill(OWNER_PASSWORD);
  await inputs.nth(4).fill(OWNER_PASSWORD);
  await interceptExternalTenantRedirect(page);
  await page.getByRole('button', { name: 'Create Account' }).click();
  await expect(page).toHaveURL(/\/login/);
}

async function acceptStaff(page, token, email) {
  await page.goto(`/accept-invitation?token=${encodeURIComponent(token)}&type=staff`);
  await expect(page.getByText(email, { exact: true })).toBeVisible();
  const inputs = page.locator('form input');
  await inputs.nth(0).fill(ADMIN_PASSWORD);
  await inputs.nth(1).fill(ADMIN_PASSWORD);
  await interceptExternalTenantRedirect(page);
  await page.getByRole('button', { name: 'Create Account' }).click();
  await expect(page).toHaveURL(/\/login/);
}

async function interceptExternalTenantRedirect(page) {
  const localOrigin = new URL(process.env.E2E_BASE_URL || 'http://127.0.0.1:15173').origin;
  await page.route('**/login*', async (route) => {
    if (new URL(route.request().url()).origin === localOrigin) return route.continue();
    return route.fulfill({ status: 200, contentType: 'text/html', body: '<title>Tenant redirect intercepted</title>' });
  });
}

async function resendAndGetToken(api, token, invitationId) {
  const invitation = await apiCall(api, 'post', `/invitations/${invitationId}/resend`, token);
  const parsed = new URL(invitation.inviteUrl);
  const inviteToken = parsed.searchParams.get('token');
  expect(inviteToken).toBeTruthy();
  return inviteToken;
}

test.describe('Current HMS onboarding workflows in a real browser', () => {
  test('Create Hospital and Owner Add Branch flows reach first Admin login', async ({ browser }) => {
    test.setTimeout(240_000);
    const api = await newApiContext();
    const superAuth = await apiLogin(api, SUPER_EMAIL, SUPER_PASSWORD);
    const company = await currentCompany(api, superAuth.accessToken);
    expect(company.code).toBe('HMS');
    const basePlan = await createPlan(api, superAuth.accessToken, company.id, {
      name: `E2E Base ${uniqueCode('BASE')}`,
      monthlyVisitLimit: null,
      userLimit: null,
    });
    const lowPlan = await createPlan(api, superAuth.accessToken, company.id, {
      name: `E2E Limited ${uniqueCode('LOW')}`,
      monthlyVisitLimit: 5,
      userLimit: 2,
    });
    const recommendedPlan = await createPlan(api, superAuth.accessToken, company.id, {
      name: `E2E Recommended ${uniqueCode('REC')}`,
      monthlyVisitLimit: 100,
      userLimit: 50,
    });

    const superContext = await browser.newContext();
    const ownerContext = await browser.newContext();
    const adminContext = await browser.newContext();
    const superPage = await superContext.newPage();
    const ownerPage = await ownerContext.newPage();
    const adminPage = await adminContext.newPage();

    try {
      // A. Super Admin provisions a hospital; this must leave its subscription pending.
      await browserLogin(superPage, SUPER_EMAIL, SUPER_PASSWORD);
      await superPage.goto('/super-admin/create-hospital');
      const suffix = uniqueCode('H');
      const hospitalName = `Browser E2E ${suffix}`;
      const ownerEmail = `owner-${suffix.toLowerCase()}@example.test`;
      await superPage.getByLabel('Hospital name').fill(hospitalName);
      await superPage.getByLabel('Primary email').fill(`contact-${suffix.toLowerCase()}@example.test`);
      await superPage.getByLabel('HOSPITAL_OWNER email').fill(ownerEmail);
      await superPage.getByLabel('Organization subscription plan').selectOption(basePlan.id);
      const provisionResponsePromise = superPage.waitForResponse((response) =>
        response.url().includes('/api/v1/super-admin/hospital-provisioning')
        && response.request().method() === 'POST');
      await superPage.getByRole('button', { name: 'Provision hospital' }).click();
      const provisionResponse = await provisionResponsePromise;
      expect(provisionResponse.status()).toBe(201);
      const provisionBody = await provisionResponse.json();
      const provision = provisionBody.data;
      expect(provision.flow).toBe('FLOW-01');
      expect(provision.status).toBe('PENDING');
      const pendingSubscription = await apiCall(api, 'get', `/subscriptions/${provision.subscriptionIds[0]}`, superAuth.accessToken);
      expect(pendingSubscription.status).toBe('PENDING');

      const ownerToken = await resendAndGetToken(api, superAuth.accessToken, provision.ownerInvitationId);
      await acceptOwner(ownerPage, ownerToken, ownerEmail);
      const slug = new URL(provision.hospitalLoginUrl).searchParams.get('tenant')
        || new URL(provision.hospitalLoginUrl).hostname.split('.')[0];
      await browserLogin(ownerPage, ownerEmail, OWNER_PASSWORD, slug);
      await ownerPage.goto(tenantPageUrl(slug, '/hospital-owner/notifications'));
      await expect(ownerPage.getByRole('heading', { name: 'Notifications' })).toBeVisible();
      await expect(ownerPage.getByRole('button', { name: 'Invite Hospital Admin' })).toBeVisible();
      const initialAdminEmail = `main-admin-${suffix.toLowerCase()}@example.test`;
      await ownerPage.getByRole('button', { name: 'Invite Hospital Admin' }).click();
      await ownerPage.getByLabel('Admin email').fill(initialAdminEmail);
      await ownerPage.getByRole('button', { name: 'Send invitation' }).click();
      await expect(ownerPage.getByRole('dialog')).toHaveCount(0);

      const ownerAuth = await apiLogin(api, ownerEmail, OWNER_PASSWORD);
      const invitationRows = await apiCall(api, 'get', `/invitations?organizationId=${provision.organizationId}&page=0&size=100`, ownerAuth.accessToken);
      const mainInvitation = (invitationRows.content || invitationRows.items || []).find((row) => row.email === initialAdminEmail);
      expect(mainInvitation).toBeTruthy();
      const mainAdminToken = await resendAndGetToken(api, ownerAuth.accessToken, mainInvitation.id);
      await acceptStaff(adminPage, mainAdminToken, initialAdminEmail);
      await browserLogin(adminPage, initialAdminEmail, ADMIN_PASSWORD, slug);
      const activeOrganizationSubscription = await apiCall(api, 'get', `/subscriptions/${provision.subscriptionIds[0]}`, superAuth.accessToken);
      expect(activeOrganizationSubscription.status).toBe('ACTIVE');
      expect(activeOrganizationSubscription.currentPeriodStart).toBeTruthy();
      const firstStart = activeOrganizationSubscription.currentPeriodStart;
      await adminPage.getByRole('button', { name: 'Logout' }).click();
      await browserLogin(adminPage, initialAdminEmail, ADMIN_PASSWORD, slug);
      const repeatLoginSubscription = await apiCall(api, 'get', `/subscriptions/${provision.subscriptionIds[0]}`, superAuth.accessToken);
      expect(repeatLoginSubscription.currentPeriodStart).toBe(firstStart);

      // B. Same Owner requests an over-limit branch, which must require a visit.
      await ownerPage.goto(tenantPageUrl(slug, '/hospital-owner/branches'));
      await ownerPage.getByRole('button', { name: 'Add branch' }).click();
      const branchSuffix = uniqueCode('BR');
      const branchName = `Browser Branch ${branchSuffix}`;
      await ownerPage.getByLabel('Branch Name *').fill(branchName);
      await ownerPage.getByLabel('Contact Number *').fill('+919876543210');
      await ownerPage.getByRole('radio', { name: 'No' }).check();
      await ownerPage.getByLabel('Monthly visits *').fill('6');
      await ownerPage.getByLabel('System users (employees & management) *').fill('3');
      await ownerPage.getByLabel('Complete Address *').fill('1 Test Road');
      await ownerPage.getByLabel('City *').fill('Pune');
      await ownerPage.getByLabel('State *').fill('Maharashtra');
      await ownerPage.getByLabel('PIN Code *').fill('411001');
      await ownerPage.getByRole('button', { name: 'Continue to subscription' }).click();
      await expect(ownerPage.getByText(/verification visit is required/i)).toBeVisible();
      await ownerPage.getByRole('button', { name: new RegExp(lowPlan.name) }).click();
      await ownerPage.getByRole('button', { name: 'Submit request' }).click();
      await expect(ownerPage.getByRole('heading', { name: 'Branch Request Submitted Successfully!' })).toBeVisible();
      await ownerPage.getByRole('button', { name: 'Done' }).click();

      const ownerOnboardings = await apiCall(api, 'get', '/owner/onboarding', ownerAuth.accessToken);
      const onboarding = (Array.isArray(ownerOnboardings) ? ownerOnboardings : ownerOnboardings.content || [])
        .find((item) => item.branchName === branchName);
      expect(onboarding).toBeTruthy();
      expect(onboarding.visitRequired).toBe(true);

      await superPage.goto('/super-admin/branch-requests');
      const card = superPage.locator('article').filter({ hasText: branchName });
      await expect(card).toBeVisible();
      await card.getByRole('button', { name: 'Schedule Visit' }).click();
      const visitDate = new Date(Date.now() + 2 * 86400_000).toISOString().slice(0, 10);
      await superPage.getByLabel('Visit date').fill(visitDate);
      await superPage.getByLabel('Verification person').fill('E2E Verifier');
      await superPage.getByLabel('Notes').fill('Browser verification visit');
      await superPage.getByRole('button', { name: 'Save visit' }).click();
      await expect(card.getByText(/SCHEDULED/)).toBeVisible();
      await card.getByRole('button', { name: 'Submit Visit Report & Compare Plan' }).click();
      await superPage.getByLabel('Recommended plan').selectOption(recommendedPlan.id);
      await superPage.getByLabel('Report').fill('Capacity verified in browser E2E.');
      await superPage.getByRole('button', { name: 'Submit verification report' }).click();

      await ownerPage.goto(tenantPageUrl(slug, '/hospital-owner/notifications'));
      await expect(ownerPage.getByText('Site visit scheduled', { exact: false })).toBeVisible();
      await expect(ownerPage.getByText('Plan recommendation', { exact: false })).toBeVisible();
      await ownerPage.getByRole('button', { name: 'Accept plan' }).click();
      await expect(ownerPage.getByText(/Action required/)).toHaveCount(0);

      await superPage.goto('/super-admin/branch-requests');
      const updatedCard = superPage.locator('article').filter({ hasText: branchName });
      await expect(updatedCard.getByRole('button', { name: 'Approve branch' })).toBeVisible();
      await updatedCard.getByRole('button', { name: 'Approve branch' }).click();
      await superPage.getByRole('button', { name: 'Approve branch & enable invite' }).click();

      await ownerPage.goto(tenantPageUrl(slug, '/hospital-owner/notifications'));
      await expect(ownerPage.getByRole('button', { name: 'Invite Hospital Admin' })).toBeVisible();
      const branchAdminEmail = `branch-admin-${branchSuffix.toLowerCase()}@example.test`;
      await ownerPage.getByRole('button', { name: 'Invite Hospital Admin' }).last().click();
      await ownerPage.getByLabel('Admin email').fill(branchAdminEmail);
      await ownerPage.getByRole('button', { name: 'Send invitation' }).click();

      const refreshedOnboarding = await apiCall(api, 'get', '/owner/onboarding', ownerAuth.accessToken);
      const refreshed = (Array.isArray(refreshedOnboarding) ? refreshedOnboarding : refreshedOnboarding.content || [])
        .find((item) => item.branchName === branchName);
      expect(refreshed.invitationId).toBeTruthy();
      const branchAdminToken = await resendAndGetToken(api, ownerAuth.accessToken, refreshed.invitationId);
      await acceptStaff(adminPage, branchAdminToken, branchAdminEmail);
      await browserLogin(adminPage, branchAdminEmail, ADMIN_PASSWORD, slug);
      const branchSubscription = await apiCall(api, 'get', `/subscriptions/${refreshed.subscriptionId}`, superAuth.accessToken);
      expect(branchSubscription.status).toBe('ACTIVE');
      expect(branchSubscription.currentPeriodStart).toBeTruthy();
      const branchStart = branchSubscription.currentPeriodStart;
      await adminPage.getByRole('button', { name: 'Logout' }).click();
      await browserLogin(adminPage, branchAdminEmail, ADMIN_PASSWORD, slug);
      const branchRepeat = await apiCall(api, 'get', `/subscriptions/${refreshed.subscriptionId}`, superAuth.accessToken);
      expect(branchRepeat.currentPeriodStart).toBe(branchStart);
    } finally {
      await api.dispose();
      await Promise.all([superContext.close(), ownerContext.close(), adminContext.close()]);
    }
  });
});
