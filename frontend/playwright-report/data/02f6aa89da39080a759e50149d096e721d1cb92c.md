# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: flow1-onboarding.spec.js >> FLOW-01: super-admin hospital onboarding (browser) >> onboards a hospital and issues a hospital-owner invitation
- Location: e2e\flow1-onboarding.spec.js:14:3

# Error details

```
Error: expect(locator).toBeVisible() failed

Locator: getByText('HMS')
Expected: visible
Error: strict mode violation: getByText('HMS') resolved to 6 elements:
    1) <span class="rounded-full bg-brand-100 px-2 py-0.5 text-xs">HMS</span> aka getByRole('banner').getByText('HMS', { exact: true })
    2) <p class="text-xs text-slate-500 mt-1">admin@hms.local</p> aka getByText('admin@hms.local')
    3) <div class="mb-6 text-sm text-slate-500">HMS SaaS</div> aka getByText('HMS SaaS')
    4) <dd class="text-sm font-medium text-slate-900">HMS</dd> aka getByRole('main').getByText('HMS', { exact: true })
    5) <dd class="text-sm font-medium text-slate-900">HMSBOOT</dd> aka getByText('HMSBOOT')
    6) <dd class="text-sm font-medium text-slate-900">contact@hms.local</dd> aka getByText('contact@hms.local')

Call log:
  - Expect "toBeVisible" getByText('HMS') with timeout 15000ms
  - waiting for getByText('HMS')

```

# Page snapshot

```yaml
- generic [ref=e3]:
  - banner [ref=e4]:
    - generic [ref=e6]:
      - generic [ref=e7]:
        - generic [ref=e8]: HMS
        - generic [ref=e9]: SaaS
      - navigation [ref=e10]:
        - link "Global search" [ref=e11] [cursor=pointer]:
          - /url: "#"
      - generic [ref=e15]:
        - button "Notifications" [ref=e16] [cursor=pointer]
        - generic [ref=e20]:
          - button "User menu" [ref=e21] [cursor=pointer]
          - generic [ref=e25]:
            - text: User
            - paragraph [ref=e26]: admin@hms.local
            - button "Logout" [ref=e28] [cursor=pointer]
  - generic [ref=e29]:
    - complementary [ref=e30]:
      - generic [ref=e31]: HMS SaaS
      - navigation [ref=e32]:
        - generic [ref=e33]: Dashboard
        - generic "SaaS Companies" [ref=e38]
        - generic "Hospital Onboarding" [ref=e43]
    - main [ref=e50]:
      - generic [ref=e51]:
        - generic [ref=e52]:
          - heading "Hospital Onboarding" [level=1] [ref=e53]
          - paragraph [ref=e54]: Set up a new hospital, choose a subscription plan, add branches and invite the owner.
        - list [ref=e55]:
          - listitem [ref=e56]:
            - generic [ref=e57]: "1"
            - generic [ref=e58]: My Company
          - listitem [ref=e60]:
            - generic [ref=e61]: "2"
            - generic [ref=e62]: Select Plan
          - listitem [ref=e64]:
            - generic [ref=e65]: "3"
            - generic [ref=e66]: Create Hospital
          - listitem [ref=e68]:
            - generic [ref=e69]: "4"
            - generic [ref=e70]: Branches
          - listitem [ref=e72]:
            - generic [ref=e73]: "5"
            - generic [ref=e74]: Success
          - listitem [ref=e76]:
            - generic [ref=e77]: "6"
            - generic [ref=e78]: Invite Owner
        - generic [ref=e80]:
          - heading "My Company" [level=2] [ref=e81]
          - generic [ref=e82]:
            - generic [ref=e83]:
              - term [ref=e84]: Company name
              - definition [ref=e85]: HMS
            - generic [ref=e86]:
              - term [ref=e87]: Code
              - definition [ref=e88]: HMSBOOT
            - generic [ref=e89]:
              - term [ref=e90]: Email
              - definition [ref=e91]: contact@hms.local
            - generic [ref=e92]:
              - term [ref=e93]: Timezone
              - definition [ref=e94]: Asia/Kolkata
            - generic [ref=e95]:
              - term [ref=e96]: Currency
              - definition [ref=e97]: INR
            - generic [ref=e98]:
              - term [ref=e99]: Status
              - definition [ref=e100]: ACTIVE
          - button "Continue to Plan Selection" [ref=e102] [cursor=pointer]
```

# Test source

