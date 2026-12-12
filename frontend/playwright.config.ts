import { defineConfig, devices } from '@playwright/test'

const executablePath = process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE
// external: without a UTF-8 locale Chromium names every download with a non-ASCII file name "download"
const env = { ...process.env, LANG: 'C.UTF-8' }

export default defineConfig({
  testDir: './e2e',
  forbidOnly: true,
  retries: 0,
  workers: 1,
  reporter:
    process.env.CI === undefined
      ? 'list'
      : [['list'], ['github'], ['json', { outputFile: 'playwright-report/results.json' }]],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:8080',
    trace: 'off',
    timezoneId: 'Pacific/Pago_Pago',
  },
  projects: [
    {
      name: 'chromium',
      use: {
        ...devices['Desktop Chrome'],
        launchOptions: { env, ...(executablePath === undefined ? {} : { executablePath }) },
      },
    },
  ],
})
