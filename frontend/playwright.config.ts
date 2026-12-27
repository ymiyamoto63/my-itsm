import { defineConfig, devices } from '@playwright/test'

const executablePath = process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE
// external: without a UTF-8 locale Chromium names every download with a non-ASCII file name "download"
const env = { ...process.env, LANG: 'C.UTF-8' }

// why: the layout tests open every page only to measure it, half of the time for 2% of the branches
const testIgnore = process.env.E2E_COVERAGE === undefined ? [] : ['layout.spec.ts']

const evidence = process.env.E2E_EVIDENCE === 'true'

export default defineConfig({
  testDir: './e2e',
  testIgnore,
  forbidOnly: true,
  retries: 0,
  workers: 1,
  timeout: evidence ? 180_000 : 30_000,
  reporter: [
    ['list'],
    ...(process.env.CI === undefined ? [] : [['github'] as const]),
    ...(evidence ? [['json', { outputFile: 'test-results/evidence.json' }] as const] : []),
  ],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:8080',
    trace: 'off',
    ...(evidence
      ? {
          screenshot: 'on',
          video: { mode: 'on', size: { width: 1280, height: 720 } },
        }
      : {}),
    timezoneId: 'Pacific/Pago_Pago',
  },
  projects: [
    {
      name: 'chromium',
      use: {
        ...devices['Desktop Chrome'],
        launchOptions: {
          env,
          slowMo: evidence ? 200 : 0,
          ...(executablePath === undefined ? {} : { executablePath }),
        },
      },
    },
  ],
})