```ts
  1  | import { test, expect } from '@playwright/test';
  2  | import {
  3  |   SUPER_ADMIN_EMAIL,
  4  |   SUPER_ADMIN_PASSWORD,
  5  |   currentCompany,
  6  |   createPlan,
  7  |   login,
  8  |   newApiContext,
  9  |   uniqueCode,
  10 | } from './support/api';
  11 | import { fillByLabel, login as uiLogin } from './support/ui';
  12 | 
  13 | test.describe('FLOW-01: super-admin hospital onboarding (browser)', () => {
  14 |   test('onboards a hospital and issues a hospital-owner invitation', async ({ page }) => {
  15 |     // Prerequisite the UI has no screen for: an ACTIVE plan to select in the wizard.
  16 |     // Seeded through the real backend API against the real database (no mocks).
  17 |     const api = await newApiContext();
  18 |     const superAuth = await login(api, SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD);
  19 |     const company = await currentCompany(api, superAuth.accessToken);
  20 |     const plan = await createPlan(api, superAuth.accessToken, company.id);
  21 |     await api.dispose();
  22 | 
  23 |     const hospitalCode = uniqueCode('HOSP');
  24 |     const hospitalName = `E2E Hospital ${hospitalCode}`;
  25 |     const ownerEmail = `owner-${hospitalCode.toLowerCase()}@example.test`;
  26 | 
  27 |     await uiLogin(page, SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD);
  28 |     await expect(page).toHaveURL(/\/internal\/dashboard$/);
  29 | 
  30 |     await page.locator('[aria-label="Hospital Onboarding"]').click();
  31 |     await expect(page).toHaveURL(/\/internal\/saas\/onboarding$/);
  32 | 
  33 |     // Step 1: My Company
  34 |     await expect(page.getByRole('heading', { name: 'My Company' })).toBeVisible();
> 35 |     await expect(page.getByText(company.name)).toBeVisible();
     |                                                ^ Error: expect(locator).toBeVisible() failed
  36 |     await page.getByRole('button', { name: 'Continue to Plan Selection' }).click();
  37 | 
  38 |     // Step 2: Select Plan
  39 |     await expect(page.getByRole('heading', { name: 'Select Subscription Plan' })).toBeVisible();
  40 |     await expect(page.getByText(plan.name, { exact: true })).toBeVisible();
  41 |     await page.getByText(plan.name, { exact: true }).click();
  42 |     await page.getByRole('button', { name: 'Continue to Hospital' }).click();
  43 | 
  44 |     // Step 3: Create Hospital
  45 |     await expect(page.getByRole('heading', { name: 'Create Hospital' })).toBeVisible();
  46 |     await fillByLabel(page, 'Hospital name', hospitalName);
  47 |     await fillByLabel(page, 'Hospital code', hospitalCode);
  48 |     await fillByLabel(page, 'Email', `${hospitalCode.toLowerCase()}@example.test`);
  49 |     await page.getByRole('button', { name: 'Create Hospital' }).click();
  50 | 
  51 |     // Step 4: Branches (single-branch default)
  52 |     await expect(page.getByRole('heading', { name: 'Branches' })).toBeVisible();
  53 |     await expect(page.getByText('Subscription scope: Hospital (organization)-level.')).toBeVisible();
  54 |     await fillByLabel(page, 'Branch name', 'Main Branch');
  55 |     await fillByLabel(page, 'Branch code', uniqueCode('BR'));
  56 |     await page.getByRole('button', { name: 'Continue' }).click();
  57 | 
  58 |     // Step 5: Success
  59 |     await expect(page.getByText('Hospital created successfully.')).toBeVisible();
  60 |     await expect(page.getByText(hospitalName)).toBeVisible();
  61 |     await page.getByRole('button', { name: 'Continue to Owner Invitation' }).click();
  62 | 
  63 |     // Step 6: Invite Owner
  64 |     await expect(page.getByRole('heading', { name: 'Send Hospital Owner Invitation' })).toBeVisible();
  65 |     await fillByLabel(page, 'Owner email', ownerEmail);
  66 |     await page.getByRole('button', { name: 'Send Invitation Link' }).click();
  67 | 
  68 |     await expect(page.getByText(`Invitation sent to ${ownerEmail}.`)).toBeVisible();
  69 |     const inviteLink = page.locator('code').first();
  70 |     await expect(inviteLink).toContainText('accept-invitation?token=');
  71 |     const linkText = await inviteLink.textContent();
  72 |     expect(linkText).toMatch(/token=[A-Za-z0-9._-]+/);
  73 |   });
  74 | });
  75 | 
```