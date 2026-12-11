import { defineConfig } from '@playwright/test';

const port = Number(process.env.PLAYWRIGHT_PORT || 4333);
const baseURL = `http://localhost:${port}`;

export default defineConfig({
  testDir: './e2e',
  workers: 1,
  // These suites exercise the removed local demo login and onboarding workflow.
  testIgnore: [
    'hospital-owner-notifications.spec.js',
    'owner-notifications-v57.spec.js',
    'phase3-onboarding.spec.js',
    'phase4-admin-replacement.spec.js',
    'phase5-emergency-admin-replacement.spec.js',
    'phase6-pending-tasks.spec.js',
  ],
  timeout: 60_000,
  webServer: {
    command: `npm run dev -- --host localhost --port ${port} --strictPort --mode test`,
    env: { VITE_E2E_MODE: 'true' },
    url: `${baseURL}/`,
    reuseExistingServer: !process.env.CI,
    timeout: 120_000,
  },
  use: {
    baseURL: process.env.E2E_BASE_URL || baseURL,
    browserName: 'chromium',
    headless: true,
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
  },
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'playwright-report' }]],
});
