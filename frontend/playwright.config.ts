import { defineConfig } from '@playwright/test'

const basePath = '/beidou-vehicle-monitoring-platform/'
const previewUrl = `http://127.0.0.1:4173${basePath}`

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  retries: process.env.CI ? 1 : 0,
  reporter: 'list',
  use: {
    baseURL: previewUrl,
    viewport: { width: 1440, height: 1000 },
    colorScheme: 'dark',
    trace: 'retain-on-failure',
    ...(process.env.CI ? {} : { channel: 'msedge' }),
  },
  webServer: {
    command: 'npm run build && npm run preview -- --host 127.0.0.1 --port 4173',
    url: previewUrl,
    reuseExistingServer: false,
    timeout: 120_000,
    env: {
      VITE_DEMO_MODE: 'true',
      VITE_BASE_PATH: basePath,
    },
  },
})
