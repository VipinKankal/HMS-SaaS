# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: structure-refactor-smoke.spec.js >> anonymous role deep link /hospital-owner/dashboard redirects to login
- Location: e2e\structure-refactor-smoke.spec.js:5:3

# Error details

```
Error: page.goto: net::ERR_CONNECTION_REFUSED at http://localhost:5173/hospital-owner/dashboard
Call log:
  - navigating to "http://localhost:5173/hospital-owner/dashboard", waiting until "load"

```

# Test source

```ts
  1  | import { test, expect } from '@playwright/test';
  2  | 
  3  | const routes = ['/super-admin/overview', '/hospital-owner/dashboard', '/hospital-admin/overview', '/receptionist/dashboard', '/doctor/dashboard'];
  4  | for (const route of routes) {
  5  |   test(`anonymous role deep link ${route} redirects to login`, async ({ page }) => {
> 6  |     await page.goto(route);
     |                ^ Error: page.goto: net::ERR_CONNECTION_REFUSED at http://localhost:5173/hospital-owner/dashboard
  7  |     await expect(page).toHaveURL(/\/login$/);
  8  |     await expect(page.locator('input[type="password"]')).toBeVisible();
  9  |   });
  10 | }
  11 | for (const route of routes.slice(0, 4)) {
  12 |   test(`wrong role is denied for ${route}`, async ({ page }) => {
  13 |     await page.addInitScript(() => sessionStorage.setItem('hms.auth.session.v1', JSON.stringify({
  14 |       accessToken: 'ui-guard-test', refreshToken: 'ui-guard-test',
  15 |       auth: { roles: ['UNASSIGNED_TEST_ROLE'], permissions: [], organization: null },
  16 |     })));
  17 |     await page.goto(route);
  18 |     await expect(page).toHaveURL(/\/access-denied$/);
  19 |   });
  20 | }
  21 | 
```