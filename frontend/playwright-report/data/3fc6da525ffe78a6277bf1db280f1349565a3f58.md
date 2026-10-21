# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: flow2-negative.spec.js >> FLOW-01/FLOW-02: negative and unauthorized browser paths >> an unknown invitation token is reported as unavailable
- Location: e2e\flow2-negative.spec.js:9:3

# Error details

```
Error: page.goto: net::ERR_CONNECTION_REFUSED at http://localhost:5173/accept-invitation?token=not-a-real-token
Call log:
  - navigating to "http://localhost:5173/accept-invitation?token=not-a-real-token", waiting until "load"

```

# Test source

```ts
  1  | import { test, expect } from '@playwright/test';
  2  | 
  3  | test.describe('FLOW-01/FLOW-02: negative and unauthorized browser paths', () => {
  4  |   test('an invitation link without a token is rejected', async ({ page }) => {
  5  |     await page.goto('/accept-invitation');
  6  |     await expect(page.getByRole('heading', { name: 'Invalid link' })).toBeVisible();
  7  |   });
  8  | 
  9  |   test('an unknown invitation token is reported as unavailable', async ({ page }) => {
> 10 |     await page.goto('/accept-invitation?token=not-a-real-token');
     |                ^ Error: page.goto: net::ERR_CONNECTION_REFUSED at http://localhost:5173/accept-invitation?token=not-a-real-token
  11 |     await expect(page.getByRole('heading', { name: 'Invitation unavailable' })).toBeVisible();
  12 |   });
  13 | 
  14 |   test('unauthenticated users are redirected away from internal pages', async ({ page }) => {
  15 |     await page.goto('/internal/dashboard');
  16 |     await expect(page).toHaveURL(/\/login$/);
  17 |   });
  18 | 
  19 |   test('an unknown route renders the not-found page', async ({ page }) => {
  20 |     await page.goto('/this-route-does-not-exist');
  21 |     await expect(page.getByText(/not found/i)).toBeVisible();
  22 |   });
  23 | });
  24 | 
```