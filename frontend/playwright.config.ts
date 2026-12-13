import { defineConfig, devices } from '@playwright/test'
import { config } from 'dotenv'
import { fileURLToPath } from 'node:url'

config({ path: '.env.e2e.local', quiet: true })

try {
  process.loadEnvFile(fileURLToPath(new URL('../.env', import.meta.url)))
} catch {
  // CI supplies the PostgreSQL settings in the environment.
}

const isCI = Boolean(process.env.CI)
const liveClerk = process.env.REFLECTOFLOW_LIVE_CLERK_E2E === '1'
const viteMode = liveClerk ? 'clerk' : 'e2e'
const host = 'localhost'
const port = 4174
const baseURL = `http://${host}:${port}`
const apiPort = 8081
const apiBaseURL = 'http://127.0.0.1:' + apiPort
process.env.REFLECTOFLOW_TEST_API_URL = apiBaseURL
const databaseHost = process.env.POSTGRES_HOST ?? '127.0.0.1'
const databasePort = process.env.POSTGRES_PORT ?? '5432'
const databaseName = process.env.POSTGRES_DB ?? 'reflectoflow'
const database = `${databaseHost}:${databasePort}/${databaseName}`
const databaseUser = process.env.POSTGRES_USER ?? 'reflectoflow'
const databasePassword = process.env.POSTGRES_PASSWORD ?? ''
const gradle = process.platform === 'win32' ? 'gradlew.bat' : './gradlew'
const browserProjects = [
  { name: 'chromium', use: { ...devices['Desktop Chrome'] } },
  { name: 'mobile-safari', use: { ...devices['iPhone 12'] } },
]

export default defineConfig({
  testDir: liveClerk ? './tests/clerk' : './tests/portals',
  fullyParallel: true,
  forbidOnly: isCI,
  retries: isCI ? 2 : 0,
  workers: isCI || liveClerk ? 1 : undefined,
  reporter: [
    ['list'],
    ['html', { open: 'never' }],
    ['./tests/shared/reporters/text-reporter.ts'],
  ],
  use: {
    baseURL,
    screenshot: 'only-on-failure',
    trace: 'on-first-retry',
  },
  projects: liveClerk
    ? [
        { name: 'setup', testMatch: '**/clerk.setup.ts' },
        ...browserProjects.map((project) => ({ ...project, dependencies: ['setup'] })),
      ]
    : browserProjects,
  // https://playwright.dev/docs/test-webserver
  webServer: [
    ...(liveClerk ? [] : [{
      name: 'Test API',
      stdout: 'pipe' as const,
      command: `${gradle} bootTestRun --no-daemon --console=plain`,
      cwd: fileURLToPath(new URL('../backend', import.meta.url)),
      port: apiPort,
      timeout: 180_000,
      reuseExistingServer: false,
      env: {
        SERVER_PORT: String(apiPort),
        SERVER_ADDRESS: '127.0.0.1',
        SPRING_DOCKER_COMPOSE_ENABLED: 'false',
        SPRING_R2DBC_URL: `r2dbc:postgresql://${database}`,
        SPRING_R2DBC_USERNAME: databaseUser,
        SPRING_R2DBC_PASSWORD: databasePassword,
        SPRING_FLYWAY_URL: `jdbc:postgresql://${database}`,
        SPRING_FLYWAY_USER: databaseUser,
        SPRING_FLYWAY_PASSWORD: databasePassword,
        FRONTEND_ORIGIN: baseURL,
        CLERK_ISSUER: 'https://test.example.com',
        CLERK_JWKS_URL: 'https://test.example.com/.well-known/jwks.json',
        CLERK_SECRET_KEY: 'sk_test_dummy',
        CLERK_AUTHORIZED_ORIGIN: baseURL,
        GEOAPIFY_KEY: process.env.GEOAPIFY_KEY ?? '',
        RESEND_API_KEY: '',
      },
    }]),
    {
      name: 'Vue',
      command: `npm run dev -- --mode ${viteMode} --host ${host} --port ${port} --strictPort`,
      url: baseURL,
      reuseExistingServer: false,
      env: {
        VITE_API_URL: liveClerk ? (process.env.VITE_API_URL ?? 'http://127.0.0.1:8080') : apiBaseURL,
      },
    },
  ],
})
