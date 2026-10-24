import { defineConfig, devices } from '@playwright/test';

const baseURL = process.env.E2E_BASE_URL || 'http://localhost:5173';
const backendOrigin = process.env.E2E_BACKEND_ORIGIN || 'http://localhost:8080';

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  forbidOnly: Boolean(process.env.CI),
  retries: process.env.CI ? 1 : 0,
  timeout: 60_000,
  expect: { timeout: 15_000 },
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'playwright-report' }]],
  use: {
    baseURL,
    headless: true,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    video: 'off',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
  webServer: process.env.E2E_SKIP_WEBSERVER
    ? undefined
    : {
        command: process.env.E2E_VITE_PORT ? `npm run dev -- --port ${Number(process.env.E2E_VITE_PORT)}` : 'npm run dev',
        url: baseURL,
        reuseExistingServer: true,
        timeout: 120_000,
        env: {
          VITE_DEV_API_TARGET: backendOrigin,
          ...(process.env.E2E_ISOLATED === 'true' ? {
            VITE_API_BASE_URL: '/api/v1',
            E2E_ISOLATED: 'true',
            E2E_CORS_ORIGIN: process.env.E2E_CORS_ORIGIN || baseURL,
          } : {}),
        },
      },
});
