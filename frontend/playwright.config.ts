import { defineConfig, devices } from '@playwright/test';

// End-to-end tests of the two screens in a real browser: `npm run test:e2e`.
// The API is mocked in the browser (e2e/mock-api.ts), so neither the backend nor the database is needed.
// Uses its own port, so it does not collide with a `quasar dev` already running on 9000.
const PORT = 9100;

export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  workers: process.env.CI ? 1 : 2,
  reporter: process.env.CI ? 'line' : 'list',
  use: {
    baseURL: `http://localhost:${PORT}`,
    locale: 'pt-BR',
    trace: 'retain-on-failure',
  },
  projects: [
    {
      name: 'desktop',
      testIgnore: /mobile\.spec/,
      use: { ...devices['Desktop Chrome'], viewport: { width: 1280, height: 900 } },
    },
    { name: 'mobile', testIgnore: /search\.spec/, use: { ...devices['Pixel 7'] } },
  ],
  webServer: {
    command: `npx quasar dev --port ${PORT}`,
    url: `http://localhost:${PORT}`,
    reuseExistingServer: !process.env.CI,
    timeout: 120_000,
  },
});
